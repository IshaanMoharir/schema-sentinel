package com.ishaan.schemasentinel;

import java.util.List;

public record ForeignKey(
        String name,
        String sourceTable,
        List<String> sourceColumns,
        String targetTable,
        List<String> targetColumns,
        boolean validated
) {}