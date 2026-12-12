package io.trellis.identity.infrastructure.persistence.settings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Singleton row of {@code auth_method_setting} ({@code id = 1}). */
@Entity
@Table(name = "auth_method_setting")
@Getter
@Setter
@NoArgsConstructor
public class AuthMethodSettingEntity {

  @Id
  @Column(name = "id", nullable = false)
  private Short id;

  @Column(name = "password_enabled", nullable = false)
  private boolean passwordEnabled;

  @Column(name = "google_enabled", nullable = false)
  private boolean googleEnabled;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "updated_by", nullable = false, length = 200)
  private String updatedBy;

  @Column(name = "version", nullable = false)
  private long version;
}
