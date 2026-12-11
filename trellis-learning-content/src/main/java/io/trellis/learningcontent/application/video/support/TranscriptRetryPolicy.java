package io.trellis.learningcontent.application.video.support;

import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import java.time.Duration;
import java.time.Instant;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * When a new request queues another attempt: after a transient failure has been replayed for the
 * retry delay, or when a pending request has had no answer for the pending timeout.
 */
@Component
public class TranscriptRetryPolicy {
  @Value("${trellis.video.transcript.retry-delay:PT15M}")
  private Duration retryDelay;

  @Value("${trellis.video.transcript.pending-timeout:PT30M}")
  private Duration pendingTimeout;

  public boolean isDue(final VideoTranscript transcript, final Instant now) {
    return transcript.canRetry(now, retryDelay) || transcript.isStalePending(now, pendingTimeout);
  }

  /**
   * Like {@link #isDue}, and also at once for a transcript YouTube blocked when this requester asks
   * for the hosted caption service: that is another route to the captions, so the block of the
   * earlier attempt says nothing about it.
   */
  public boolean isDue(
      final VideoTranscript transcript, final Instant now, final boolean preferHostedCaptions) {
    return isDue(transcript, now) || (preferHostedCaptions && transcript.isUpstreamBlocked());
  }
}
