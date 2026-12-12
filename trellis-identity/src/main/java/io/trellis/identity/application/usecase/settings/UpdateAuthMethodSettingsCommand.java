package io.trellis.identity.application.usecase.settings;

/** New platform sign-in method toggles submitted by an administrator. */
public record UpdateAuthMethodSettingsCommand(
    Boolean password, Boolean google, Long expectedRevision, String reason) {}
