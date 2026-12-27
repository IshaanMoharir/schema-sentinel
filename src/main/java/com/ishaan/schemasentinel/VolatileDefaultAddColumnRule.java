package com.ishaan.schemasentinel;

import java.util.List;

public class VolatileDefaultAddColumnRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        {
            if (op instanceof Operation.AddColumn col && col.defaultVolatile()) {
                return List.of(new Finding(
                        "R-ADD-COLUMN-VOLATILE-DEFAULT",
                        "HIGH",
                        "Adding column '" + col.column() + "' on '" + col.table() + "' with a volatile default",
                        "ACCESS EXCLUSIVE",
                        true,
                        "Forces a full-table rewrite and holds ACCESS EXCLUSIVE blocking reads and writes for the duration",
                        "Add the column nullable first, backfill in batches, set default/NOT NULL separately"
                ));
            }
            return List.of();
        }
    }
}