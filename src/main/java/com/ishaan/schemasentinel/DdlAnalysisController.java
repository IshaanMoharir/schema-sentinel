package com.ishaan.schemasentinel;
import java.util.List;
import net.sf.jsqlparser.JSQLParserException;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/ddl")
public class DdlAnalysisController {

    private final DdlAnalyzerService analyzerService;

    public DdlAnalysisController(DdlAnalyzerService analyzerService) {
        this.analyzerService = analyzerService;
    }

    public record AnalyzeRequest(String sql) {}

    @PostMapping("/analyze")
    public ResponseEntity<?> analyze(@RequestBody AnalyzeRequest request) {
        if (request == null || request.sql() == null || request.sql().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "sql must not be blank"));
        }

        try {
            DdlOperation operation = analyzerService.analyze(request.sql());
            return ResponseEntity.ok(operation);
        } catch (JSQLParserException ex) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Failed to parse SQL",
                    "details", ex.getMessage()
            ));
        }
    }
    @PostMapping("/analyze-script")
    public ResponseEntity<?> analyzeScript(@RequestBody AnalyzeRequest request) {
        if (request == null || request.sql() == null || request.sql().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "sql must not be blank"));
        }

        try {
            ScriptAnalysisResult result = analyzerService.analyzeScript(request.sql());
            return ResponseEntity.ok(result);
        } catch (JSQLParserException ex) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Failed to parse SQL script",
                    "details", ex.getMessage()
            ));
        }
    }
    public record BenchmarkRequest(Integer statements) {}

    @PostMapping("/benchmark")
    public ResponseEntity<?> benchmark(@RequestBody(required = false) BenchmarkRequest request) {
        int count = (request != null && request.statements() != null && request.statements() > 0)
                ? request.statements()
                : 100;

        try {
            BenchmarkResult result = analyzerService.runBenchmark(count);
            return ResponseEntity.ok(result);
        } catch (JSQLParserException ex) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Benchmark failed during SQL parsing",
                    "details", ex.getMessage()
            ));
        }
    }
    @PostMapping("/analyze-rules")
    public ResponseEntity<?> analyzeRules(@RequestBody AnalyzeRequest request) {
        if (request == null || request.sql() == null || request.sql().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "sql must not be blank"));
        }

        try {
            List<Finding> findings = analyzerService.analyzeWithRules(request.sql());
            return ResponseEntity.ok(findings);
        } catch (JSQLParserException ex) {
            return ResponseEntity.badRequest().body(Map.of(
                    "error", "Failed to parse SQL",
                    "details", ex.getMessage()
            ));
        }
    }
}