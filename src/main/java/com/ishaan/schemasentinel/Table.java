package com.ishaan.schemasentinel;

import java.util.List;

public record Table(
        String schema,
        String name,
        List<Column> columns,
        double estimatedRows,
        long totalSizeBytes
) {}