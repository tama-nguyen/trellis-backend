package io.trellis.learningcontent.application.video.usecase.requesting;

/**
 * Raw request values: the validator, not the type, decides whether they are acceptable.
 *
 * @param translateTo null when no translation is wanted
 */
public record RequestVideoTranscriptCommand(String videoId, String language, String translateTo) {}
