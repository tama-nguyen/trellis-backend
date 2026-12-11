package io.trellis.learningcontent.api.event;

import java.time.Instant;

/**
 * Payload of {@code video.transcript.translation.requested} v1. Must match {@code
 * contracts/events/video.transcript.translation.requested/v1.schema.json} field for field; change
 * the schema first, and make a breaking change a new version. The worker reads the segments through
 * {@code GET /api/video-transcripts/{transcriptId}} and answers through {@code PUT
 * /api/video-transcripts/{transcriptId}/translation-requests/{targetLanguage}/result}.
 *
 * @param transcriptId decimal Long id of the ready transcript to translate
 */
public record VideoTranscriptTranslationRequestedV1(
    String transcriptId, String sourceLanguage, String targetLanguage, Instant requestedAt) {
  public static final String EVENT_TYPE = "video.transcript.translation.requested";
  public static final int EVENT_VERSION = 1;
}
