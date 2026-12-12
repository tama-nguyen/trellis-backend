package io.trellis.learningcontent.web.rest.dto.identifying;

import io.trellis.learningcontent.application.video.usecase.identifying.UpdateVideoLearnerSettingsCommand;
import jakarta.validation.constraints.NotNull;

/** Body of {@code PUT /api/video-study/me/settings}; validated in full by the application layer. */
public record UpdateVideoLearnerSettingsRequest(
    @NotNull String timeZone, @NotNull Integer dailyNewLimit, @NotNull Integer dailyReviewLimit) {

  public UpdateVideoLearnerSettingsCommand toCommand() {
    return new UpdateVideoLearnerSettingsCommand(timeZone, dailyNewLimit, dailyReviewLimit);
  }
}
