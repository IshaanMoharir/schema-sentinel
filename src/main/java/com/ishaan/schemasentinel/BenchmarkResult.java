package com.ishaan.schemasentinel;

public record BenchmarkResult(
        int totalStatements,
        int highRiskCount,
        int mediumRiskCount,
        int lowRiskCount,
        double totalTimeMs,
        double avgTimePerStatementMs,
        double statementsPerSecond
) {}