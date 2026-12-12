package io.trellis.identity.domain.settings;

import java.time.Instant;
import java.util.Objects;

/** Singleton platform settings controlling which user sign-in methods are enabled. */
public record AuthMethodSettings(
    boolean passwordEnabled,
    boolean googleEnabled,
    long revision,
    Instant updatedAt,
    String updatedBy) {

  public AuthMethodSettings {
    if (revision < 1) {
      throw new IllegalArgumentException("revision must be at least 1");
    }
    Objects.requireNonNull(updatedAt, "updatedAt");
    Objects.requireNonNull(updatedBy, "updatedBy");
  }
}
