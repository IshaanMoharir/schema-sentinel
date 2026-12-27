package com.ishaan.schemasentinel;

public record DdlOperation(
        String rawSql,
        String statementType,
        String targetObject,
        boolean concurrent,
        String riskLevel,
        String riskNote
) {}