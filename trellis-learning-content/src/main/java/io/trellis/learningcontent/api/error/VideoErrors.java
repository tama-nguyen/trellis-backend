package io.trellis.learningcontent.api.error;

import io.trellis.common.error.ConflictException;
import io.trellis.common.error.NotFoundException;
import io.trellis.common.error.TrellisException;

/** Exceptions of the video feature, so every entry point reports the same code and wording. */
public final class VideoErrors {
  private VideoErrors() {}

  public static TrellisException learnerRequired() {
    return new TrellisException(
        VideoErrorCode.VIDEO_LEARNER_REQUIRED,
        "A signed-in user account is required for video study");
  }

  public static NotFoundException transcriptNotFound(final String id) {
    return new NotFoundException(
        VideoErrorCode.VIDEO_TRANSCRIPT_NOT_FOUND, "Video transcript " + id + " not found");
  }

  public static NotFoundException translationNotFound(final String id, final String language) {
    return new NotFoundException(
        VideoErrorCode.VIDEO_TRANSLATION_NOT_FOUND,
        "No " + language + " translation of video transcript " + id);
  }

  public static NotFoundException translationRequestNotFound(
      final String id, final String language) {
    return new NotFoundException(
        VideoErrorCode.VIDEO_TRANSLATION_REQUEST_NOT_FOUND,
        "No " + language + " translation request for video transcript " + id);
  }

  public static ConflictException transcriptNotReady(final String id) {
    return new ConflictException(
        VideoErrorCode.VIDEO_TRANSCRIPT_NOT_READY, "Video transcript " + id + " is not ready");
  }
}
