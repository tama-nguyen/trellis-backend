package io.trellis.learningcontent.api.security;

/** Flag names of the video feature; declared in the app's {@code FeatureFlags}. */
public final class VideoFeatureFlags {
  private VideoFeatureFlags() {}

  /** The anonymous transcript endpoints; off by default, removed with the login phase. */
  public static final String TRANSCRIPTS = "videoTranscripts";
}
