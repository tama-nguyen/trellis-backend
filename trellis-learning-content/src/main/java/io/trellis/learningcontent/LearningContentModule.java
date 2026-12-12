package io.trellis.learningcontent;

import io.trellis.common.validation.CommandValidator;
import io.trellis.common.validation.ValidationPipeline;
import io.trellis.learningcontent.application.video.usecase.identifying.UpdateVideoLearnerSettingsCommand;
import io.trellis.learningcontent.application.video.usecase.practicing.RecordPracticeAnswerCommand;
import io.trellis.learningcontent.application.video.usecase.recording.RecordTranscriptResultCommand;
import io.trellis.learningcontent.application.video.usecase.recording.RecordTranslationResultCommand;
import io.trellis.learningcontent.application.video.usecase.requesting.RequestVideoTranscriptCommand;
import io.trellis.learningcontent.application.video.usecase.translating.RequestServerTranslationCommand;
import io.trellis.learningcontent.application.video.usecase.translating.SaveTranscriptTranslationCommand;
import io.trellis.learningcontent.domain.course.model.CourseDetails;
import java.util.List;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.ComponentScan;

/**
 * Registers the module: adding the Gradle dependency to {@code trellis-app} is all the application
 * needs. Scans only the sub-packages, so this class is not picked up a second time.
 */
@AutoConfiguration
@ComponentScan(
    basePackages = {
      "io.trellis.learningcontent.application",
      "io.trellis.learningcontent.infrastructure",
      "io.trellis.learningcontent.web"
    })
public class LearningContentModule {

  @Bean
  ValidationPipeline<CourseDetails> courseValidationPipeline(
      final List<CommandValidator<CourseDetails>> validators) {
    return new ValidationPipeline<>(validators);
  }

  @Bean
  ValidationPipeline<RequestVideoTranscriptCommand> requestVideoTranscriptValidationPipeline(
      final List<CommandValidator<RequestVideoTranscriptCommand>> validators) {
    return new ValidationPipeline<>(validators);
  }

  @Bean
  ValidationPipeline<RecordTranscriptResultCommand> recordTranscriptResultValidationPipeline(
      final List<CommandValidator<RecordTranscriptResultCommand>> validators) {
    return new ValidationPipeline<>(validators);
  }

  @Bean
  ValidationPipeline<SaveTranscriptTranslationCommand> saveTranscriptTranslationValidationPipeline(
      final List<CommandValidator<SaveTranscriptTranslationCommand>> validators) {
    return new ValidationPipeline<>(validators);
  }

  @Bean
  ValidationPipeline<RequestServerTranslationCommand> requestServerTranslationValidationPipeline(
      final List<CommandValidator<RequestServerTranslationCommand>> validators) {
    return new ValidationPipeline<>(validators);
  }

  @Bean
  ValidationPipeline<RecordTranslationResultCommand> recordTranslationResultValidationPipeline(
      final List<CommandValidator<RecordTranslationResultCommand>> validators) {
    return new ValidationPipeline<>(validators);
  }

  @Bean
  ValidationPipeline<RecordPracticeAnswerCommand> recordPracticeAnswerValidationPipeline(
      final List<CommandValidator<RecordPracticeAnswerCommand>> validators) {
    return new ValidationPipeline<>(validators);
  }

  @Bean
  ValidationPipeline<UpdateVideoLearnerSettingsCommand>
      updateVideoLearnerSettingsValidationPipeline(
          final List<CommandValidator<UpdateVideoLearnerSettingsCommand>> validators) {
    return new ValidationPipeline<>(validators);
  }
}
