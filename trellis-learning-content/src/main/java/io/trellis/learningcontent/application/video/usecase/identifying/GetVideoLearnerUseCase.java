package io.trellis.learningcontent.application.video.usecase.identifying;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresFeature;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.context.RequestContext;
import io.trellis.learningcontent.api.security.VideoFeatureFlags;
import io.trellis.learningcontent.api.security.VideoPermissions;
import io.trellis.learningcontent.application.video.support.VideoLearners;
import io.trellis.learningcontent.application.video.view.VideoLearnerView;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Returns the caller's video learner profile, creating it on first visit. */
@Service
@RequiredArgsConstructor
public class GetVideoLearnerUseCase {
  private final VideoLearners learners;

  @RequiresFeature(flag = VideoFeatureFlags.TRANSCRIPTS)
  @RequiresPermission(anyOf = VideoPermissions.STUDY)
  @Transactional
  @Observed(name = "video.study.learner.get")
  public VideoLearnerView execute(final RequestContext ctx) {
    return VideoLearnerView.of(learners.resolve(ctx));
  }
}
