package io.trellis.learningcontent.application.video.usecase.identifying;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresFeature;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.ValidationPipeline;
import io.trellis.learningcontent.api.security.VideoFeatureFlags;
import io.trellis.learningcontent.api.security.VideoPermissions;
import io.trellis.learningcontent.application.video.port.VideoLearnerRepository;
import io.trellis.learningcontent.application.video.support.VideoLearners;
import io.trellis.learningcontent.application.video.view.VideoLearnerView;
import io.trellis.learningcontent.domain.video.model.VideoLearner;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Updates the signed-in video learner's time zone and daily spaced-repetition limits. */
@Service
@RequiredArgsConstructor
public class UpdateVideoLearnerSettingsUseCase {
  private final VideoLearners learners;
  private final VideoLearnerRepository learnerRepository;
  private final ValidationPipeline<UpdateVideoLearnerSettingsCommand> validationPipeline;
  private final Clock clock;

  @RequiresFeature(flag = VideoFeatureFlags.TRANSCRIPTS)
  @RequiresPermission(anyOf = VideoPermissions.STUDY)
  @Transactional
  @Observed(name = "video.study.learner.settings.update")
  public VideoLearnerView execute(
      final RequestContext ctx, final UpdateVideoLearnerSettingsCommand command) {
    validationPipeline.validate(ctx, command);

    final VideoLearner current = learners.resolve(ctx);
    final VideoLearner next =
        current.updateSettings(
            command.timeZone(),
            command.dailyNewLimit(),
            command.dailyReviewLimit(),
            clock.instant());
    learnerRepository.updateSettings(next);
    return VideoLearnerView.of(next);
  }
}
