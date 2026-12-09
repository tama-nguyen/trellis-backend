package io.trellis.learningcontent.domain.video.value;

/** What the worker read about the video itself; either field may be unknown. */
public record VideoMetadata(String title, String channelName) {}
