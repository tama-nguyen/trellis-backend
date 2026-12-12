package io.trellis.learningcontent.application.video.usecase.practicing;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresFeature;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.context.RequestContext;
import io.trellis.common.validation.ValidationPipeline;
import io.trellis.learningcontent.api.security.VideoFeatureFlags;
import io.trellis.learningcontent.api.security.VideoPermissions;
import io.trellis.learningcontent.application.video.port.PracticeAnswerRepository;
import io.trellis.learningcontent.application.video.support.VideoLearners;
import io.trellis.learningcontent.application.video.support.VideoTranscriptLoader;
import io.trellis.learningcontent.application.video.view.PracticeAnswerView;
import io.trellis.learningcontent.domain.video.model.PracticeAnswer;
import io.trellis.learningcontent.domain.video.model.VideoLearner;
import io.trellis.learningcontent.domain.video.value.LanguageCode;
import io.trellis.learningcontent.domain.video.value.YoutubeVideoId;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records one answered practice exercise, the raw material for the learner's progress, review and
 * lessons later. The learner is the signed-in user's {@link VideoLearner}; the study date is the
 * answer's calendar day in that learner's time zone.
 */
@Service
@RequiredArgsConstructor
public class RecordPracticeAnswerUseCase {
  private final PracticeAnswerRepository answerRepository;
  private final VideoLearners learners;
  private final VideoTranscriptLoader transcriptLoader;
  private final ValidationPipeline<RecordPracticeAnswerCommand> validationPipeline;
  private final Clock clock;

  @RequiresFeature(flag = VideoFeatureFlags.TRANSCRIPTS)
  @RequiresPermission(anyOf = VideoPermissions.STUDY)
  @Transactional
  @Observed(name = "video.practice.answer.record")
  public PracticeAnswerView execute(
      final RequestContext ctx, final RecordPracticeAnswerCommand command) {
    validationPipeline.validate(ctx, command);

    final VideoLearner learner = learners.resolve(ctx);
    final Instant now = clock.instant();
    final LocalDate studyDate = LocalDate.ofInstant(now, ZoneId.of(learner.timeZone()));
    // A transcript id must name a real transcript; listening-mode answers come without one.
    final Long transcriptId =
        command.transcriptId() == null ? null : transcriptLoader.load(command.transcriptId()).id();

    final PracticeAnswer saved =
        answerRepository.append(
            new PracticeAnswer(
                null,
                learner.id(),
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
                now,
                studyDate));
    return new PracticeAnswerView(String.valueOf(saved.id()), saved.answeredAt());
  }
}
