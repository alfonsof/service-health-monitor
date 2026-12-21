package io.github.alfonsof.healthmonitor.model;

import java.time.Instant;

public record UrlCheckResult(
        String url,
        String finalUrl,
        String method,
        boolean reachable,
        Integer statusCode,
        long latencyMs,
        String contentType,
        String error,
        Instant checkedAt
) {}
