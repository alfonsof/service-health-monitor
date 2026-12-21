package io.github.alfonsof.healthmonitor.service;

import io.github.alfonsof.healthmonitor.model.CheckRequest;
import io.github.alfonsof.healthmonitor.model.ProbeResponse;
import io.github.alfonsof.healthmonitor.model.SslCheckResult;
import io.github.alfonsof.healthmonitor.model.UrlCheckResult;
import org.springframework.stereotype.Service;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;

@Service
public class ProbeOrchestratorService {

    private final UrlProbeService urlProbeService;
    private final SslInspectionService sslInspectionService;

    public ProbeOrchestratorService(UrlProbeService urlProbeService, SslInspectionService sslInspectionService) {
        this.urlProbeService = urlProbeService;
        this.sslInspectionService = sslInspectionService;
    }

    public ProbeResponse probe(CheckRequest request) {
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            CompletableFuture<UrlCheckResult> urlFuture =
                    CompletableFuture.supplyAsync(() -> urlProbeService.check(request), executor);
            CompletableFuture<SslCheckResult> sslFuture =
                    CompletableFuture.supplyAsync(() -> sslInspectionService.inspect(request), executor);

            return new ProbeResponse(urlFuture.join(), sslFuture.join());
        }
    }
}
