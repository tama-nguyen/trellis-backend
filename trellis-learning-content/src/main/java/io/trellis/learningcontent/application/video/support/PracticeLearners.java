package io.trellis.learningcontent.application.video.support;

import io.trellis.common.context.Actor;
import io.trellis.common.context.IdentityOrigin;
import io.trellis.common.context.RequestContext;
import io.trellis.common.id.EntityIds;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Who answered: the signed-in native user when there is one. External (OIDC) principals have no
 * native user id, so they count as not signed in here and use the browser's learner key, like an
 * anonymous caller, until the login phase of TL-7 decides how they map to accounts.
 */
@Component
public class PracticeLearners {

  /**
   * Development only: see {@code trellis.video.practice.accept-client-user-id} in config/video.yml.
   */
  @Value("${trellis.video.practice.accept-client-user-id:false}")
  private boolean acceptClientUserId;

  /**
   * The learner's user id: the signed-in native user, else (development only, while the video
   * routes have no sign-in) the id the client claims. Empty when neither applies.
   */
  public Optional<Long> userIdOf(final RequestContext ctx, final String claimedUserId) {
    final Optional<Long> signedIn = userIdOf(ctx);
    if (signedIn.isPresent() || !acceptClientUserId || claimedUserId == null) {
      return signedIn;
    }
    try {
      return Optional.of(EntityIds.parse(claimedUserId));
    } catch (IllegalArgumentException malformed) {
      return Optional.empty();
    }
  }

  public Optional<Long> userIdOf(final RequestContext ctx) {
    if (ctx.actor() instanceof Actor.UserActor user && user.origin() == IdentityOrigin.NATIVE) {
      try {
        return Optional.of(EntityIds.parse(user.id()));
      } catch (IllegalArgumentException notNative) {
        return Optional.empty();
      }
    }
    return Optional.empty();
  }
}
