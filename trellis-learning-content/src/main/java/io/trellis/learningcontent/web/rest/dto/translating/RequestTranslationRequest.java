package io.trellis.learningcontent.web.rest.dto.translating;

import io.trellis.learningcontent.application.video.usecase.translating.RequestServerTranslationCommand;
import jakarta.validation.constraints.NotNull;

/** Body of a server translation request; shape only, the rules are the application layer's. */
public record RequestTranslationRequest(@NotNull String targetLanguage) {

  public RequestServerTranslationCommand toCommand() {
    return new RequestServerTranslationCommand(targetLanguage);
  }
}
