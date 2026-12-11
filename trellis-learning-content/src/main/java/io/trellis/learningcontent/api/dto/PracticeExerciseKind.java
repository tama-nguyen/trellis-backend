package io.trellis.learningcontent.api.dto;

/** Which practice exercise an answer belongs to. */
public enum PracticeExerciseKind {
  /** Hidden words typed back (the fill-in drill and saved-sentence lessons). */
  FILL_BLANK,
  /** The whole sentence typed from listening. */
  DICTATION,
  /** Listen, repeat, compare; the answer is the learner's own rating. */
  SHADOWING
}
