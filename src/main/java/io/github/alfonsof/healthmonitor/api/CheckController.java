package io.github.alfonsof.healthmonitor.api;

import io.github.alfonsof.healthmonitor.model.CheckRequest;
import io.github.alfonsof.healthmonitor.model.ProbeResponse;
import io.github.alfonsof.healthmonitor.model.SslCheckResult;
import io.github.alfonsof.healthmonitor.model.UrlCheckResult;
import io.github.alfonsof.healthmonitor.service.ProbeOrchestratorService;
import io.github.alfonsof.healthmonitor.service.SslInspectionService;
import io.github.alfonsof.healthmonitor.service.UrlProbeService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/checks")
public class CheckController {

    private final ProbeOrchestratorService orchestratorService;
    private final UrlProbeService urlProbeService;
    private final SslInspectionService sslInspectionService;

    public CheckController(
            ProbeOrchestratorService orchestratorService,
            UrlProbeService urlProbeService,
            SslInspectionService sslInspectionService
    ) {
        this.orchestratorService = orchestratorService;
        this.urlProbeService = urlProbeService;
        this.sslInspectionService = sslInspectionService;
    }

    @PostMapping("/probe")
    public ProbeResponse probe(@Valid @RequestBody CheckRequest request) {
        return orchestratorService.probe(request);
    }

    @PostMapping("/http")
    public UrlCheckResult checkHttp(@Valid @RequestBody CheckRequest request) {
        return urlProbeService.check(request);
    }

    @PostMapping("/tls")
    public SslCheckResult checkTls(@Valid @RequestBody CheckRequest request) {
        return sslInspectionService.inspect(request);
    }
}

