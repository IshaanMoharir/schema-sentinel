package com.ishaan.schemasentinel.persistence;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Table(name = "analysis_runs")
public class AnalysisRunEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private UUID connectionId;

    @Column(nullable = false)
    private String migrationName;

    @Column(nullable = false, length = 64)
    private String sqlSha256;

    @Column(nullable = false)
    private int riskScore;

    @Column(nullable = false)
    private String maxSeverity;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String markdownReport;

    @Column(nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @OneToMany(mappedBy = "analysisRun", cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    private List<FindingEntity> findings = new ArrayList<>();

    public void addFinding(FindingEntity finding) {
        findings.add(finding);
        finding.setAnalysisRun(this);
    }

    // getters & setters
    public UUID getId() { return id; }
    public UUID getConnectionId() { return connectionId; }
    public void setConnectionId(UUID connectionId) { this.connectionId = connectionId; }
    public String getMigrationName() { return migrationName; }
    public void setMigrationName(String migrationName) { this.migrationName = migrationName; }
    public String getSqlSha256() { return sqlSha256; }
    public void setSqlSha256(String sqlSha256) { this.sqlSha256 = sqlSha256; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }
    public String getMaxSeverity() { return maxSeverity; }
    public void setMaxSeverity(String maxSeverity) { this.maxSeverity = maxSeverity; }
    public String getMarkdownReport() { return markdownReport; }
    public void setMarkdownReport(String markdownReport) { this.markdownReport = markdownReport; }
    public Instant getCreatedAt() { return createdAt; }
    public List<FindingEntity> getFindings() { return findings; }
}