package io.trellis.learningcontent.application.video.validation;

import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.CommandValidator;
import io.trellis.common.validation.Violations;
import io.trellis.learningcontent.application.video.usecase.requesting.RequestVideoTranscriptCommand;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.YoutubeVideoId;
import org.springframework.stereotype.Component;

/**
 * Rules of a transcript request. The endpoint is anonymous, so these are also what keeps arbitrary
 * input from becoming rows and upstream fetches: only well-formed video ids and a closed list of
 * languages get through.
 */
@Component
public class RequestVideoTranscriptValidator
    implements CommandValidator<RequestVideoTranscriptCommand> {
  static final String FIELD_VIDEO_ID = "videoId";
  static final String FIELD_LANGUAGE = "language";
  static final String FIELD_TRANSLATE_TO = "translateTo";
  static final String INVALID = "INVALID";
  static final String UNSUPPORTED = "UNSUPPORTED";
  static final String SAME_AS_LANGUAGE = "SAME_AS_LANGUAGE";

  @Override
  public void validate(
      final RequestContext ctx,
      final RequestVideoTranscriptCommand command,
      final Violations violations) {
    violations.check(
        YoutubeVideoId.isValid(command.videoId()),
        FIELD_VIDEO_ID,
        INVALID,
        "videoId must be an 11-character YouTube video id");
    violations.check(
        LanguageCode.isSupported(command.language()),
        FIELD_LANGUAGE,
        UNSUPPORTED,
        "language is not a supported language tag");
    if (command.translateTo() != null) {
      violations.check(
          LanguageCode.isSupported(command.translateTo()),
          FIELD_TRANSLATE_TO,
          UNSUPPORTED,
          "translateTo is not a supported language tag");
      violations.check(
          !command.translateTo().equals(command.language()),
          FIELD_TRANSLATE_TO,
          SAME_AS_LANGUAGE,
          "translateTo must differ from language");
    }
  }
}
