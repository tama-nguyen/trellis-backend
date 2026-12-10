package io.trellis.learningcontent.web.rest;

import io.trellis.common.aop.RateLimited;
import io.trellis.common.context.RequestContext;
import io.trellis.learningcontent.api.dto.TranscriptStatus;
import io.trellis.learningcontent.api.security.VideoRateLimitPolicies;
import io.trellis.learningcontent.application.video.usecase.reading.GetTranscriptTranslationUseCase;
import io.trellis.learningcontent.application.video.usecase.reading.GetVideoTranscriptUseCase;
import io.trellis.learningcontent.application.video.usecase.recording.RecordVideoTranscriptResultUseCase;
import io.trellis.learningcontent.application.video.usecase.requesting.RequestVideoTranscriptUseCase;
import io.trellis.learningcontent.application.video.usecase.translating.SaveTranscriptTranslationUseCase;
import io.trellis.learningcontent.application.video.view.TranscriptView;
import io.trellis.learningcontent.application.video.view.TranslationView;
import io.trellis.learningcontent.web.rest.dto.recording.RecordTranscriptResultRequest;
import io.trellis.learningcontent.web.rest.dto.requesting.RequestTranscriptRequest;
import io.trellis.learningcontent.web.rest.dto.translating.SaveTranslationRequest;
import io.trellis.platform.web.security.ClientAddress;
import io.trellis.platform.web.security.PublicEndpoint;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Video transcripts: a shared cache that a worker fills asynchronously.
 *
 * <p>Temporary exception (docs/tasks/TL-7/plan-youtube-transcript-shadowing.md, B4): the request
 * and read endpoints are {@link PublicEndpoint}s because the learner has no account in this phase.
 * They are guarded by the {@code videoTranscripts} feature flag (off by default), a per-address
 * rate limit and strict validation. <b>Remove {@code @PublicEndpoint}, the rate limit's address
 * keying and the flag when the login phase lands</b>: the endpoints must then require a signed-in
 * learner like every other learner route. The result endpoint is never public: it needs {@code
 * video-transcript:record}, held by the worker's delegated service account.
 */
@RestController
@RequestMapping(VideoTranscriptController.BASE)
class VideoTranscriptController {
  static final String BASE = "/api/video-transcripts";
  static final String BY_ID = "/{id}";
  static final String RESULT = BY_ID + "/result";
  static final String TRANSLATION = BY_ID + "/translations/{language}";

  private final RequestVideoTranscriptUseCase requestTranscript;
  private final GetVideoTranscriptUseCase getTranscript;
  private final RecordVideoTranscriptResultUseCase recordResult;
  private final SaveTranscriptTranslationUseCase saveTranslation;
  private final GetTranscriptTranslationUseCase getTranslation;

  VideoTranscriptController(
      final RequestVideoTranscriptUseCase requestTranscript,
      final GetVideoTranscriptUseCase getTranscript,
      final RecordVideoTranscriptResultUseCase recordResult,
      final SaveTranscriptTranslationUseCase saveTranslation,
      final GetTranscriptTranslationUseCase getTranslation) {
    this.requestTranscript = requestTranscript;
    this.getTranscript = getTranscript;
    this.recordResult = recordResult;
    this.saveTranslation = saveTranslation;
    this.getTranslation = getTranslation;
  }

  /** 200 with the transcript when it is settled, 202 while the worker has not answered yet. */
  @PublicEndpoint
  @PostMapping
  @RateLimited(policy = VideoRateLimitPolicies.REQUEST, key = "#address.value()")
  public ResponseEntity<TranscriptView> requestTranscript(
      final RequestContext ctx,
      final ClientAddress address,
      @Valid @RequestBody final RequestTranscriptRequest request) {
    final TranscriptView view = requestTranscript.execute(ctx, request.toCommand());
    final HttpStatus status =
        view.status() == TranscriptStatus.PENDING ? HttpStatus.ACCEPTED : HttpStatus.OK;
    return ResponseEntity.status(status).body(view);
  }

  @PublicEndpoint
  @GetMapping(BY_ID)
  TranscriptView getTranscript(final RequestContext ctx, @PathVariable final String id) {
    return getTranscript.execute(ctx, id);
  }

  @PutMapping(RESULT)
  TranscriptView recordResult(
      final RequestContext ctx,
      @PathVariable final String id,
      @Valid @RequestBody final RecordTranscriptResultRequest request) {
    return recordResult.execute(ctx, id, request.toCommand());
  }

  /**
   * Stores a browser's translation; the first one for a language is kept and returned to later
   * uploads. Public for the same reason, and with the same removal condition, as the request.
   */
  @PublicEndpoint
  @PutMapping(TRANSLATION)
  @RateLimited(policy = VideoRateLimitPolicies.TRANSLATE, key = "#address.value()")
  public TranslationView saveTranslation(
      final RequestContext ctx,
      final ClientAddress address,
      @PathVariable final String id,
      @PathVariable final String language,
      @Valid @RequestBody final SaveTranslationRequest request) {
    return saveTranslation.execute(ctx, id, request.toCommand(language));
  }

  @PublicEndpoint
  @GetMapping(TRANSLATION)
  TranslationView getTranslation(
      final RequestContext ctx,
      @PathVariable final String id,
      @PathVariable final String language) {
    return getTranslation.execute(ctx, id, language);
  }
}
