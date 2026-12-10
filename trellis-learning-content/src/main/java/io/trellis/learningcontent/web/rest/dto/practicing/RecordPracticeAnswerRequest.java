package io.trellis.learningcontent.web.rest.dto.practicing;

import io.trellis.learningcontent.api.dto.PracticeExerciseKind;
import io.trellis.learningcontent.application.video.usecase.practicing.RecordPracticeAnswerCommand;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/** Body of an answered exercise; shape only, the rules are the application layer's. */
public record RecordPracticeAnswerRequest(
    String userId,
    String learnerKey,
    @NotNull String videoId,
    String transcriptId,
    @NotNull String language,
    @NotNull PracticeExerciseKind kind,
    @NotNull Long segmentStartMs,
    @NotNull Long segmentEndMs,
    @NotNull String sentence,
    @NotNull List<String> answers,
    @NotNull Integer correctCount,
    @NotNull Integer totalCount,
    @NotNull Integer score) {

  public RecordPracticeAnswerCommand toCommand() {
    return new RecordPracticeAnswerCommand(
        userId,
        learnerKey,
        videoId,
        transcriptId,
        language,
        kind,
        segmentStartMs,
        segmentEndMs,
        sentence,
        answers,
        correctCount,
        totalCount,
        score);
  }
}
