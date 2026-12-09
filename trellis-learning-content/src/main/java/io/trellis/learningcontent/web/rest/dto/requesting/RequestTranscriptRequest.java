package io.trellis.learningcontent.web.rest.dto.requesting;

import io.trellis.learningcontent.application.video.usecase.requesting.RequestVideoTranscriptCommand;
import jakarta.validation.constraints.NotNull;

/**
 * Body of a transcript request. Bean Validation checks shape only; {@code
 * RequestVideoTranscriptValidator} owns the id pattern and the language list.
 *
 * @param translateTo omit or null for no translation
 */
public record RequestTranscriptRequest(
    @NotNull String videoId, @NotNull String language, String translateTo) {
  public RequestVideoTranscriptCommand toCommand() {
    return new RequestVideoTranscriptCommand(videoId, language, translateTo);
  }
}
