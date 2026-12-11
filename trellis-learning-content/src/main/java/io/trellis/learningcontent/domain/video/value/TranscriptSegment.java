package io.trellis.learningcontent.domain.video.value;

/** One caption line with its position on the video timeline. */
public record TranscriptSegment(long startMs, long endMs, String text) {}
