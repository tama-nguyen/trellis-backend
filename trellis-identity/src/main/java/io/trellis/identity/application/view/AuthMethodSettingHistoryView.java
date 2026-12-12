package io.trellis.identity.application.view;

import io.trellis.identity.domain.settings.AuthMethodSettingRevision;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** Historical revision entry for sign-in method settings. */
public record AuthMethodSettingHistoryView(
    @NotNull long revision,
    @NotNull boolean password,
    @NotNull boolean google,
    @NotNull String reason,
    @NotNull String changedBy,
    @NotNull Instant changedAt) {

  public static AuthMethodSettingHistoryView of(final AuthMethodSettingRevision entry) {
    return new AuthMethodSettingHistoryView(
        entry.revision(),
        entry.passwordEnabled(),
        entry.googleEnabled(),
        entry.reason(),
        entry.changedBy(),
        entry.changedAt());
  }
}
