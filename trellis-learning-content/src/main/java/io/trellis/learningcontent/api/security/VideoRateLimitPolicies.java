package io.trellis.learningcontent.api.security;

public final class VideoRateLimitPolicies {
  private VideoRateLimitPolicies() {}

  /** Anonymous transcript requests, per client address. */
  public static final String REQUEST = "video-transcript-request";
}
