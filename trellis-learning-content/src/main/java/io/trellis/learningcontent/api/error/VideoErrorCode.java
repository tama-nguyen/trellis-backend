package io.trellis.learningcontent.api.error;

import io.trellis.common.error.ErrorCategory;
import io.trellis.common.error.ErrorCode;

/** Error codes of the video feature; part of the API contract (clients branch on them). */
public enum VideoErrorCode implements ErrorCode {
  /** Unknown id, or an id that is not a decimal Long (both answer the same). */
  VIDEO_TRANSCRIPT_NOT_FOUND(ErrorCategory.NOT_FOUND, "Video transcript not found"),
  /** The requested change is not allowed from the current status. */
  VIDEO_TRANSCRIPT_INVALID_TRANSITION(
      ErrorCategory.CONFLICT, "Video transcript status does not allow this change");

  private final ErrorCategory category;
  private final String title;

  VideoErrorCode(final ErrorCategory category, final String title) {
    this.category = category;
    this.title = title;
  }

  @Override
  public String code() {
    return name();
  }

  @Override
  public ErrorCategory category() {
    return category;
  }

  @Override
  public String title() {
    return title;
  }
}
