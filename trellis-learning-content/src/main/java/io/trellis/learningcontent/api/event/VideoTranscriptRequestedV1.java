package io.trellis.learningcontent.api.event;

import java.time.Instant;

/**
 * Payload of {@code video.transcript.requested} v1. Must match {@code
 * contracts/events/video.transcript.requested/v1.schema.json} field for field; change the schema
 * first, and make a breaking change a new version.
 *
 * @param transcriptId decimal Long id of the transcript the worker answers for
 * @param translateTo null when no translation is wanted; serialised as an explicit null
 * @param preferHostedCaptions the requester cannot hear the video itself (a phone or tablet), so
 *     the worker tries the hosted caption service before YouTube
 */
public record VideoTranscriptRequestedV1(
    String transcriptId,
    String videoId,
    String language,
    String translateTo,
    boolean preferHostedCaptions,
    Instant requestedAt) {
  public static final String EVENT_TYPE = "video.transcript.requested";
  public static final int EVENT_VERSION = 1;
}
