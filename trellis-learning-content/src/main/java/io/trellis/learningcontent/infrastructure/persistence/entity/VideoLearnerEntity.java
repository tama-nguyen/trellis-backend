package io.trellis.learningcontent.infrastructure.persistence.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.SequenceGenerator;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Row of {@code video_learner}. {@code version} is guarded explicitly by native {@code UPDATE}
 * statements (ADR 0004).
 */
@Entity
@Table(name = "video_learner")
@Getter
@Setter
@NoArgsConstructor
public class VideoLearnerEntity {

  @Id
  @GeneratedValue(strategy = GenerationType.SEQUENCE, generator = "video_learner_ids")
  @SequenceGenerator(
      name = "video_learner_ids",
      sequenceName = "video_learner_id_seq",
      allocationSize = 1)
  @Column(name = "id", nullable = false)
  private Long id;

  @Column(name = "subject", nullable = false, length = 200)
  private String subject;

  @Column(name = "time_zone", nullable = false, length = 64)
  private String timeZone;

  @Column(name = "daily_new_limit", nullable = false)
  private int dailyNewLimit;

  @Column(name = "daily_review_limit", nullable = false)
  private int dailyReviewLimit;

  @Column(name = "current_streak", nullable = false)
  private int currentStreak;

  @Column(name = "longest_streak", nullable = false)
  private int longestStreak;

  @Column(name = "last_study_date")
  private LocalDate lastStudyDate;

  @Column(name = "created_at", nullable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(name = "version", nullable = false)
  private long version;
}
