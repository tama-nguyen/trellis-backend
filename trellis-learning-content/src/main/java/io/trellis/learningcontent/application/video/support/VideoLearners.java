package io.trellis.learningcontent.application.video.support;

import io.trellis.common.context.Actor;
import io.trellis.common.context.RequestContext;
import io.trellis.learningcontent.api.error.VideoErrors;
import io.trellis.learningcontent.application.video.port.VideoLearnerRepository;
import io.trellis.learningcontent.domain.video.model.VideoLearner;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Resolves the signed-in user actor (native or OIDC) to a durable {@link VideoLearner} row,
 * rejecting service and anonymous actors with {@code VIDEO_LEARNER_REQUIRED}.
 */
@Component
@RequiredArgsConstructor
public class VideoLearners {
  private final VideoLearnerRepository learnerRepository;
  private final Clock clock;

  public VideoLearner resolve(final RequestContext ctx) {
    if (!(ctx.actor() instanceof Actor.UserActor user) || user.id().isBlank()) {
      throw VideoErrors.learnerRequired();
    }
    return learnerRepository.findOrCreate(VideoLearner.draft(user.id(), clock.instant()));
  }
}
