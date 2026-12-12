package io.trellis.identity.infrastructure.persistence.settings;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/** Append-only revision row of {@code auth_method_setting_history}. */
@Entity
@Table(name = "auth_method_setting_history")
@Getter
@Setter
@NoArgsConstructor
public class AuthMethodSettingHistoryEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "auth_method_setting_history_ids")
  @SequenceGenerator(
      name = "auth_method_setting_history_ids",
      sequenceName = "auth_method_setting_history_id_seq",
      allocationSize = 1)
  @Column(name = "id", nullable = false)
  private Long id;

  @Column(name = "revision", nullable = false)
  private long revision;

  @Column(name = "password_enabled", nullable = false)
  private boolean passwordEnabled;

  @Column(name = "google_enabled", nullable = false)
  private boolean googleEnabled;

  @Column(name = "reason", nullable = false, length = 500)
  private String reason;

  @Column(name = "changed_by", nullable = false, length = 200)
  private String changedBy;

  @Column(name = "changed_at", nullable = false)
  private Instant changedAt;
}
