package io.trellis.learningcontent.infrastructure.persistence;

import io.trellis.learningcontent.application.video.port.VideoLearnerRepository;
import io.trellis.learningcontent.domain.video.model.VideoLearner;
import io.trellis.learningcontent.infrastructure.persistence.entity.VideoLearnerEntity;
import io.trellis.platform.persistence.jdbc.JdbcSupport;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

/**
 * Implements {@link VideoLearnerRepository}. First-time creation uses {@code INSERT ... ON CONFLICT
 * DO NOTHING} followed by {@code SELECT}, so concurrent first requests for the same signed-in user
 * converge on one row without burning sequence values on later reads.
 */
@Repository
@RequiredArgsConstructor
class JpaVideoLearnerRepository implements VideoLearnerRepository {
  private final VideoLearnerJpaRepository learners;

  @Override
  public VideoLearner findOrCreate(final VideoLearner draft) {
    final Optional<VideoLearnerEntity> existing = learners.findBySubject(draft.subject());
    if (existing.isPresent()) {
      return toDomain(existing.get());
    }
    learners.insertIfAbsent(
        draft.subject(),
        draft.timeZone(),
        draft.dailyNewLimit(),
        draft.dailyReviewLimit(),
        draft.createdAt());
    return learners
        .findBySubject(draft.subject())
        .map(JpaVideoLearnerRepository::toDomain)
        .orElseThrow(() -> new IllegalStateException("VideoLearner vanished after insertIfAbsent"));
  }

  @Override
  public void updateSettings(final VideoLearner next) {
    final int rows =
        learners.updateSettingsIfVersionMatches(
            next.id(),
            next.timeZone(),
            next.dailyNewLimit(),
            next.dailyReviewLimit(),
            next.updatedAt(),
            next.version(),
            next.version() - 1);
    JdbcSupport.requireUpdated(rows, VideoLearner.AGGREGATE_TYPE, String.valueOf(next.id()));
  }

  private static VideoLearner toDomain(final VideoLearnerEntity row) {
    return new VideoLearner(
        row.getId(),
        row.getSubject(),
        row.getTimeZone(),
        row.getDailyNewLimit(),
        row.getDailyReviewLimit(),
        row.getCurrentStreak(),
        row.getLongestStreak(),
        row.getLastStudyDate(),
        row.getCreatedAt(),
        row.getUpdatedAt(),
        row.getVersion());
  }
}
