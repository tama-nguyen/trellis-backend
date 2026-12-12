package io.trellis.learningcontent.application.video.usecase.reading;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresFeature;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.context.RequestContext;
import io.trellis.learningcontent.api.security.VideoFeatureFlags;
import io.trellis.learningcontent.api.security.VideoPermissions;
import io.trellis.learningcontent.application.video.port.TranscriptTranslationRepository;
import io.trellis.learningcontent.application.video.support.TranslationRequestLoader;
import io.trellis.learningcontent.application.video.support.VideoTranscriptLoader;
import io.trellis.learningcontent.application.video.view.TranscriptViews;
import io.trellis.learningcontent.application.video.view.TranslationRequestView;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Where a server translation stands, polled by the client after asking. A stored translation is
 * {@code READY} whoever wrote it, so a browser upload also ends the wait.
 */
@Service
@RequiredArgsConstructor
public class GetTranslationRequestUseCase {
  private final VideoTranscriptLoader transcriptLoader;
  private final TranscriptTranslationRepository translationRepository;
  private final TranslationRequestLoader requestLoader;

  @RequiresFeature(flag = VideoFeatureFlags.TRANSCRIPTS)
  @RequiresPermission(anyOf = VideoPermissions.STUDY)
  @Transactional(readOnly = true)
  @Observed(name = "video.transcript.translation.request.get")
  public TranslationRequestView execute(
      final RequestContext ctx, final String id, final String language) {
    final VideoTranscript transcript = transcriptLoader.load(id);
    if (LanguageCode.isSupported(language)
        && translationRepository.find(transcript.id(), new LanguageCode(language)).isPresent()) {
      return TranslationRequestView.ready(transcript.id(), language);
    }
    return TranscriptViews.view(requestLoader.load(transcript, language));
  }
}
