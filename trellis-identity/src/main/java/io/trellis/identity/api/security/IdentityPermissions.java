package io.trellis.identity.api.security;

import io.trellis.common.security.PermissionCatalog;

/**
 * Permissions of the identity module. Granted to {@code platform-admin} by {@code
 * 005-auth-method-settings.sql}.
 */
@PermissionCatalog
public final class IdentityPermissions {
  /** Read sign-in method settings and their revision history. */
  public static final String SETTINGS_READ = "settings:read";

  /** Change enabled sign-in methods. */
  public static final String SETTINGS_WRITE = "settings:write";

  private IdentityPermissions() {}
}
