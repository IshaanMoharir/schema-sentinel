package com.ishaan.schemasentinel;

import java.util.List;

public class DropColumnRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.DropColumn drop) {
            return List.of(new Finding(
                    "R-DROP-COLUMN",
                    "HIGH",
                    "Dropping column '" + drop.column() + "' on '" + drop.table() + "'",
                    "ACCESS EXCLUSIVE",
                    false,
                    "Blocks all reads/writes during DDL and breaks code/queries still selecting or inserting the column",
                    "Stop reading/writing the column in application code first, then drop the column in a later migration"
            ));
        }
        return List.of();
    }
}