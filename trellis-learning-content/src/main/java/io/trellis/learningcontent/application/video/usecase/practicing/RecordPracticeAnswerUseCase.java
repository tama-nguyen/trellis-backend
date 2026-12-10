package io.trellis.learningcontent.application.video.usecase.practicing;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresFeature;
import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.ValidationPipeline;
import io.trellis.learningcontent.api.security.VideoFeatureFlags;
import io.trellis.learningcontent.application.video.port.PracticeAnswerRepository;
import io.trellis.learningcontent.application.video.support.PracticeLearners;
import io.trellis.learningcontent.application.video.support.VideoTranscriptLoader;
import io.trellis.learningcontent.application.video.view.PracticeAnswerView;
import io.trellis.learningcontent.domain.video.model.PracticeAnswer;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.YoutubeVideoId;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records one answered practice exercise, the raw material for the learner's progress, review and
 * lessons later. The learner is the signed-in user when there is one, else the browser's learner
 * key (removed with the login phase of TL-7, when every answer has a user).
 */
@Service
@RequiredArgsConstructor
public class RecordPracticeAnswerUseCase {
  private final PracticeAnswerRepository answerRepository;
  private final PracticeLearners learners;
  private final VideoTranscriptLoader transcriptLoader;
  private final ValidationPipeline<RecordPracticeAnswerCommand> validationPipeline;
  private final Clock clock;

  @RequiresFeature(flag = VideoFeatureFlags.TRANSCRIPTS)
  @Transactional
  @Observed(name = "video.practice.answer.record")
  public PracticeAnswerView execute(
      final RequestContext ctx, final RecordPracticeAnswerCommand command) {
    validationPipeline.validate(ctx, command);

    final Long userId = learners.userIdOf(ctx, command.userId()).orElse(null);
    final UUID learnerKey =
        command.learnerKey() == null ? null : UUID.fromString(command.learnerKey());
    // A transcript id must name a real transcript; listening-mode answers come without one.
    final Long transcriptId =
        command.transcriptId() == null ? null : transcriptLoader.load(command.transcriptId()).id();

    final PracticeAnswer saved =
        answerRepository.append(
            new PracticeAnswer(
                null,
                userId,
                learnerKey,
                new YoutubeVideoId(command.videoId()),
                transcriptId,
                new LanguageCode(command.language()),
                command.kind(),
                command.segmentStartMs(),
                command.segmentEndMs(),
                command.sentence(),
                command.answers(),
                command.correctCount(),
                command.totalCount(),
                command.score(),
                clock.instant()));
    return new PracticeAnswerView(String.valueOf(saved.id()), saved.answeredAt());
  }
}
