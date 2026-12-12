package io.trellis.learningcontent.api.security;

/** Flag names of the video feature; declared in the app's {@code FeatureFlags}. */
public final class VideoFeatureFlags {
  private VideoFeatureFlags() {}

  /** Release flag gating the video study and transcript endpoints until general availability. */
  public static final String TRANSCRIPTS = "videoTranscripts";
}
