package io.trellis.learningcontent.api.security;

public final class VideoRateLimitPolicies {
  private VideoRateLimitPolicies() {}

  /** Anonymous transcript requests, per client address. */
  public static final String REQUEST = "video-transcript-request";

  /** Anonymous translation uploads, per client address. */
  public static final String TRANSLATE = "video-transcript-translation";

  /** Anonymous server translation requests, per client address. */
  public static final String TRANSLATION_REQUEST = "video-transcript-translation-request";

  /** Anonymous practice answers, per client address. */
  public static final String PRACTICE_ANSWER = "video-practice-answer";
}
