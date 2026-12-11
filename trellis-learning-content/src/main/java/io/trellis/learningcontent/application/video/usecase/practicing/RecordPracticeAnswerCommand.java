package io.trellis.learningcontent.application.video.usecase.practicing;

import io.trellis.learningcontent.api.dto.PracticeExerciseKind;
import java.util.List;

/**
 * An answered exercise as the browser reports it. {@code learnerKey} is the browser's random
 * learner id, needed while the caller is not signed in. {@code userId} is a mock user the web sends
 * in development and is ignored unless {@code trellis.video.practice.accept-client-user-id} is on.
 */
public record RecordPracticeAnswerCommand(
    String userId,
    String learnerKey,
    String videoId,
    String transcriptId,
    String language,
    PracticeExerciseKind kind,
    Long segmentStartMs,
    Long segmentEndMs,
    String sentence,
    List<String> answers,
    Integer correctCount,
    Integer totalCount,
    Integer score) {
  public RecordPracticeAnswerCommand {
    answers = answers == null ? List.of() : List.copyOf(answers);
  }
}
