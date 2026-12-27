package com.ishaan.schemasentinel;

public record Finding(
        String ruleId,
        String severity,
        String message,
        String lockMode,
        boolean rewritesTable,
        String whatBreaks,
        String saferAlternative
) {}