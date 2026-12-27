package com.ishaan.schemasentinel.api;

import com.ishaan.schemasentinel.persistence.ConnectionProfileEntity.CredentialMode;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

public final class ApiDtos {

    private ApiDtos() {}

    public record CreateConnectionRequest(
            @NotBlank String name,
            @NotBlank String jdbcUrl,
            @NotBlank String username,
            @NotNull CredentialMode credentialMode,
            @NotBlank String secretRef,
            String pgVersionHint
    ) {}

    public record ConnectionResponse(
            UUID id,
            String name,
            String jdbcUrl,
            String username,
            CredentialMode credentialMode,
            String pgVersionHint,
            Instant createdAt
    ) {}

    public record CreateAnalysisRequest(
            @NotNull UUID connectionId,
            String migrationName,
            @NotBlank String migrationSql,
            String pgVersionOverride,
            Boolean hasLockTimeout,
            Boolean hasStatementTimeout
    ) {}

    public record FindingDto(
            String ruleId,
            String severity,
            String targetObject,
            String lockMode,
            boolean rewritesTable,
            String rollbackRisk,
            String message,
            String whatBreaks,
            String saferAlternative
    ) {}

    public record AnalysisResponse(
            UUID id,
            UUID connectionId,
            String migrationName,
            String sqlSha256,
            int riskScore,
            String maxSeverity,
            Instant createdAt,
            List<FindingDto> findings
    ) {}
}