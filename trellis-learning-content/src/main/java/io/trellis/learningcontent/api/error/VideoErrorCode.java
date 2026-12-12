package io.trellis.learningcontent.api.error;

import io.trellis.common.error.ErrorCategory;
import io.trellis.common.error.ErrorCode;

/** Error codes of the video feature; part of the API contract (clients branch on them). */
public enum VideoErrorCode implements ErrorCode {
  /** Video study requires a signed-in user account (service or anonymous actors cannot study). */
  VIDEO_LEARNER_REQUIRED(
      ErrorCategory.FORBIDDEN, "A signed-in user account is required for video study"),
  /** Unknown id, or an id that is not a decimal Long (both answer the same). */
  VIDEO_TRANSCRIPT_NOT_FOUND(ErrorCategory.NOT_FOUND, "Video transcript not found"),
  /** No stored translation of the transcript into the asked language. */
  VIDEO_TRANSLATION_NOT_FOUND(ErrorCategory.NOT_FOUND, "Video transcript translation not found"),
  /** No server translation was requested for the transcript and language. */
  VIDEO_TRANSLATION_REQUEST_NOT_FOUND(
      ErrorCategory.NOT_FOUND, "Video transcript translation request not found"),
  /** Translations are only accepted for a ready transcript. */
  VIDEO_TRANSCRIPT_NOT_READY(ErrorCategory.CONFLICT, "Video transcript is not ready"),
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
