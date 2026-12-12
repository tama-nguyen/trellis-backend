package io.trellis.learningcontent.application.video.port;

import io.trellis.learningcontent.domain.video.model.VideoLearner;

/** Persistence port for {@link VideoLearner}. */
public interface VideoLearnerRepository {

  /** Finds the learner for {@code draft.subject()}, creating the row atomically if absent. */
  VideoLearner findOrCreate(VideoLearner draft);

  /** Updates time zone and daily limits when the stored row still holds the previous version. */
  void updateSettings(VideoLearner next);
}
