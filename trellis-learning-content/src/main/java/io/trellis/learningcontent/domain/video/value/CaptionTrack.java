package io.trellis.learningcontent.domain.video.value;

import io.trellis.learningcontent.api.dto.CaptionTrackKind;

/**
 * The caption track the segments came from.
 *
 * @param sourceLanguage the track's own language tag, which can be narrower than the requested one
 */
public record CaptionTrack(CaptionTrackKind kind, String sourceLanguage) {}
