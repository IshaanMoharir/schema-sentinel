package com.ishaan.schemasentinel;

import java.util.List;

public record ScriptAnalysisResult(
        int totalStatements,
        int highRiskCount,
        int mediumRiskCount,
        int lowRiskCount,
        double highRiskPercentage,
        double analysisTimeMs,
        List<DdlOperation> operations
) {}