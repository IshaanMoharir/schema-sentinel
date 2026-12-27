package com.ishaan.schemasentinel.Service;

import com.ishaan.schemasentinel.DdlAnalyzerService;
import com.ishaan.schemasentinel.Finding;
import com.ishaan.schemasentinel.persistence.AnalysisRunEntity;
import com.ishaan.schemasentinel.persistence.AnalysisRunRepository;
import com.ishaan.schemasentinel.persistence.ConnectionProfileRepository;
import com.ishaan.schemasentinel.persistence.FindingEntity;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;
import net.sf.jsqlparser.JSQLParserException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AnalysisOrchestrationService {

    private final ConnectionProfileRepository connectionProfiles;
    private final AnalysisRunRepository analysisRuns;
    private final DdlAnalyzerService ddlAnalyzerService;

    public AnalysisOrchestrationService(
            ConnectionProfileRepository connectionProfiles,
            AnalysisRunRepository analysisRuns,
            DdlAnalyzerService ddlAnalyzerService
    ) {
        this.connectionProfiles = connectionProfiles;
        this.analysisRuns = analysisRuns;
        this.ddlAnalyzerService = ddlAnalyzerService;
    }

    @Transactional
    public AnalysisRunEntity runAnalysis(UUID connectionId, String sqlScript, String migrationName) {
        if (sqlScript == null || sqlScript.isBlank()) {
            throw new IllegalArgumentException("SQL migration script must not be blank");
        }

        if (!connectionProfiles.existsById(connectionId)) {
            throw new NoSuchElementException("Connection profile not found: " + connectionId);
        }

        List<Finding> findings;
        try {
            findings = ddlAnalyzerService.analyzeWithRules(sqlScript);
        } catch (JSQLParserException e) {
            throw new IllegalArgumentException("Failed to parse DDL migration script: " + e.getMessage(), e);
        }

        AnalysisRunEntity run = new AnalysisRunEntity();
        run.setConnectionId(connectionId);
        run.setMigrationName(
                (migrationName == null || migrationName.isBlank()) ? "unnamed-migration.sql" : migrationName
        );
        run.setSqlSha256(sha256(sqlScript));

        int riskScore = computeRiskScore(findings);
        run.setRiskScore(riskScore);
        run.setMaxSeverity(computeMaxSeverity(findings));
        run.setMarkdownReport(buildMarkdownReport(run.getMigrationName(), riskScore, findings));

        for (Finding finding : findings) {
            run.addFinding(toFindingEntity(finding));
        }

        return analysisRuns.save(run);
    }

    @Transactional(readOnly = true)
    public AnalysisRunEntity getRun(UUID runId) {
        return analysisRuns.findById(runId)
                .orElseThrow(() -> new NoSuchElementException("Analysis run not found: " + runId));
    }

    private FindingEntity toFindingEntity(Finding finding) {
        FindingEntity entity = new FindingEntity();
        entity.setRuleId(finding.ruleId());
        entity.setSeverity(finding.severity());
        entity.setTargetObject(null);
        entity.setLockMode(finding.lockMode());
        entity.setRewritesTable(finding.rewritesTable());
        entity.setRollbackRisk("UNKNOWN");
        entity.setMessage(finding.message());
        entity.setWhatBreaks(finding.whatBreaks());
        entity.setSaferAlternative(finding.saferAlternative());
        return entity;
    }

    private int computeRiskScore(List<Finding> findings) {
        int score = 0;
        for (Finding f : findings) {
            score += switch (f.severity().toUpperCase()) {
                case "CRITICAL", "HIGH" -> 25;
                case "MEDIUM", "WARN", "WARNING" -> 10;
                default -> 5;
            };
        }
        return Math.min(100, score);
    }

    private String computeMaxSeverity(List<Finding> findings) {
        int bestRank = 0;
        String best = "NONE";
        for (Finding f : findings) {
            String sev = f.severity().toUpperCase();
            int rank = switch (sev) {
                case "CRITICAL" -> 4;
                case "HIGH" -> 3;
                case "MEDIUM", "WARN", "WARNING" -> 2;
                case "LOW", "INFO" -> 1;
                default -> 0;
            };
            if (rank > bestRank) {
                bestRank = rank;
                best = sev;
            }
        }
        return best;
    }

    private String buildMarkdownReport(String migrationName, int riskScore, List<Finding> findings) {
        StringBuilder sb = new StringBuilder();
        sb.append("# Schema Sentinel Report: ").append(migrationName).append("\n\n");
        sb.append("- Risk score: ").append(riskScore).append("/100\n");
        sb.append("- Findings: ").append(findings.size()).append("\n");
        return sb.toString();
    }

    public static String sha256(String input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}