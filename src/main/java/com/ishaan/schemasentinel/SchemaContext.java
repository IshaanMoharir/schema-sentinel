package com.ishaan.schemasentinel;

import java.util.Optional;

public record SchemaContext(
        SchemaSnapshot snapshot,
        DependencyGraph graph,
        long mediumTableRowsThreshold,
        long largeTableRowsThreshold
) {
    public static final long DEFAULT_MEDIUM_ROWS = 100_000L;
    public static final long DEFAULT_LARGE_ROWS = 10_000_000L;

    public static SchemaContext empty() {
        return new SchemaContext(null, new DependencyGraph(), DEFAULT_MEDIUM_ROWS, DEFAULT_LARGE_ROWS);
    }

    public Optional<Table> findTable(String tableName) {
        if (snapshot == null || snapshot.tables() == null || tableName == null) {
            return Optional.empty();
        }
        return snapshot.tables().stream()
                .filter(t -> t.name().equalsIgnoreCase(tableName))
                .findFirst();
    }
}