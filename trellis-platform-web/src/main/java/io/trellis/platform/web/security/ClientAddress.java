package io.trellis.platform.web.security;

/**
 * Canonical address of the HTTP client, resolved with the deployment's trusted-proxy list. A
 * controller declares it as a parameter to key a rate limit per client ({@code key =
 * "#address.value()"}), because the raw TCP peer would be the proxy behind a load balancer.
 */
public record ClientAddress(String value) {}
