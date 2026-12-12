package io.trellis.identity.application.usecase.settings;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.Audited;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.ValidationPipeline;
import io.trellis.identity.api.error.IdentityErrors;
import io.trellis.identity.api.security.IdentityAuditActions;
import io.trellis.identity.api.security.IdentityPermissions;
import io.trellis.identity.application.port.AuthMethodSettingsRepository;
import io.trellis.identity.application.port.AuthProviderReadiness;
import io.trellis.identity.application.view.AdminAuthMethodSettingsView;
import io.trellis.identity.domain.settings.AuthMethodSettings;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Updates enabled user sign-in methods with optimistic revision checking, anti-lockout rules, and
 * transactional audit recording.
 */
@Service
@RequiredArgsConstructor
public class UpdateAuthMethodSettingsUseCase {
  private final AuthMethodSettingsRepository settingsRepository;
  private final AuthProviderReadiness providerReadiness;
  private final ValidationPipeline<UpdateAuthMethodSettingsCommand> validationPipeline;
  private final Clock clock;

  @RequiresPermission(anyOf = IdentityPermissions.SETTINGS_WRITE)
  @Transactional
  @Audited(
      action = IdentityAuditActions.AUTH_METHODS_UPDATED,
      aggregateType = IdentityAuditActions.AUTH_SETTINGS_AGGREGATE_TYPE)
  @Observed(name = "identity.settings.auth-methods.update")
  public AdminAuthMethodSettingsView execute(
      final RequestContext ctx, final UpdateAuthMethodSettingsCommand command) {
    validationPipeline.validate(ctx, command);

    final boolean googleConfigured = providerReadiness.isGoogleConfigured();

    final AuthMethodSettings next =
        new AuthMethodSettings(
            command.password(),
            command.google(),
            command.expectedRevision() + 1,
            clock.instant(),
            ctx.actor().id());
    if (!settingsRepository.update(next, command.expectedRevision(), command.reason().trim())) {
      throw IdentityErrors.authSettingsConflict();
    }
    return AdminAuthMethodSettingsView.of(
        next,
        googleConfigured,
        settingsRepository.listHistory(GetAuthMethodSettingsUseCase.HISTORY_LIMIT));
  }
}
