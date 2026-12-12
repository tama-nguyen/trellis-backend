package io.trellis.identity.application.validation;

import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.CommandValidator;
import io.trellis.common.validation.Violations;
import io.trellis.identity.api.error.IdentityErrors;
import io.trellis.identity.application.port.AuthProviderReadiness;
import io.trellis.identity.application.usecase.settings.UpdateAuthMethodSettingsCommand;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anti-lockout rules for sign-in method changes. These throw instead of adding violations because
 * clients branch on the dedicated error codes ({@code AUTH_LAST_METHOD_REQUIRED}, {@code
 * AUTH_PROVIDER_NOT_CONFIGURED}).
 */
@Component
@RequiredArgsConstructor
public class AuthMethodRulesValidator implements CommandValidator<UpdateAuthMethodSettingsCommand> {
  private static final int AFTER_SHAPE_CHECKS = 10;

  private final AuthProviderReadiness providerReadiness;

  @Override
  public int order() {
    return AFTER_SHAPE_CHECKS;
  }

  @Override
  public void validate(
      final RequestContext ctx,
      final UpdateAuthMethodSettingsCommand command,
      final Violations violations) {
    if (command.password() == null || command.google() == null) {
      return;
    }
    if (!command.password() && !command.google()) {
      throw IdentityErrors.authLastMethodRequired();
    }
    if (command.google() && !providerReadiness.isGoogleConfigured()) {
      throw IdentityErrors.authProviderNotConfigured();
    }
  }
}
