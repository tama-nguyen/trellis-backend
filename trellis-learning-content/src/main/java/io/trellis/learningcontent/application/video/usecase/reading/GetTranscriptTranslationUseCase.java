package io.trellis.learningcontent.application.video.usecase.reading;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresFeature;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.context.RequestContext;
import io.trellis.learningcontent.api.error.VideoErrors;
import io.trellis.learningcontent.api.security.VideoFeatureFlags;
import io.trellis.learningcontent.api.security.VideoPermissions;
import io.trellis.learningcontent.application.video.port.TranscriptTranslationRepository;
import io.trellis.learningcontent.application.video.support.VideoTranscriptLoader;
import io.trellis.learningcontent.application.video.view.TranscriptViews;
import io.trellis.learningcontent.application.video.view.TranslationView;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads a stored translation; shared content like the transcript it belongs to. */
@Service
@RequiredArgsConstructor
public class GetTranscriptTranslationUseCase {
  private final VideoTranscriptLoader transcriptLoader;
  private final TranscriptTranslationRepository translationRepository;

  @RequiresFeature(flag = VideoFeatureFlags.TRANSCRIPTS)
  @RequiresPermission(anyOf = VideoPermissions.STUDY)
  @Transactional(readOnly = true)
  @Observed(name = "video.transcript.translation.get")
  public TranslationView execute(final RequestContext ctx, final String id, final String language) {
    final VideoTranscript transcript = transcriptLoader.load(id);
    if (!LanguageCode.isSupported(language)) {
      throw VideoErrors.translationNotFound(id, language);
    }
    return translationRepository
        .find(transcript.id(), new LanguageCode(language))
        .map(TranscriptViews::view)
        .orElseThrow(() -> VideoErrors.translationNotFound(id, language));
  }
}
