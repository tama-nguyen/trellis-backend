package io.trellis.learningcontent.domain.video.model;

import io.trellis.learningcontent.api.dto.PracticeExerciseKind;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.YoutubeVideoId;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * One answered practice exercise. Write-once history: it is never updated, so it carries no
 * version.
 *
 * @param id null before it is saved
 * @param userId the signed-in learner; null until sign-in exists for the video routes
 * @param learnerKey the browser's stand-in for the learner while there is no account; null when
 *     {@code userId} is set by a signed-in request that sent none
 * @param transcriptId null for a transcript that lives only in the browser (listening mode)
 * @param answers what the learner gave: typed words, the typed sentence, or the self-rating
 * @param score 0..100
 */
public record PracticeAnswer(
    Long id,
    Long userId,
    UUID learnerKey,
    YoutubeVideoId videoId,
    Long transcriptId,
    LanguageCode language,
    PracticeExerciseKind kind,
    long segmentStartMs,
    long segmentEndMs,
    String sentence,
    List<String> answers,
    int correctCount,
    int totalCount,
    int score,
    Instant answeredAt) {

  public PracticeAnswer {
    if (userId == null && learnerKey == null) {
      throw new IllegalArgumentException("An answer belongs to a user or a learner key");
    }
    Objects.requireNonNull(videoId, "videoId");
    Objects.requireNonNull(language, "language");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(sentence, "sentence");
    Objects.requireNonNull(answeredAt, "answeredAt");
    answers = List.copyOf(answers);
  }
}
