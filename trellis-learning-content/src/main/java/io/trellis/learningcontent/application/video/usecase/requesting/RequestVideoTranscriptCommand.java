package io.trellis.learningcontent.application.video.usecase.requesting;

/**
 * Raw request values: the validator, not the type, decides whether they are acceptable.
 *
 * @param translateTo null when no translation is wanted
 * @param preferHostedCaptions the requester cannot hear the video itself, so the worker should try
 *     the hosted caption service first
 */
public record RequestVideoTranscriptCommand(
    String videoId, String language, String translateTo, boolean preferHostedCaptions) {}
