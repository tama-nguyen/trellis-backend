package io.trellis.identity.domain.settings;

import java.time.Instant;
import java.util.Objects;

/** One historical revision of the platform sign-in method settings. */
public record AuthMethodSettingRevision(
    long revision,
    boolean passwordEnabled,
    boolean googleEnabled,
    String reason,
    String changedBy,
    Instant changedAt) {

  public AuthMethodSettingRevision {
    Objects.requireNonNull(reason, "reason");
    Objects.requireNonNull(changedBy, "changedBy");
    Objects.requireNonNull(changedAt, "changedAt");
  }
}
