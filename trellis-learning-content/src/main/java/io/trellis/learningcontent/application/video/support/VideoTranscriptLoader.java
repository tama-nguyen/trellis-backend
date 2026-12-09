package io.trellis.learningcontent.application.video.support;

import io.trellis.common.id.EntityIds;
import io.trellis.learningcontent.api.error.VideoErrors;
import io.trellis.learningcontent.application.video.port.VideoTranscriptRepository;
import io.trellis.learningcontent.domain.video.model.VideoTranscript;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Loads a transcript by its wire id. A collaborator, not a use case: reading and recording must
 * agree that an id which is not a decimal Long is simply an unknown transcript.
 */
@Service
@RequiredArgsConstructor
public class VideoTranscriptLoader {
  private final VideoTranscriptRepository transcriptRepository;

  public VideoTranscript load(final String id) {
    final long transcriptId;
    try {
      transcriptId = EntityIds.parse(id);
    } catch (IllegalArgumentException malformed) {
      throw VideoErrors.transcriptNotFound(id);
    }
    return transcriptRepository
        .findById(transcriptId)
        .orElseThrow(() -> VideoErrors.transcriptNotFound(id));
  }
}
