package io.trellis.learningcontent.api.dto;

/** What the worker reports back: a finished transcript or a failure. */
public enum TranscriptOutcome {
  READY,
  FAILED
}
