package com.ishaan.schemasentinel.persistence;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.util.UUID;

@Entity
@Table(name = "analysis_findings")
public class FindingEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "analysis_run_id", nullable = false)
    @JsonIgnore
    private AnalysisRunEntity analysisRun;

    @Column(nullable = false)
    private String ruleId;

    @Column(nullable = false)
    private String severity;

    private String targetObject;

    @Column(nullable = false)
    private String lockMode;

    @Column(nullable = false)
    private boolean rewritesTable;

    @Column(nullable = false)
    private String rollbackRisk; // REVERSIBLE, REVERSIBLE_WITH_DATA_LOSS, IRREVERSIBLE

    @Column(columnDefinition = "TEXT", nullable = false)
    private String message;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String whatBreaks;

    @Column(columnDefinition = "TEXT", nullable = false)
    private String saferAlternative;

    // getters & setters
    public UUID getId() { return id; }

    @JsonIgnore
    public AnalysisRunEntity getAnalysisRun() { return analysisRun; }

    public void setAnalysisRun(AnalysisRunEntity analysisRun) { this.analysisRun = analysisRun; }
    public String getRuleId() { return ruleId; }
    public void setRuleId(String ruleId) { this.ruleId = ruleId; }
    public String getSeverity() { return severity; }
    public void setSeverity(String severity) { this.severity = severity; }
    public String getTargetObject() { return targetObject; }
    public void setTargetObject(String targetObject) { this.targetObject = targetObject; }
    public String getLockMode() { return lockMode; }
    public void setLockMode(String lockMode) { this.lockMode = lockMode; }
    public boolean isRewritesTable() { return rewritesTable; }
    public void setRewritesTable(boolean rewritesTable) { this.rewritesTable = rewritesTable; }
    public String getRollbackRisk() { return rollbackRisk; }
    public void setRollbackRisk(String rollbackRisk) { this.rollbackRisk = rollbackRisk; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public String getWhatBreaks() { return whatBreaks; }
    public void setWhatBreaks(String whatBreaks) { this.whatBreaks = whatBreaks; }
    public String getSaferAlternative() { return saferAlternative; }
    public void setSaferAlternative(String saferAlternative) { this.saferAlternative = saferAlternative; }
}