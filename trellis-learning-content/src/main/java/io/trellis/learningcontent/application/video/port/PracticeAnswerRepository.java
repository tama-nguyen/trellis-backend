package io.trellis.learningcontent.application.video.port;

import io.trellis.learningcontent.domain.video.model.PracticeAnswer;

/** Port to {@code video_practice_answer}. Runs inside the caller's transaction. */
public interface PracticeAnswerRepository {
  /** Appends the answer and returns it with its id. */
  PracticeAnswer append(PracticeAnswer answer);
}
