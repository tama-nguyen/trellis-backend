package io.trellis.learningcontent.domain.video.value;

import java.util.Objects;
import java.util.regex.Pattern;

/** The 11-character id YouTube gives a video. Also the contract's {@code videoId} pattern. */
public record YoutubeVideoId(String value) {
  private static final Pattern PATTERN = Pattern.compile("^[A-Za-z0-9_-]{11}$");

  public YoutubeVideoId {
    Objects.requireNonNull(value, "value");
    if (!isValid(value)) {
      throw new IllegalArgumentException("Not a YouTube video id");
    }
  }

  public static boolean isValid(final String candidate) {
    return candidate != null && PATTERN.matcher(candidate).matches();
  }
}
