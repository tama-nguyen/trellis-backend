package io.trellis.learningcontent.api.error;

import io.trellis.common.error.NotFoundException;

/** Exceptions of the video feature, so every entry point reports the same code and wording. */
public final class VideoErrors {
  private VideoErrors() {}

  public static NotFoundException transcriptNotFound(final String id) {
    return new NotFoundException(
        VideoErrorCode.VIDEO_TRANSCRIPT_NOT_FOUND, "Video transcript " + id + " not found");
  }
}
