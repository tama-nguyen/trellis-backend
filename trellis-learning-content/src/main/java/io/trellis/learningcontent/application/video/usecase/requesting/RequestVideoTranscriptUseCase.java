package io.trellis.learningcontent.application.video.usecase.requesting;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresFeature;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.ValidationPipeline;
import io.trellis.learningcontent.api.event.VideoTranscriptRequestedV1;
import io.trellis.learningcontent.api.security.VideoFeatureFlags;
import io.trellis.learningcontent.api.security.VideoPermissions;
import io.trellis.learningcontent.application.video.port.VideoTranscriptRepository;
import io.trellis.learningcontent.application.video.support.TranscriptRetryPolicy;
import io.trellis.learningcontent.application.video.view.TranscriptView;
import io.trellis.learningcontent.application.video.view.TranscriptViews;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.YoutubeVideoId;
import io.trellis.platform.events.outbox.OutboxMessage;
import io.trellis.platform.events.outbox.OutboxWriter;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Finds or starts the transcript for a video and language. A ready transcript is returned as is; a
 * pending one is shared by every caller; a new request, or a transient failure old enough to retry,
 * asks the worker through {@code video.transcript.requested} in the same transaction.
 *
 * <p>Requires a signed-in caller with {@code video-study:use} and the {@code videoTranscripts}
 * release flag.
 */
@Service
@RequiredArgsConstructor
public class RequestVideoTranscriptUseCase {
  private final VideoTranscriptRepository transcriptRepository;
  private final ValidationPipeline<RequestVideoTranscriptCommand> validationPipeline;
  private final TranscriptRetryPolicy retryPolicy;
  private final OutboxWriter outboxWriter;
  private final Clock clock;

  @RequiresFeature(flag = VideoFeatureFlags.TRANSCRIPTS)
  @RequiresPermission(anyOf = VideoPermissions.STUDY)
  @Transactional
  @Observed(name = "video.transcript.request")
  public TranscriptView execute(
      final RequestContext ctx, final RequestVideoTranscriptCommand command) {
    validationPipeline.validate(ctx, command);

    final YoutubeVideoId videoId = new YoutubeVideoId(command.videoId());
    final LanguageCode language = new LanguageCode(command.language());
    final LanguageCode translateTo =
        command.translateTo() == null ? null : new LanguageCode(command.translateTo());
    final Instant now = clock.instant();

    final Optional<VideoTranscript> created =
        transcriptRepository.createIfAbsent(
            VideoTranscript.draft(videoId, language, translateTo, now));
    if (created.isPresent()) {
      requestWork(ctx, created.get(), command.preferHostedCaptions());
      return TranscriptViews.view(created.get());
    }

    final VideoTranscript existing = findExisting(videoId, language, translateTo);
    if (!retryPolicy.isDue(existing, now, command.preferHostedCaptions())) {
      return TranscriptViews.view(existing);
    }

    final VideoTranscript retried = existing.retry(now);
    if (transcriptRepository.updateIfVersionMatches(retried)) {
      requestWork(ctx, retried, command.preferHostedCaptions());
      return TranscriptViews.view(retried);
    }
    // Another request queued the retry first; its event is the one the worker will answer.
    return TranscriptViews.view(findExisting(videoId, language, translateTo));
  }

  private VideoTranscript findExisting(
      final YoutubeVideoId videoId, final LanguageCode language, final LanguageCode translateTo) {
    return transcriptRepository
        .findByRequest(videoId, language, translateTo)
        .orElseThrow(
            () -> new IllegalStateException("Transcript vanished after its key conflicted"));
  }

  private void requestWork(
      final RequestContext ctx,
      final VideoTranscript transcript,
      final boolean preferHostedCaptions) {
    final VideoTranscriptRequestedV1 event =
        new VideoTranscriptRequestedV1(
            String.valueOf(transcript.id()),
            transcript.videoId().value(),
            transcript.language().value(),
            transcript.translateTo() == null ? null : transcript.translateTo().value(),
            preferHostedCaptions,
            transcript.requestedAt());
    outboxWriter.append(
        ctx,
        OutboxMessage.of(
                VideoTranscriptRequestedV1.EVENT_TYPE,
                VideoTranscript.AGGREGATE_TYPE,
                String.valueOf(transcript.id()),
                event)
            .withVersion(VideoTranscriptRequestedV1.EVENT_VERSION));
  }
}
