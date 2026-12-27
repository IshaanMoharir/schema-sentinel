package com.ishaan.schemasentinel;

import java.util.List;

public class AddUniqueRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.AddUnique unique) {
            return List.of(new Finding(
                    "R-ADD-UNIQUE-LOCK",
                    "HIGH",
                    "Adding UNIQUE constraint '" + unique.constraintName() + "' on '" + unique.table() + "'",
                    "ACCESS EXCLUSIVE",
                    false,
                    "Builds a backing index and holds ACCESS EXCLUSIVE while creating the constraint on the table",
                    "Create a unique index concurrently first, then attach it with ADD CONSTRAINT ... USING INDEX"
            ));
        }
        return List.of();
    }
}