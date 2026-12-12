package io.trellis.identity.application.view;

import io.trellis.identity.api.dto.AuthMethods;
import jakarta.validation.constraints.NotNull;

/** Enabled user sign-in methods returned by admin settings endpoints. */
public record AuthMethodsView(@NotNull boolean password, @NotNull boolean google) {

  public static AuthMethodsView of(final AuthMethods methods) {
    return new AuthMethodsView(methods.password(), methods.google());
  }
}
