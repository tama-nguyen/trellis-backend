package io.trellis.identity.application.validation;

import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.CommandValidator;
import io.trellis.common.validation.Violations;
import io.trellis.identity.application.usecase.settings.UpdateAuthMethodSettingsCommand;
import org.springframework.stereotype.Component;

/** Validates shape and bounds of an administrator's sign-in method update. */
@Component
public class UpdateAuthMethodSettingsValidator
    implements CommandValidator<UpdateAuthMethodSettingsCommand> {
  static final int MAX_REASON_LENGTH = 500;
  static final String REQUIRED = "REQUIRED";
  static final String OUT_OF_RANGE = "OUT_OF_RANGE";
  static final String TOO_LONG = "TOO_LONG";

  @Override
  public void validate(
      final RequestContext ctx,
      final UpdateAuthMethodSettingsCommand command,
      final Violations violations) {
    violations.check(command.password() != null, "password", REQUIRED, "password is required");
    violations.check(command.google() != null, "google", REQUIRED, "google is required");
    violations.check(
        command.expectedRevision() != null && command.expectedRevision() >= 1,
        "expectedRevision",
        OUT_OF_RANGE,
        "expectedRevision must be at least 1");
    final String reason = command.reason();
    violations.check(
        reason != null && !reason.trim().isEmpty(), "reason", REQUIRED, "reason is required");
    violations.check(
        reason == null || reason.trim().length() <= MAX_REASON_LENGTH,
        "reason",
        TOO_LONG,
        "reason must be at most " + MAX_REASON_LENGTH + " characters");
  }
}
