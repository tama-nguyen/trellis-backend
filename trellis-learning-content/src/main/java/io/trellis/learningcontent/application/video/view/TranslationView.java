package io.trellis.learningcontent.application.video.view;

import io.trellis.learningcontent.api.dto.TranslationEngine;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;

/** A stored transcript translation as the REST API returns it. */
public record TranslationView(
    @NotNull String transcriptId,
    @NotNull String targetLanguage,
    @NotNull TranslationEngine engine,
    @NotNull List<TranscriptView.Segment> segments,
    @NotNull Instant createdAt) {}
