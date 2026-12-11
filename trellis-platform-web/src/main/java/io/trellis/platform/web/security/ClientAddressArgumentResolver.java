package io.trellis.platform.web.security;

import io.trellis.common.error.ValidationException;
import io.trellis.common.validation.Violation;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import org.springframework.core.MethodParameter;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** Lets a controller declare {@code ClientAddress address}; see {@link ClientAddress}. */
final class ClientAddressArgumentResolver implements HandlerMethodArgumentResolver {
  private static final String FIELD = "remoteAddress";
  private static final String INVALID = "INVALID_CLIENT_ADDRESS";

  private final ClientAddressResolver addresses;

  ClientAddressArgumentResolver(final ClientAddressResolver addresses) {
    this.addresses = addresses;
  }

  @Override
  public boolean supportsParameter(final MethodParameter parameter) {
    return ClientAddress.class.equals(parameter.getParameterType());
  }

  @Override
  public Object resolveArgument(
      final MethodParameter parameter,
      final ModelAndViewContainer mavContainer,
      final NativeWebRequest webRequest,
      final WebDataBinderFactory binderFactory) {
    try {
      return new ClientAddress(
          addresses.resolve(webRequest.getNativeRequest(HttpServletRequest.class)));
    } catch (IllegalArgumentException error) {
      throw new ValidationException(
          List.of(new Violation(FIELD, INVALID, "The client address could not be determined")));
    }
  }
}
