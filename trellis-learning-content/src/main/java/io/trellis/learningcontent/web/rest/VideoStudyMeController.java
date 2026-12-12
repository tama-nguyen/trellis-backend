package io.trellis.learningcontent.web.rest;

import io.trellis.common.context.RequestContext;
import io.trellis.learningcontent.application.video.usecase.identifying.GetVideoLearnerUseCase;
import io.trellis.learningcontent.application.video.usecase.identifying.UpdateVideoLearnerSettingsUseCase;
import io.trellis.learningcontent.application.video.view.VideoLearnerView;
import io.trellis.learningcontent.web.rest.dto.identifying.UpdateVideoLearnerSettingsRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Signed-in video learner profile and study preferences. */
@RestController
@RequestMapping("/api/video-study/me")
class VideoStudyMeController {
  private final GetVideoLearnerUseCase getLearner;
  private final UpdateVideoLearnerSettingsUseCase updateSettings;

  VideoStudyMeController(
      final GetVideoLearnerUseCase getLearner,
      final UpdateVideoLearnerSettingsUseCase updateSettings) {
    this.getLearner = getLearner;
    this.updateSettings = updateSettings;
  }

  @GetMapping
  VideoLearnerView getMe(final RequestContext ctx) {
    return getLearner.execute(ctx);
  }

  @PutMapping("/settings")
  VideoLearnerView updateSettings(
      final RequestContext ctx,
      @Valid @RequestBody final UpdateVideoLearnerSettingsRequest request) {
    return updateSettings.execute(ctx, request.toCommand());
  }
}
