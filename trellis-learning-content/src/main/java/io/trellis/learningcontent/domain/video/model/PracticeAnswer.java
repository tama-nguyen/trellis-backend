package io.trellis.learningcontent.domain.video.model;

import io.trellis.learningcontent.api.dto.PracticeExerciseKind;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.YoutubeVideoId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

/**
 * One answered practice exercise. Write-once history: it is never updated, so it carries no
 * version.
 *
 * @param id null before it is saved
 * @param learnerId the {@code video_learner} that answered
 * @param studyDate the answer's calendar day in the learner's time zone, fixed at write time so a
 *     later time-zone change does not move history
 * @param transcriptId null for a transcript that lives only in the browser (listening mode)
 * @param answers what the learner gave: typed words, the typed sentence, or the self-rating
 * @param score 0..100
 */
public record PracticeAnswer(
    Long id,
    long learnerId,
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
    Instant answeredAt,
    LocalDate studyDate) {

  public PracticeAnswer {
    Objects.requireNonNull(videoId, "videoId");
    Objects.requireNonNull(language, "language");
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(sentence, "sentence");
    Objects.requireNonNull(answeredAt, "answeredAt");
    Objects.requireNonNull(studyDate, "studyDate");
    answers = List.copyOf(answers);
  }
}
