package io.trellis.identity.application.view;

import io.trellis.identity.domain.settings.AuthMethodSettingRevision;
import io.trellis.identity.domain.settings.AuthMethodSettings;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

/** Current sign-in method settings, OIDC provider readiness, and revision history for admins. */
public record AdminAuthMethodSettingsView(
    @NotNull AuthMethodsView authMethods,
    @NotNull boolean googleConfigured,
    @NotNull long revision,
    @NotNull Instant updatedAt,
    @NotNull String updatedBy,
    @NotNull List<AuthMethodSettingHistoryView> history) {

  public static AdminAuthMethodSettingsView of(
      final AuthMethodSettings settings,
      final boolean googleConfigured,
      final List<AuthMethodSettingRevision> history) {
    return new AdminAuthMethodSettingsView(
        new AuthMethodsView(settings.passwordEnabled(), settings.googleEnabled()),
        googleConfigured,
        settings.revision(),
        settings.updatedAt(),
        settings.updatedBy(),
        history.stream().map(AuthMethodSettingHistoryView::of).toList());
  }
}
