package io.github.alfonsof.healthmonitor.service;

import io.github.alfonsof.healthmonitor.model.CertificateInfo;
import io.github.alfonsof.healthmonitor.model.CheckRequest;
import io.github.alfonsof.healthmonitor.model.SslCheckResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.net.ssl.SNIHostName;
import javax.net.ssl.SSLContext;
import javax.net.ssl.SSLParameters;
import javax.net.ssl.SSLPeerUnverifiedException;
import javax.net.ssl.SSLSocket;
import javax.net.ssl.SSLSocketFactory;
import javax.net.ssl.X509TrustManager;
import java.net.InetSocketAddress;
import java.net.URI;
import java.security.MessageDigest;
import java.security.cert.Certificate;
import java.security.cert.CertificateParsingException;
import java.security.cert.X509Certificate;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HexFormat;
import java.util.List;

@Service
public class SslInspectionService {

    private final int defaultTimeoutMs;
    private final int defaultWarningDays;

    public SslInspectionService(
            @Value("${monitor.default-timeout-ms:5000}") int defaultTimeoutMs,
            @Value("${monitor.ssl-warning-days:30}") int defaultWarningDays
    ) {
        this.defaultTimeoutMs = defaultTimeoutMs;
        this.defaultWarningDays = defaultWarningDays;
    }

    public SslCheckResult inspect(CheckRequest request) {
        Instant now = Instant.now();
        URI uri = URI.create(request.url().trim());
        String host = uri.getHost();
        int port = uri.getPort() > 0 ? uri.getPort() : ("http".equalsIgnoreCase(uri.getScheme()) ? 80 : 443);
        int timeoutMs = request.effectiveTimeoutMs(defaultTimeoutMs);
        int warningDays = request.effectiveSslWarningDays(defaultWarningDays);

        if (host == null || host.isBlank()) {
            return new SslCheckResult(null, port, null, null, null,
                    false, false, false, false, "Host invalido en la URL", List.of(), now);
        }

        List<CertificateInfo> certs = List.of();
        String protocol = null;
        String cipherSuite = null;
        boolean handshakeOk = false;
        boolean chainTrusted = false;
        boolean hostnameMatches = false;
        String validationError = null;

        try {
            SSLContext defaultContext = SSLContext.getDefault();
            SSLSocketFactory factory = defaultContext.getSocketFactory();

            try (SSLSocket socket = (SSLSocket) factory.createSocket()) {
                socket.connect(new InetSocketAddress(host, port), timeoutMs);
                socket.setSoTimeout(timeoutMs);

                SSLParameters params = socket.getSSLParameters();
                params.setEndpointIdentificationAlgorithm("HTTPS");
                params.setServerNames(List.of(new SNIHostName(host)));
                socket.setSSLParameters(params);

                socket.startHandshake();
                handshakeOk = true;
                chainTrusted = true;
                hostnameMatches = true;
                protocol = socket.getSession().getProtocol();
                cipherSuite = socket.getSession().getCipherSuite();

                certs = mapCertificates(socket.getSession().getPeerCertificates(), now, warningDays);
            }
        } catch (SSLPeerUnverifiedException ex) {
            validationError = "Certificado no verificado o no coincide con el hostname: " + ex.getMessage();
        } catch (Exception ex) {
            validationError = ex.getClass().getSimpleName() + ": " + ex.getMessage();
            certs = tryReadChainWithoutStrictTrust(host, port, timeoutMs, now, warningDays);
            if (!certs.isEmpty()) {
                hostnameMatches = matchesHost(certs.getFirst(), host);
            }
        }

        boolean anyExpiringSoon = certs.stream().anyMatch(CertificateInfo::expiringSoon);

        return new SslCheckResult(
                host,
                port,
                host,
                protocol,
                cipherSuite,
                handshakeOk,
                chainTrusted,
                hostnameMatches,
                anyExpiringSoon,
                validationError,
                certs,
                now
        );
    }

    private List<CertificateInfo> tryReadChainWithoutStrictTrust(
            String host, int port, int timeoutMs, Instant now, int warningDays
    ) {
        try {
            final Certificate[][] holder = new Certificate[1][];
            X509TrustManager captureManager = new X509TrustManager() {
                @Override
                public void checkClientTrusted(X509Certificate[] chain, String authType) {}

                @Override
                public void checkServerTrusted(X509Certificate[] chain, String authType) {
                    holder[0] = chain;
                }

                @Override
                public X509Certificate[] getAcceptedIssuers() {
                    return new X509Certificate[0];
                }
            };

            SSLContext ctx = SSLContext.getInstance("TLS");
            ctx.init(null, new X509TrustManager[]{captureManager}, null);

            try (SSLSocket socket = (SSLSocket) ctx.getSocketFactory().createSocket()) {
                socket.connect(new InetSocketAddress(host, port), timeoutMs);
                socket.setSoTimeout(timeoutMs);

                SSLParameters params = socket.getSSLParameters();
                params.setServerNames(List.of(new SNIHostName(host)));
                socket.setSSLParameters(params);

                socket.startHandshake();
                Certificate[] chain = holder[0] != null ? holder[0] : socket.getSession().getPeerCertificates();
                return mapCertificates(chain, now, warningDays);
            }
        } catch (Exception ignored) {
            return List.of();
        }
    }

    private List<CertificateInfo> mapCertificates(Certificate[] chain, Instant now, int warningDays) {
        if (chain == null || chain.length == 0) {
            return List.of();
        }
        List<CertificateInfo> result = new ArrayList<>();
        for (Certificate cert : chain) {
            if (cert instanceof X509Certificate x509) {
                Instant from = x509.getNotBefore().toInstant();
                Instant to = x509.getNotAfter().toInstant();
                long daysRemaining = ChronoUnit.DAYS.between(now, to);
                boolean expiringSoon = daysRemaining <= warningDays;
                result.add(new CertificateInfo(
                        x509.getSubjectX500Principal().getName(),
                        x509.getIssuerX500Principal().getName(),
                        x509.getSerialNumber().toString(16),
                        sha256Fingerprint(x509),
                        from,
                        to,
                        daysRemaining,
                        expiringSoon,
                        extractSans(x509)
                ));
            }
        }
        return result;
    }

    private String sha256Fingerprint(X509Certificate cert) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(cert.getEncoded());
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            return null;
        }
    }

    private List<String> extractSans(X509Certificate cert) {
        try {
            Collection<List<?>> altNames = cert.getSubjectAlternativeNames();
            if (altNames == null) {
                return List.of();
            }
            List<String> sans = new ArrayList<>();
            for (List<?> entry : altNames) {
                if (entry.size() >= 2 && entry.get(1) != null) {
                    sans.add(entry.get(1).toString());
                }
            }
            return sans;
        } catch (CertificateParsingException e) {
            return List.of();
        }
    }

    private boolean matchesHost(CertificateInfo leaf, String host) {
        String lowerHost = host.toLowerCase();
        for (String san : leaf.sans()) {
            String lowerSan = san.toLowerCase();
            if (lowerSan.equals(lowerHost)) {
                return true;
            }
            if (lowerSan.startsWith("*.")) {
                String domain = lowerSan.substring(2);
                if (lowerHost.endsWith("." + domain)) {
                    return true;
                }
            }
        }
        return false;
    }
}
