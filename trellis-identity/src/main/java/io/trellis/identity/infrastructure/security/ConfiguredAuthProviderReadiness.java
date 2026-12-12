package io.trellis.identity.infrastructure.security;

import io.trellis.identity.IdentityProperties;
import io.trellis.identity.application.port.AuthProviderReadiness;
import io.trellis.platform.security.SecurityProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * A JWT key source alone does not prove the Google identity provider exists, so the operator's
 * explicit declaration is required as well.
 */
@Component
@RequiredArgsConstructor
class ConfiguredAuthProviderReadiness implements AuthProviderReadiness {
  private final SecurityProperties securityProperties;
  private final IdentityProperties identityProperties;

  @Override
  public boolean isGoogleConfigured() {
    return securityProperties.hasKeySource() && identityProperties.googleIdpConfigured();
  }
}
