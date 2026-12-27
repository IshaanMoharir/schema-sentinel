package com.ishaan.schemasentinel;

import java.time.Instant;
import java.util.List;

public record SchemaSnapshot(
        String databaseName,
        String pgVersion,
        Instant capturedAt,
        List<Table> tables
) {}