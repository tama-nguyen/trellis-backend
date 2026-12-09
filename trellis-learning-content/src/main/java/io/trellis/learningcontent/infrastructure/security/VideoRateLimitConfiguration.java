package io.trellis.learningcontent.infrastructure.security;

import io.trellis.learningcontent.api.security.VideoRateLimitPolicies;
import io.trellis.platform.aspect.ratelimit.RateLimitPolicies;
import io.trellis.platform.aspect.ratelimit.RateLimitPolicy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
public class VideoRateLimitConfiguration {
  private static final String SUBJECT_IP = "ip";

  @Value("${trellis.rate-limit.policies.video-transcript-request:10/PT1M}")
  private String request;

  @Bean
  RateLimitPolicy videoTranscriptRequestPolicy() {
    return RateLimitPolicies.parse(
        VideoRateLimitPolicies.REQUEST, SUBJECT_IP, value -> value, request);
  }
}
