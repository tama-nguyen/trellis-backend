package io.trellis.learningcontent.application.video.view;

import jakarta.validation.constraints.NotNull;
import java.time.Instant;

/** Acknowledgement of a recorded answer. */
public record PracticeAnswerView(@NotNull String id, @NotNull Instant answeredAt) {}
