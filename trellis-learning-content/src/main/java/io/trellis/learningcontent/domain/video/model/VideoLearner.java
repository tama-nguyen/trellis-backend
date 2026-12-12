package io.trellis.learningcontent.domain.video.model;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * The signed-in learner of the video study feature, mapped 1-1 to {@code Actor.id()} ({@code
 * subject}: a native decimal user id or an encoded external principal {@code oidc-user:<sha256>}).
 * Owns study time zone, daily spaced-repetition limits and streak state without coupling this
 * module to {@code trellis-identity}.
 */
public record VideoLearner(
    Long id,
    String subject,
    String timeZone,
    int dailyNewLimit,
    int dailyReviewLimit,
    int currentStreak,
    int longestStreak,
    LocalDate lastStudyDate,
    Instant createdAt,
    Instant updatedAt,
    long version) {
  public static final String AGGREGATE_TYPE = "VideoLearner";
  public static final String DEFAULT_TIME_ZONE = "UTC";
  public static final int DEFAULT_DAILY_NEW_LIMIT = 20;
  public static final int DEFAULT_DAILY_REVIEW_LIMIT = 200;
  public static final int MAX_DAILY_NEW_LIMIT = 500;
  public static final int MAX_DAILY_REVIEW_LIMIT = 2_000;

  public VideoLearner {
    Objects.requireNonNull(subject, "subject");
    if (subject.isBlank()) {
      throw new IllegalArgumentException("subject must not be blank");
    }
    Objects.requireNonNull(timeZone, "timeZone");
    if (timeZone.isBlank()) {
      throw new IllegalArgumentException("timeZone must not be blank");
    }
    if (dailyNewLimit < 0 || dailyNewLimit > MAX_DAILY_NEW_LIMIT) {
      throw new IllegalArgumentException("dailyNewLimit out of range");
    }
    if (dailyReviewLimit < 0 || dailyReviewLimit > MAX_DAILY_REVIEW_LIMIT) {
      throw new IllegalArgumentException("dailyReviewLimit out of range");
    }
    if (currentStreak < 0 || longestStreak < currentStreak) {
      throw new IllegalArgumentException("invalid streak bounds");
    }
    Objects.requireNonNull(createdAt, "createdAt");
    Objects.requireNonNull(updatedAt, "updatedAt");
  }

  public static VideoLearner draft(final String subject, final Instant now) {
    return new VideoLearner(
        null,
        subject,
        DEFAULT_TIME_ZONE,
        DEFAULT_DAILY_NEW_LIMIT,
        DEFAULT_DAILY_REVIEW_LIMIT,
        0,
        0,
        null,
        now,
        now,
        1L);
  }

  public VideoLearner updateSettings(
      final String nextTimeZone,
      final int nextDailyNewLimit,
      final int nextDailyReviewLimit,
      final Instant now) {
    return new VideoLearner(
        id,
        subject,
        nextTimeZone,
        nextDailyNewLimit,
        nextDailyReviewLimit,
        currentStreak,
        longestStreak,
        lastStudyDate,
        createdAt,
        now,
        version + 1);
  }
}
