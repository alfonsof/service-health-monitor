package io.github.alfonsof.healthmonitor.service;

import io.github.alfonsof.healthmonitor.model.CheckRequest;
import io.github.alfonsof.healthmonitor.model.UrlCheckResult;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.Executors;

@Service
public class UrlProbeService {

    private final int defaultTimeoutMs;

    public UrlProbeService(@Value("${monitor.default-timeout-ms:5000}") int defaultTimeoutMs) {
        this.defaultTimeoutMs = defaultTimeoutMs;
    }

    public UrlCheckResult check(CheckRequest request) {
        Instant startedAt = Instant.now();
        long startNanos = System.nanoTime();
        int timeoutMs = request.effectiveTimeoutMs(defaultTimeoutMs);
        String method = request.effectiveMethod();
        URI uri = URI.create(request.url().trim());

        HttpClient.Redirect redirectPolicy = request.effectiveFollowRedirects()
                ? HttpClient.Redirect.NORMAL
                : HttpClient.Redirect.NEVER;

        try (HttpClient client = HttpClient.newBuilder()
                .executor(Executors.newVirtualThreadPerTaskExecutor())
                .connectTimeout(Duration.ofMillis(timeoutMs))
                .followRedirects(redirectPolicy)
                .build()) {

            HttpRequest.Builder reqBuilder = HttpRequest.newBuilder(uri)
                    .timeout(Duration.ofMillis(timeoutMs))
                    .header("User-Agent", "service-health-monitor/0.1");

            if ("HEAD".equals(method)) {
                reqBuilder.method("HEAD", HttpRequest.BodyPublishers.noBody());
            } else {
                reqBuilder.GET();
            }

            HttpResponse<Void> response = client.send(reqBuilder.build(), HttpResponse.BodyHandlers.discarding());
            long latencyMs = (System.nanoTime() - startNanos) / 1_000_000;
            String contentType = response.headers().firstValue("content-type").orElse(null);

            return new UrlCheckResult(
                    uri.toString(),
                    response.uri().toString(),
                    method,
                    response.statusCode() >= 200 && response.statusCode() < 500,
                    response.statusCode(),
                    latencyMs,
                    contentType,
                    null,
                    startedAt
            );
        } catch (Exception ex) {
            long latencyMs = (System.nanoTime() - startNanos) / 1_000_000;
            return new UrlCheckResult(
                    uri.toString(),
                    null,
                    method,
                    false,
                    null,
                    latencyMs,
                    null,
                    ex.getClass().getSimpleName() + ": " + ex.getMessage(),
                    startedAt
            );
        }
    }
}
