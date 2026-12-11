package io.trellis.learningcontent.domain.video.model;

import io.trellis.learningcontent.api.dto.TranscriptStatus;
import io.trellis.learningcontent.api.dto.TranslationFailureCode;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * A request for the server to translate one ready transcript into one language. The worker moves it
 * out of {@code PENDING} once; the translation itself is a {@link TranscriptTranslation}. Every
 * failure is transient (a provider outage, missing configuration, an unusable answer), so a failed
 * request may be asked again after the retry delay.
 *
 * @param id null before it is saved
 * @param failureCode set exactly when the request failed
 * @param completedAt set once the worker answered
 */
public record TranslationRequest(
    Long id,
    long transcriptId,
    LanguageCode targetLanguage,
    TranscriptStatus status,
    TranslationFailureCode failureCode,
    Instant requestedAt,
    Instant completedAt,
    long version) {
  public static final String AGGREGATE_TYPE = "VideoTranslationRequest";
  private static final long FIRST_VERSION = 1;

  public TranslationRequest {
    Objects.requireNonNull(targetLanguage, "targetLanguage");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(requestedAt, "requestedAt");
    if ((status == TranscriptStatus.FAILED) != (failureCode != null)) {
      throw new IllegalArgumentException("failureCode is set exactly when the request failed");
    }
  }

  public static TranslationRequest pending(
      final long transcriptId, final LanguageCode targetLanguage, final Instant now) {
    return new TranslationRequest(
        null,
        transcriptId,
        targetLanguage,
        TranscriptStatus.PENDING,
        null,
        now,
        null,
        FIRST_VERSION);
  }

  public boolean isPending() {
    return status == TranscriptStatus.PENDING;
  }

  /** A failure old enough to try again, or a pending request whose event got no answer in time. */
  public boolean isDue(
      final Instant now, final Duration retryDelay, final Duration pendingTimeout) {
    if (status == TranscriptStatus.FAILED) {
      return !completedAt.plus(retryDelay).isAfter(now);
    }
    return isPending() && !requestedAt.plus(pendingTimeout).isAfter(now);
  }

  /**
   * A new attempt. Every transition moves the version by one; the store checks the previous one.
   */
  public TranslationRequest retry(final Instant now) {
    if (status == TranscriptStatus.READY) {
      throw new IllegalStateException("A ready translation is never requested again");
    }
    return new TranslationRequest(
        id, transcriptId, targetLanguage, TranscriptStatus.PENDING, null, now, null, version + 1);
  }

  public TranslationRequest complete(final Instant now) {
    requirePending();
    return new TranslationRequest(
        id,
        transcriptId,
        targetLanguage,
        TranscriptStatus.READY,
        null,
        requestedAt,
        now,
        version + 1);
  }

  public TranslationRequest fail(final TranslationFailureCode code, final Instant now) {
    requirePending();
    Objects.requireNonNull(code, "code");
    return new TranslationRequest(
        id,
        transcriptId,
        targetLanguage,
        TranscriptStatus.FAILED,
        code,
        requestedAt,
        now,
        version + 1);
  }

  private void requirePending() {
    if (!isPending()) {
      throw new IllegalStateException("Only a pending translation request can be answered");
    }
  }
}
