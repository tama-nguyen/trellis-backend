package io.trellis.identity.api.dto;

import jakarta.validation.constraints.NotNull;

/** Enabled user sign-in methods exposed in {@code GET /api/app-config}. */
public record AuthMethods(@NotNull boolean password, @NotNull boolean google) {
  public static final AuthMethods DEFAULT = new AuthMethods(true, false);
}
