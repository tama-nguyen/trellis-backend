package io.trellis.learningcontent.web.rest;

import io.trellis.common.aop.RateLimited;
import io.trellis.common.context.RequestContext;
import io.trellis.learningcontent.api.dto.TranscriptStatus;
import io.trellis.learningcontent.api.security.VideoRateLimitPolicies;
import io.trellis.learningcontent.application.video.usecase.reading.GetTranscriptTranslationUseCase;
import io.trellis.learningcontent.application.video.usecase.reading.GetTranslationRequestUseCase;
import io.trellis.learningcontent.application.video.usecase.reading.GetVideoTranscriptUseCase;
import io.trellis.learningcontent.application.video.usecase.recording.RecordTranslationResultUseCase;
import io.trellis.learningcontent.application.video.usecase.recording.RecordVideoTranscriptResultUseCase;
import io.trellis.learningcontent.application.video.usecase.requesting.RequestVideoTranscriptUseCase;
import io.trellis.learningcontent.application.video.usecase.translating.RequestServerTranslationUseCase;
import io.trellis.learningcontent.application.video.usecase.translating.SaveTranscriptTranslationUseCase;
import io.trellis.learningcontent.application.video.view.TranscriptView;
import io.trellis.learningcontent.application.video.view.TranslationRequestView;
import io.trellis.learningcontent.application.video.view.TranslationView;
import io.trellis.learningcontent.web.rest.dto.recording.RecordTranscriptResultRequest;
import io.trellis.learningcontent.web.rest.dto.recording.RecordTranslationResultRequest;
import io.trellis.learningcontent.web.rest.dto.requesting.RequestTranscriptRequest;
import io.trellis.learningcontent.web.rest.dto.translating.RequestTranslationRequest;
import io.trellis.learningcontent.web.rest.dto.translating.SaveTranslationRequest;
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
 * Video transcripts: a shared cache that a worker fills asynchronously. Learner routes need a
 * signed-in user with {@code video-study:use}; the result routes need {@code
 * video-transcript:record}, held by the worker's delegated service account.
 */
@RestController
@RequestMapping(VideoTranscriptController.BASE)
class VideoTranscriptController {
  static final String BASE = "/api/video-transcripts";
  static final String BY_ID = "/{id}";
  static final String RESULT = BY_ID + "/result";
  static final String TRANSLATION = BY_ID + "/translations/{language}";
  static final String TRANSLATION_REQUESTS = BY_ID + "/translation-requests";
  static final String TRANSLATION_REQUEST = TRANSLATION_REQUESTS + "/{language}";
  static final String TRANSLATION_RESULT = TRANSLATION_REQUEST + "/result";

  private final RequestVideoTranscriptUseCase requestTranscript;
  private final GetVideoTranscriptUseCase getTranscript;
  private final RecordVideoTranscriptResultUseCase recordResult;
  private final SaveTranscriptTranslationUseCase saveTranslation;
  private final GetTranscriptTranslationUseCase getTranslation;
  private final RequestServerTranslationUseCase requestTranslation;
  private final GetTranslationRequestUseCase getTranslationRequest;
  private final RecordTranslationResultUseCase recordTranslationResult;

  VideoTranscriptController(
      final RequestVideoTranscriptUseCase requestTranscript,
      final GetVideoTranscriptUseCase getTranscript,
      final RecordVideoTranscriptResultUseCase recordResult,
      final SaveTranscriptTranslationUseCase saveTranslation,
      final GetTranscriptTranslationUseCase getTranslation,
      final RequestServerTranslationUseCase requestTranslation,
      final GetTranslationRequestUseCase getTranslationRequest,
      final RecordTranslationResultUseCase recordTranslationResult) {
    this.requestTranscript = requestTranscript;
    this.getTranscript = getTranscript;
    this.recordResult = recordResult;
    this.saveTranslation = saveTranslation;
    this.getTranslation = getTranslation;
    this.requestTranslation = requestTranslation;
    this.getTranslationRequest = getTranslationRequest;
    this.recordTranslationResult = recordTranslationResult;
  }

  /** 200 with the transcript when it is settled, 202 while the worker has not answered yet. */
  @PostMapping
  @RateLimited(policy = VideoRateLimitPolicies.REQUEST)
  public ResponseEntity<TranscriptView> requestTranscript(
      final RequestContext ctx, @Valid @RequestBody final RequestTranscriptRequest request) {
    final TranscriptView view = requestTranscript.execute(ctx, request.toCommand());
    final HttpStatus status =
        view.status() == TranscriptStatus.PENDING ? HttpStatus.ACCEPTED : HttpStatus.OK;
    return ResponseEntity.status(status).body(view);
  }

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
   * uploads.
   */
  @PutMapping(TRANSLATION)
  @RateLimited(policy = VideoRateLimitPolicies.TRANSLATE)
  public TranslationView saveTranslation(
      final RequestContext ctx,
      @PathVariable final String id,
      @PathVariable final String language,
      @Valid @RequestBody final SaveTranslationRequest request) {
    return saveTranslation.execute(ctx, id, request.toCommand(language));
  }

  @GetMapping(TRANSLATION)
  TranslationView getTranslation(
      final RequestContext ctx,
      @PathVariable final String id,
      @PathVariable final String language) {
    return getTranslation.execute(ctx, id, language);
  }

  /**
   * Asks the server to translate a ready transcript, for browsers without an on-device translator.
   * 200 when the translation is stored, 202 while the worker translates.
   */
  @PostMapping(TRANSLATION_REQUESTS)
  @RateLimited(policy = VideoRateLimitPolicies.TRANSLATION_REQUEST)
  public ResponseEntity<TranslationRequestView> requestTranslation(
      final RequestContext ctx,
      @PathVariable final String id,
      @Valid @RequestBody final RequestTranslationRequest request) {
    final TranslationRequestView view = requestTranslation.execute(ctx, id, request.toCommand());
    final HttpStatus status =
        view.status() == TranscriptStatus.PENDING ? HttpStatus.ACCEPTED : HttpStatus.OK;
    return ResponseEntity.status(status).body(view);
  }

  @GetMapping(TRANSLATION_REQUEST)
  TranslationRequestView getTranslationRequest(
      final RequestContext ctx,
      @PathVariable final String id,
      @PathVariable final String language) {
    return getTranslationRequest.execute(ctx, id, language);
  }

  /** The worker's answer; needs {@code video-transcript:record}, never public. */
  @PutMapping(TRANSLATION_RESULT)
  TranslationRequestView recordTranslationResult(
      final RequestContext ctx,
      @PathVariable final String id,
      @PathVariable final String language,
      @Valid @RequestBody final RecordTranslationResultRequest request) {
    return recordTranslationResult.execute(ctx, id, language, request.toCommand());
  }
}
