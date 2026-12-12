package io.trellis.learningcontent.infrastructure.security;

import io.trellis.learningcontent.api.security.VideoRateLimitPolicies;
import io.trellis.platform.aspect.ratelimit.RateLimitPolicies;
import io.trellis.platform.aspect.ratelimit.RateLimitPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class VideoRateLimitConfiguration {
  private static final String SUBJECT_ACTOR = "actor";

  @Value("${trellis.rate-limit.policies.video-transcript-request:10/PT1M}")
  private String request;

  @Value("${trellis.rate-limit.policies.video-transcript-translation:20/PT1M}")
  private String translate;

  @Value("${trellis.rate-limit.policies.video-transcript-translation-request:10/PT1M}")
  private String translationRequest;

  @Value("${trellis.rate-limit.policies.video-practice-answer:60/PT1M}")
  private String practiceAnswer;

  @Bean
  RateLimitPolicy videoTranscriptRequestPolicy() {
    return RateLimitPolicies.parse(
        VideoRateLimitPolicies.REQUEST, SUBJECT_ACTOR, value -> value, request);
  }

  @Bean
  RateLimitPolicy videoTranscriptTranslationPolicy() {
    return RateLimitPolicies.parse(
        VideoRateLimitPolicies.TRANSLATE, SUBJECT_ACTOR, value -> value, translate);
  }

  @Bean
  RateLimitPolicy videoTranscriptTranslationRequestPolicy() {
    return RateLimitPolicies.parse(
        VideoRateLimitPolicies.TRANSLATION_REQUEST,
        SUBJECT_ACTOR,
        value -> value,
        translationRequest);
  }

  @Bean
  RateLimitPolicy videoPracticeAnswerPolicy() {
    return RateLimitPolicies.parse(
        VideoRateLimitPolicies.PRACTICE_ANSWER, SUBJECT_ACTOR, value -> value, practiceAnswer);
  }
}
