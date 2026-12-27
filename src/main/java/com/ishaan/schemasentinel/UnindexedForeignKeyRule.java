package com.ishaan.schemasentinel;

import java.util.List;
import java.util.Locale;

public class UnindexedForeignKeyRule implements Rule {

    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        return evaluate(op, ctx, version, List.of());
    }

    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version, List<Index> indexes) {
        if (!(op instanceof Operation.AddForeignKey fk)) {
            return List.of();
        }

        if (hasLeadingIndex(indexes, fk.table(), fk.column())) {
            return List.of();
        }

        return List.of(new Finding(
                "R-UNINDEXED-FK-COLUMN",
                "MEDIUM",
                "Foreign key on '" + fk.table() + "." + fk.column() + "' may lack a supporting leading index",
                "SHARE ROW EXCLUSIVE / ACCESS EXCLUSIVE",
                false,
                "PostgreSQL does not auto-index foreign key child columns; deletes/updates on '" + fk.targetTable() + "' can scan or lock '" + fk.table() + "'",
                "Create an index (ideally CONCURRENTLY) on '" + fk.table() + "(" + fk.column() + ")'"
        ));
    }

    private static boolean hasLeadingIndex(List<Index> indexes, String tableName, String columnName) {
        if (indexes == null || indexes.isEmpty() || tableName == null || columnName == null) {
            return false;
        }
        String targetTable = normalize(tableName);
        String targetCol = normalize(columnName);

        return indexes.stream()
                .filter(Index::valid)
                .filter(idx -> normalize(idx.tableName()).equals(targetTable))
                .anyMatch(idx -> idx.columns() != null
                        && !idx.columns().isEmpty()
                        && normalize(idx.columns().get(0)).equals(targetCol));
    }

    private static String normalize(String value) {
        return value == null ? "" : value.replace("\"", "").trim().toLowerCase(Locale.ROOT);
    }
}