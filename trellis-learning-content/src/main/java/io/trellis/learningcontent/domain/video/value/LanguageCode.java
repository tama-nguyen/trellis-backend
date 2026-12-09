package io.trellis.learningcontent.domain.video.value;

import java.util.Objects;
import java.util.Set;

/**
 * A BCP-47 language tag from a closed list. Requests are keyed by the exact tag, so accepting
 * arbitrary case or spelling would let one video fan out into many transcript rows (and many
 * upstream fetches) for the same language.
 */
public record LanguageCode(String value) {
  private static final Set<String> SUPPORTED =
      Set.of(
          "ar", "bn", "cs", "de", "el", "en", "en-GB", "en-US", "es", "es-419", "es-ES", "fa", "fi",
          "fr", "he", "hi", "hu", "id", "it", "ja", "ko", "ms", "nl", "pl", "pt", "pt-BR", "pt-PT",
          "ro", "ru", "sv", "th", "tr", "uk", "vi", "zh", "zh-CN", "zh-Hans", "zh-Hant", "zh-TW");

  public LanguageCode {
    Objects.requireNonNull(value, "value");
    if (!isSupported(value)) {
      throw new IllegalArgumentException("Unsupported language code");
    }
  }

  public static boolean isSupported(final String candidate) {
    return candidate != null && SUPPORTED.contains(candidate);
  }
}
