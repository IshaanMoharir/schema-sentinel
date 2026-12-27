package com.ishaan.schemasentinel;

import java.util.List;

public class RenameColumnRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.RenameColumn rc) {
            return List.of(new Finding(
                    "R-RENAME-COLUMN",
                    "HIGH",
                    "Renaming column '" + rc.oldColumn() + "' to '" + rc.newColumn() + "' on '" + rc.table() + "'",
                    "ACCESS EXCLUSIVE",
                    false,
                    "Blocks concurrent reads/writes briefly and breaks SQL queries, views, and code still using '" + rc.oldColumn() + "'",
                    "Consider dual-writing / expanding before renaming, or deploy code and migration together with a clear rollback plan"
            ));
        }
        return List.of();
    }
}