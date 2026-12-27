package com.ishaan.schemasentinel.api;

import com.ishaan.schemasentinel.Service.AnalysisOrchestrationService;
import com.ishaan.schemasentinel.persistence.AnalysisRunEntity;
import jakarta.validation.Valid;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/analyses")
public class AnalysisController {

    private final AnalysisOrchestrationService orchestrationService;

    public AnalysisController(AnalysisOrchestrationService orchestrationService) {
        this.orchestrationService = orchestrationService;
    }

    public record CreateAnalysisRequest(
            UUID connectionId,
            String sqlScript,
            String sourceLabel
    ) {}

    @PostMapping
    public ResponseEntity<AnalysisRunEntity> create(@Valid @RequestBody CreateAnalysisRequest req) {
        AnalysisRunEntity saved = orchestrationService.runAnalysis(
                req.connectionId(),
                req.sqlScript(),
                req.sourceLabel()
        );
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @GetMapping("/{id}")
    public ResponseEntity<?> getById(
            @PathVariable UUID id,
            @RequestParam(defaultValue = "json") String format
    ) {
        AnalysisRunEntity run = orchestrationService.getRun(id);
        // Slice 3 hook: branch on `format` (json / markdown / html) once renderers are ready.
        return ResponseEntity.ok(run);
    }
}