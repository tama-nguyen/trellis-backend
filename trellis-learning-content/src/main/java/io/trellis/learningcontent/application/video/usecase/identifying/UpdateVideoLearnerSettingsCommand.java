package io.trellis.learningcontent.application.video.usecase.identifying;

/** New study time zone and daily spaced-repetition limits for the signed-in video learner. */
public record UpdateVideoLearnerSettingsCommand(
    String timeZone, Integer dailyNewLimit, Integer dailyReviewLimit) {}
