package io.trellis.learningcontent.web.rest;

import io.trellis.common.aop.RateLimited;
import io.trellis.common.context.RequestContext;
import io.trellis.learningcontent.api.security.VideoRateLimitPolicies;
import io.trellis.learningcontent.application.video.usecase.practicing.RecordPracticeAnswerUseCase;
import io.trellis.learningcontent.application.video.view.PracticeAnswerView;
import io.trellis.learningcontent.web.rest.dto.practicing.RecordPracticeAnswerRequest;
import io.trellis.platform.web.security.ClientAddress;
import io.trellis.platform.web.security.PublicEndpoint;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Answers to the video practice exercises.
 *
 * <p>Temporary exception, as for {@code VideoTranscriptController}: public until the login phase of
 * TL-7, with a per-address rate limit; the browser sends a random learner key in place of the
 * account. <b>Remove {@code @PublicEndpoint} and the learner key with the login phase</b>: every
 * answer then belongs to the signed-in user.
 */
@RestController
@RequestMapping("/api/video-practice/answers")
class VideoPracticeController {
  private final RecordPracticeAnswerUseCase recordAnswer;

  VideoPracticeController(final RecordPracticeAnswerUseCase recordAnswer) {
    this.recordAnswer = recordAnswer;
  }

  @PublicEndpoint
  @PostMapping
  @ResponseStatus(HttpStatus.CREATED)
  @RateLimited(policy = VideoRateLimitPolicies.PRACTICE_ANSWER, key = "#address.value()")
  public PracticeAnswerView recordAnswer(
      final RequestContext ctx,
      final ClientAddress address,
      @Valid @RequestBody final RecordPracticeAnswerRequest request) {
    return recordAnswer.execute(ctx, request.toCommand());
  }
}
