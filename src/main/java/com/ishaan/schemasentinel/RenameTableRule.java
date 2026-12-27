package com.ishaan.schemasentinel;

import java.util.List;

public class RenameTableRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.RenameTable rt) {
            return List.of(new Finding(
                    "R-RENAME-TABLE",
                    "HIGH",
                    "Renaming table '" + rt.oldTable() + "' to '" + rt.newTable() + "'",
                    "ACCESS EXCLUSIVE",
                    false,
                    "Blocks all queries on the table briefly and breaks application queries, foreign keys, or views referencing '" + rt.oldTable() + "'",
                    "Update application queries/references and verify dependent objects before renaming, or use a view/transition step if needed"
            ));
        }
        return List.of();
    }
}