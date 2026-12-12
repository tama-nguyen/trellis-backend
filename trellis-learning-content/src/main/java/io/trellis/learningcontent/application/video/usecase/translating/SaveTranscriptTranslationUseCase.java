package io.trellis.learningcontent.application.video.usecase.translating;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresFeature;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.ValidationPipeline;
import io.trellis.common.validation.Violations;
import io.trellis.learningcontent.api.error.VideoErrors;
import io.trellis.learningcontent.api.security.VideoFeatureFlags;
import io.trellis.learningcontent.api.security.VideoPermissions;
import io.trellis.learningcontent.application.video.port.TranscriptTranslationRepository;
import io.trellis.learningcontent.application.video.support.VideoLearners;
import io.trellis.learningcontent.application.video.support.VideoTranscriptLoader;
import io.trellis.learningcontent.application.video.view.TranscriptViews;
import io.trellis.learningcontent.application.video.view.TranslationView;
import io.trellis.learningcontent.domain.video.model.TranscriptTranslation;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Stores a browser's translation of a ready transcript, so the next learner of the video (in any
 * browser) gets it without translating again. The first translation for a language is kept: a later
 * upload gets the stored one back, which also keeps a later caller from replacing a good
 * translation (plan-tab-listening-asr.md, step 1).
 */
@Service
@RequiredArgsConstructor
public class SaveTranscriptTranslationUseCase {
  static final String FIELD_TARGET = "targetLanguage";
  static final String FIELD_SEGMENTS = "segments";
  static final String SAME_AS_SOURCE = "SAME_AS_SOURCE";
  static final String TIMELINE_MISMATCH = "TIMELINE_MISMATCH";

  private final VideoLearners learners;
  private final VideoTranscriptLoader transcriptLoader;
  private final TranscriptTranslationRepository translationRepository;
  private final ValidationPipeline<SaveTranscriptTranslationCommand> validationPipeline;
  private final Clock clock;

  @RequiresFeature(flag = VideoFeatureFlags.TRANSCRIPTS)
  @RequiresPermission(anyOf = VideoPermissions.STUDY)
  @Transactional
  @Observed(name = "video.transcript.translation.save")
  public TranslationView execute(
      final RequestContext ctx, final String id, final SaveTranscriptTranslationCommand command) {
    validationPipeline.validate(ctx, command);

    final VideoTranscript transcript = transcriptLoader.load(id);
    if (!transcript.isReady()) {
      throw VideoErrors.transcriptNotReady(id);
    }
    final LanguageCode target = new LanguageCode(command.targetLanguage());
    final Violations violations = new Violations();
    violations.check(
        !target.equals(transcript.language()),
        FIELD_TARGET,
        SAME_AS_SOURCE,
        "targetLanguage must differ from the transcript's language");
    violations.check(
        transcript.hasTimelineOf(command.segments()),
        FIELD_SEGMENTS,
        TIMELINE_MISMATCH,
        "segments must have the transcript's start and end times, one for one");
    violations.throwIfAny();

    final TranscriptTranslation translation =
        new TranscriptTranslation(
            null,
            transcript.id(),
            target,
            command.engine(),
            command.segments(),
            clock.instant(),
            learners.resolve(ctx).id());
    return TranscriptViews.view(
        translationRepository
            .createIfAbsent(translation)
            .or(() -> translationRepository.find(transcript.id(), target))
            .orElseThrow(() -> new IllegalStateException("Translation vanished after conflict")));
  }
}
