package io.github.alfonsof.healthmonitor.model;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;

public record CheckRequest(
        @NotBlank String url,
        String method,
        @Min(500) @Max(30000) Integer timeoutMs,
        Boolean followRedirects,
        @Min(1) @Max(365) Integer sslWarningDays
) {
    public String effectiveMethod() {
        return (method == null || method.isBlank()) ? "GET" : method.trim().toUpperCase();
    }

    public int effectiveTimeoutMs(int defaultTimeoutMs) {
        return timeoutMs != null ? timeoutMs : defaultTimeoutMs;
    }

    public boolean effectiveFollowRedirects() {
        return followRedirects == null || followRedirects;
    }

    public int effectiveSslWarningDays(int defaultWarningDays) {
        return sslWarningDays != null ? sslWarningDays : defaultWarningDays;
    }
}
