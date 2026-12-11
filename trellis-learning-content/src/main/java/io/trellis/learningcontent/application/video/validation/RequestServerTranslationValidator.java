package io.trellis.learningcontent.application.video.validation;

import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.CommandValidator;
import io.trellis.common.validation.Violations;
import io.trellis.learningcontent.application.video.usecase.translating.RequestServerTranslationCommand;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import org.springframework.stereotype.Component;

/**
 * The target must be a supported language; whether it differs from the source needs the transcript.
 */
@Component
public class RequestServerTranslationValidator
    implements CommandValidator<RequestServerTranslationCommand> {
  static final String FIELD_TARGET = "targetLanguage";
  static final String UNSUPPORTED = "UNSUPPORTED";

  @Override
  public void validate(
      final RequestContext ctx,
      final RequestServerTranslationCommand command,
      final Violations violations) {
    violations.check(
        LanguageCode.isSupported(command.targetLanguage()),
        FIELD_TARGET,
        UNSUPPORTED,
        "targetLanguage is not a supported language tag");
  }
}
