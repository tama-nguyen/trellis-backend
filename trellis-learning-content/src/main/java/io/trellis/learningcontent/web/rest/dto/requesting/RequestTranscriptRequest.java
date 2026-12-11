package io.trellis.learningcontent.web.rest.dto.requesting;

import io.trellis.learningcontent.application.video.usecase.requesting.RequestVideoTranscriptCommand;
import jakarta.validation.constraints.NotNull;

/**
 * Body of a transcript request. Bean Validation checks shape only; {@code
 * RequestVideoTranscriptValidator} owns the id pattern and the language list.
 *
 * @param translateTo omit or null for no translation
 * @param preferHostedCaptions true when the requesting browser has no way to hear the video itself
 *     (phones and tablets), so the worker tries the hosted caption service before YouTube; omit or
 *     null for false
 */
public record RequestTranscriptRequest(
    @NotNull String videoId,
    @NotNull String language,
    String translateTo,
    Boolean preferHostedCaptions) {
  public RequestVideoTranscriptCommand toCommand() {
    return new RequestVideoTranscriptCommand(
        videoId, language, translateTo, Boolean.TRUE.equals(preferHostedCaptions));
  }
}
