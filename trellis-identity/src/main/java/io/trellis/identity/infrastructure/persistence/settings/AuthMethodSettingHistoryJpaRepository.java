package io.trellis.identity.infrastructure.persistence.settings;

import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Native SQL over {@code auth_method_setting_history} (ADR 0004). */
public interface AuthMethodSettingHistoryJpaRepository
    extends JpaRepository<AuthMethodSettingHistoryEntity, Long> {

  @Query(
      value =
          """
          SELECT h.* FROM auth_method_setting_history h
           ORDER BY h.revision DESC
           LIMIT :limit
          """,
      nativeQuery = true)
  List<AuthMethodSettingHistoryEntity> findRecent(@Param("limit") int limit);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      value =
          """
          INSERT INTO auth_method_setting_history
                 (revision, password_enabled, google_enabled, reason, changed_by, changed_at)
          VALUES (:revision, :passwordEnabled, :googleEnabled, :reason, :changedBy, :changedAt)
          """,
      nativeQuery = true)
  int append(
      @Param("revision") long revision,
      @Param("passwordEnabled") boolean passwordEnabled,
      @Param("googleEnabled") boolean googleEnabled,
      @Param("reason") String reason,
      @Param("changedBy") String changedBy,
      @Param("changedAt") Instant changedAt);
}
