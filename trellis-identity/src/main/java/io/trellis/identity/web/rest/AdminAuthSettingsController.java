package io.trellis.identity.web.rest;

import io.trellis.common.context.RequestContext;
import io.trellis.identity.application.usecase.settings.GetAuthMethodSettingsUseCase;
import io.trellis.identity.application.usecase.settings.UpdateAuthMethodSettingsUseCase;
import io.trellis.identity.application.view.AdminAuthMethodSettingsView;
import io.trellis.identity.web.rest.dto.settings.UpdateAuthMethodSettingsRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Admin endpoints for inspecting and updating platform sign-in method toggles. */
@RestController
@RequestMapping("/api/admin/settings/auth-methods")
@RequiredArgsConstructor
class AdminAuthSettingsController {
  private final GetAuthMethodSettingsUseCase getSettings;
  private final UpdateAuthMethodSettingsUseCase updateSettings;

  @GetMapping
  AdminAuthMethodSettingsView getAuthMethods(final RequestContext ctx) {
    return getSettings.execute(ctx);
  }

  @PutMapping
  AdminAuthMethodSettingsView updateAuthMethods(
      final RequestContext ctx, @Valid @RequestBody final UpdateAuthMethodSettingsRequest request) {
    return updateSettings.execute(ctx, request.toCommand());
  }
}
