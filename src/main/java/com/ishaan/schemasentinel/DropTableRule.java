package com.ishaan.schemasentinel;

import java.util.List;

public class DropTableRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.DropTable drop) {
            return List.of(new Finding(
                    "R-DROP-TABLE",
                    "CRITICAL",
                    "Dropping table '" + drop.table() + "'",
                    "ACCESS EXCLUSIVE",
                    false,
                    "Permanently deletes table data and breaks dependent views, foreign keys, and queries",
                    "Verify zero active consumers/dependents and take a backup or snapshot before dropping"
            ));
        }
        return List.of();
    }
}