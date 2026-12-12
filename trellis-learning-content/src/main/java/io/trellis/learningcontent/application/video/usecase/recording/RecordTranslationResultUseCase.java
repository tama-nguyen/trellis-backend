package io.trellis.learningcontent.application.video.usecase.recording;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.aop.SecurityAudited;
import io.trellis.common.context.RequestContext;
import io.trellis.common.security.SecurityAction;
import io.trellis.common.validation.ValidationPipeline;
import io.trellis.common.validation.Violations;
import io.trellis.learningcontent.api.dto.TranscriptOutcome;
import io.trellis.learningcontent.api.dto.TranslationEngine;
import io.trellis.learningcontent.api.security.VideoPermissions;
import io.trellis.learningcontent.application.video.port.TranscriptTranslationRepository;
import io.trellis.learningcontent.application.video.port.TranslationRequestRepository;
import io.trellis.learningcontent.application.video.support.TranslationRequestLoader;
import io.trellis.learningcontent.application.video.support.VideoTranscriptLoader;
import io.trellis.learningcontent.application.video.view.TranscriptViews;
import io.trellis.learningcontent.application.video.view.TranslationRequestView;
import io.trellis.learningcontent.domain.video.model.TranscriptTranslation;
import io.trellis.learningcontent.domain.video.model.TranslationRequest;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import java.time.Clock;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records the worker's answer to a translation request. A translation is stored with the first-wins
 * rule of browser uploads, so one saved meanwhile by a browser is kept. Only the first answer moves
 * the request; a replayed or concurrent one gets the current state back.
 */
@Service
@RequiredArgsConstructor
public class RecordTranslationResultUseCase {
  static final String FIELD_SEGMENTS = "segments";
  static final String TIMELINE_MISMATCH = "TIMELINE_MISMATCH";

  private final VideoTranscriptLoader transcriptLoader;
  private final TranslationRequestLoader requestLoader;
  private final TranslationRequestRepository requestRepository;
  private final TranscriptTranslationRepository translationRepository;
  private final ValidationPipeline<RecordTranslationResultCommand> validationPipeline;
  private final Clock clock;

  @SecurityAudited(value = SecurityAction.VIDEO_TRANSCRIPT_ACCESS, recordSuccess = false)
  @RequiresPermission(anyOf = VideoPermissions.RECORD)
  @Transactional
  @Observed(name = "video.transcript.translation.record")
  public TranslationRequestView execute(
      final RequestContext ctx,
      final String id,
      final String language,
      final RecordTranslationResultCommand command) {
    validationPipeline.validate(ctx, command);

    final VideoTranscript transcript = transcriptLoader.load(id);
    final TranslationRequest current = requestLoader.load(transcript, language);
    if (!current.isPending()) {
      return TranscriptViews.view(current);
    }

    final Instant now = clock.instant();
    final TranslationRequest next;
    if (command.outcome() == TranscriptOutcome.READY) {
      final Violations violations = new Violations();
      violations.check(
          transcript.hasTimelineOf(command.segments()),
          FIELD_SEGMENTS,
          TIMELINE_MISMATCH,
          "segments must have the transcript's start and end times, one for one");
      violations.throwIfAny();
      translationRepository.createIfAbsent(
          new TranscriptTranslation(
              null,
              transcript.id(),
              current.targetLanguage(),
              TranslationEngine.SERVER_MACHINE,
              command.segments(),
              now,
              null));
      next = current.complete(now);
    } else {
      next = current.fail(command.failureCode(), now);
    }

    if (requestRepository.updateIfVersionMatches(next)) {
      return TranscriptViews.view(next);
    }
    // Lost the race to another answer or a retry: report whatever is stored now.
    return TranscriptViews.view(requestLoader.load(transcript, language));
  }
}
