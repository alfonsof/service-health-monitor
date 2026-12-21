package io.github.alfonsof.healthmonitor.model;

import java.time.Instant;
import java.util.List;

public record SslCheckResult(
        String host,
        int port,
        String sniServerName,
        String protocol,
        String cipherSuite,
        boolean tlsHandshakeOk,
        boolean chainTrusted,
        boolean hostnameMatches,
        boolean anyCertificateExpiringSoon,
        String validationError,
        List<CertificateInfo> certificates,
        Instant checkedAt
) {}
