package io.trellis.learningcontent.application.video.usecase.practicing;

import io.trellis.learningcontent.api.dto.PracticeExerciseKind;
import java.util.List;

/**
 * An answered exercise as the browser reports it; the learner is always the signed-in caller, never
 * a value from the body.
 */
public record RecordPracticeAnswerCommand(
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
