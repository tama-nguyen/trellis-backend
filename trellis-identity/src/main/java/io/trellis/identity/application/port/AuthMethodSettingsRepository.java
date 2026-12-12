package io.trellis.identity.application.port;

import io.trellis.identity.api.dto.AuthMethods;
import io.trellis.identity.domain.settings.AuthMethodSettingRevision;
import io.trellis.identity.domain.settings.AuthMethodSettings;
import java.util.List;

/**
 * Persistence port for platform sign-in method toggles. {@code trellis-app} reads {@link
 * #currentMethods()} directly for {@code GET /api/app-config}.
 */
public interface AuthMethodSettingsRepository {

  AuthMethods currentMethods();

  AuthMethodSettings load();

  List<AuthMethodSettingRevision> listHistory(int limit);

  boolean update(AuthMethodSettings next, long expectedRevision, String reason);
}
