package io.github.alfonsof.healthmonitor.model;

import java.time.Instant;
import java.util.List;

public record CertificateInfo(
        String subject,
        String issuer,
        String serialNumber,
        String fingerprintSha256,
        Instant validFrom,
        Instant validTo,
        long daysRemaining,
        boolean expiringSoon,
        List<String> sans
) {}
