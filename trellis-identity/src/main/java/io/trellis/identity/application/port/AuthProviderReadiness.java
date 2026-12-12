package io.trellis.identity.application.port;

/** Whether an external sign-in provider is actually usable, as declared by the operator. */
public interface AuthProviderReadiness {

  boolean isGoogleConfigured();
}
