package com.ishaan.schemasentinel;

import java.util.List;

public class UnindexedForeignKeyRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.AddForeignKey fk) {
            boolean hasSupportingIndex = false;

            if (!hasSupportingIndex) {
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
        }
        return List.of();
    }
}