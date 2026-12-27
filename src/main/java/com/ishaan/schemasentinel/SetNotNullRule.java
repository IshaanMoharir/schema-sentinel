package com.ishaan.schemasentinel;

import java.util.List;

public class SetNotNullRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        {
            if (op instanceof Operation.SetNotNull setNotNull) {
                String alternative = (version != null && version.atLeast(12))
                        ? "On PG 12+, add a CHECK (col IS NOT NULL) NOT VALID constraint, VALIDATE CONSTRAINT in a separate transaction, then SET NOT NULL"
                        : "Backfill/verify non-null rows and schedule SET NOT NULL during a low-traffic window";

                return List.of(new Finding(
                        "R-SET-NOT-NULL",
                        "HIGH",
                        "Setting NOT NULL on '" + setNotNull.table() + "." + setNotNull.column() + "'",
                        "ACCESS EXCLUSIVE",
                        false,
                        "Acquires ACCESS EXCLUSIVE and scans the table to verify no NULL values exist",
                        alternative
                ));
            }
            return List.of();
        }
    }
}