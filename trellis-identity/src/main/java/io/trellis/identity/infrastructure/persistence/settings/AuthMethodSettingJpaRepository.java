package io.trellis.identity.infrastructure.persistence.settings;

import java.time.Instant;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

/** Native SQL over {@code auth_method_setting} (ADR 0004). */
public interface AuthMethodSettingJpaRepository
    extends JpaRepository<AuthMethodSettingEntity, Short> {

  @Query(
      value =
          """
          SELECT s.* FROM auth_method_setting s
           WHERE s.id = 1
          """,
      nativeQuery = true)
  Optional<AuthMethodSettingEntity> findSingleton();

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      value =
          """
          UPDATE auth_method_setting
             SET password_enabled = :passwordEnabled,
                 google_enabled = :googleEnabled,
                 updated_at = :updatedAt,
                 updated_by = :updatedBy,
                 version = :nextVersion
           WHERE id = 1
             AND version = :expectedVersion
          """,
      nativeQuery = true)
  int updateIfVersionMatches(
      @Param("passwordEnabled") boolean passwordEnabled,
      @Param("googleEnabled") boolean googleEnabled,
      @Param("updatedAt") Instant updatedAt,
      @Param("updatedBy") String updatedBy,
      @Param("nextVersion") long nextVersion,
      @Param("expectedVersion") long expectedVersion);
}
