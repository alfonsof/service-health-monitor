package io.github.alfonsof.healthmonitor.model;

public record ProbeResponse(
        UrlCheckResult urlCheck,
        SslCheckResult sslCheck
) {}
