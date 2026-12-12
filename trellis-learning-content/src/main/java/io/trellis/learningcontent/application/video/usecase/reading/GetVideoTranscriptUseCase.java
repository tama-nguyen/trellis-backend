package io.trellis.learningcontent.application.video.usecase.reading;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresFeature;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.context.RequestContext;
import io.trellis.learningcontent.api.security.VideoFeatureFlags;
import io.trellis.learningcontent.api.security.VideoPermissions;
import io.trellis.learningcontent.application.video.port.TranscriptTranslationRepository;
import io.trellis.learningcontent.application.video.support.VideoTranscriptLoader;
import io.trellis.learningcontent.application.video.view.TranscriptView;
import io.trellis.learningcontent.application.video.view.TranscriptViews;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Reads one transcript, which is shared content: any caller may see any transcript. The view lists
 * the languages of stored translations, so a browser without a translator can offer them.
 */
@Service
@RequiredArgsConstructor
public class GetVideoTranscriptUseCase {
  private final VideoTranscriptLoader transcriptLoader;
  private final TranscriptTranslationRepository translationRepository;

  @RequiresFeature(flag = VideoFeatureFlags.TRANSCRIPTS)
  @RequiresPermission(anyOf = VideoPermissions.STUDY)
  @Transactional(readOnly = true)
  @Observed(name = "video.transcript.get")
  public TranscriptView execute(final RequestContext ctx, final String id) {
    final VideoTranscript transcript = transcriptLoader.load(id);
    return TranscriptViews.view(transcript, translationRepository.targetsOf(transcript.id()));
  }
}
