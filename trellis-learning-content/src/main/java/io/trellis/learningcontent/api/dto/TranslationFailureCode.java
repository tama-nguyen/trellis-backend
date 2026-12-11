package io.trellis.learningcontent.api.dto;

/**
 * Why the server could not translate a transcript; the worker reports it and clients branch on it.
 */
public enum TranslationFailureCode {
  /** No translation provider is configured on the worker (no API key). Retried after the delay. */
  NOT_CONFIGURED,
  /** The provider answered, but not with one translation per segment. Retried after the delay. */
  OUTPUT_INVALID,
  /** The provider failed or refused the request. Retried after the delay. */
  UPSTREAM_ERROR
}
