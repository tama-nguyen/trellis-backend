package io.trellis.learningcontent.api.dto;

/** What wrote a stored transcript translation. */
public enum TranslationEngine {
  /** The learner's browser, with its built-in on-device Translator API. */
  BROWSER_ON_DEVICE,
  /** The translation worker, for browsers without an on-device translator. */
  SERVER_MACHINE
}
