package io.trellis.learningcontent.application.video.support;

import io.trellis.learningcontent.domain.video.model.TranslationRequest;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * When asking again queues another translation attempt. Shares the transcript timings: both wait on
 * the same kind of upstream (a provider outage, a lost event).
 */
@Component
public class TranslationRetryPolicy {
  @Value("${trellis.video.transcript.retry-delay:PT15M}")
  private Duration retryDelay;

  @Value("${trellis.video.transcript.pending-timeout:PT30M}")
  private Duration pendingTimeout;

  public boolean isDue(final TranslationRequest request, final Instant now) {
    return request.isDue(now, retryDelay, pendingTimeout);
  }
}
