package io.trellis.learningcontent.api.dto;

/** Lifecycle of a transcript request; the worker moves it out of {@code PENDING} exactly once. */
public enum TranscriptStatus {
  PENDING,
  READY,
  FAILED
}
