package io.trellis.learningcontent.application.video.usecase.translating;

/** Asks the server to translate a ready transcript into {@code targetLanguage}. */
public record RequestServerTranslationCommand(String targetLanguage) {}
