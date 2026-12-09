package io.trellis.learningcontent.application.video.usecase.reading;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresFeature;
import io.trellis.common.context.RequestContext;
import io.trellis.learningcontent.api.security.VideoFeatureFlags;
import io.trellis.learningcontent.application.video.support.VideoTranscriptLoader;
import io.trellis.learningcontent.application.video.view.TranscriptView;
import io.trellis.learningcontent.application.video.view.TranscriptViews;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Reads one transcript, which is shared content: any caller may see any transcript. */
@Service
@RequiredArgsConstructor
public class GetVideoTranscriptUseCase {
  private final VideoTranscriptLoader transcriptLoader;

  @RequiresFeature(flag = VideoFeatureFlags.TRANSCRIPTS)
  @Transactional(readOnly = true)
  @Observed(name = "video.transcript.get")
  public TranscriptView execute(final RequestContext ctx, final String id) {
    return TranscriptViews.view(transcriptLoader.load(id));
  }
}
