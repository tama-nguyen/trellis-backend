package io.trellis.learningcontent.application.video.usecase.recording;

import io.micrometer.observation.annotation.Observed;
import io.trellis.common.aop.RequiresPermission;
import io.trellis.common.aop.SecurityAudited;
import io.trellis.common.context.RequestContext;
import io.trellis.common.security.SecurityAction;
import io.trellis.common.validation.ValidationPipeline;
import io.trellis.learningcontent.api.dto.TranscriptOutcome;
import io.trellis.learningcontent.api.security.VideoPermissions;
import io.trellis.learningcontent.application.video.port.VideoTranscriptRepository;
import io.trellis.learningcontent.application.video.support.VideoTranscriptLoader;
import io.trellis.learningcontent.application.video.view.TranscriptView;
import io.trellis.learningcontent.application.video.view.TranscriptViews;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Records the worker's answer for a pending transcript. Only the first answer counts: the worker
 * may replay a request after a crash, or two workers may answer the same one, and every later
 * answer gets the current state back without overwriting it.
 */
@Service
@RequiredArgsConstructor
public class RecordVideoTranscriptResultUseCase {
  private final VideoTranscriptLoader transcriptLoader;
  private final VideoTranscriptRepository transcriptRepository;
  private final ValidationPipeline<RecordTranscriptResultCommand> validationPipeline;
  private final Clock clock;

  @SecurityAudited(value = SecurityAction.VIDEO_TRANSCRIPT_ACCESS, recordSuccess = false)
  @RequiresPermission(anyOf = VideoPermissions.RECORD)
  @Transactional
  @Observed(name = "video.transcript.record")
  public TranscriptView execute(
      final RequestContext ctx, final String id, final RecordTranscriptResultCommand command) {
    validationPipeline.validate(ctx, command);

    final VideoTranscript current = transcriptLoader.load(id);
    if (!current.isPending()) {
      return TranscriptViews.view(current);
    }

    final VideoTranscript next =
        command.outcome() == TranscriptOutcome.READY
            ? current.complete(
                command.video(),
                command.track(),
                command.segments(),
                command.translation(),
                clock.instant())
            : current.fail(command.failureCode(), command.video(), clock.instant());

    if (transcriptRepository.updateIfVersionMatches(next)) {
      return TranscriptViews.view(next);
    }
    // Lost the race to another answer: report whatever won.
    return TranscriptViews.view(transcriptLoader.load(id));
  }
}
