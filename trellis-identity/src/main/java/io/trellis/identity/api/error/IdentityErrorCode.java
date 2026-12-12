package io.trellis.identity.api.error;

import io.trellis.common.error.ErrorCategory;
import io.trellis.common.error.ErrorCode;

/** Stable wire codes for native user and session failures. */
public enum IdentityErrorCode implements ErrorCode {
  INVALID_CREDENTIALS(ErrorCategory.UNAUTHENTICATED, "Invalid credentials"),
  EMAIL_NOT_VERIFIED(ErrorCategory.FORBIDDEN, "Email verification required"),
  REFRESH_TOKEN_INVALID(ErrorCategory.UNAUTHENTICATED, "Refresh token invalid"),
  ACTION_TOKEN_INVALID(ErrorCategory.VALIDATION, "Action token invalid or expired"),
  USER_ALREADY_EXISTS(ErrorCategory.CONFLICT, "User already exists"),
  USER_DISABLED(ErrorCategory.FORBIDDEN, "User disabled"),
  AUTH_METHOD_DISABLED(ErrorCategory.FORBIDDEN, "Sign-in method disabled"),
  AUTH_LAST_METHOD_REQUIRED(
      ErrorCategory.VALIDATION, "At least one sign-in method must remain enabled"),
  AUTH_PROVIDER_NOT_CONFIGURED(ErrorCategory.VALIDATION, "Sign-in provider is not configured"),
  AUTH_SETTINGS_CONFLICT(ErrorCategory.CONFLICT, "Sign-in settings changed concurrently");

  private final ErrorCategory category;
  private final String title;

  IdentityErrorCode(ErrorCategory category, String title) {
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
