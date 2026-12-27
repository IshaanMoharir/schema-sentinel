package com.ishaan.schemasentinel;

import java.util.List;

public class TruncateRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        {
            if (op instanceof Operation.Truncate trunc) {
                return List.of(new Finding(
                        "R-TRUNCATE-TABLE",
                        "CRITICAL",
                        "Truncating table '" + trunc.table() + "'",
                        "ACCESS EXCLUSIVE",
                        false,
                        "Wipes all rows in the table and acquires ACCESS EXCLUSIVE blocking all concurrent traffic",
                        "Confirm intentional data wipe and archive/back up rows if needed before truncating"
                ));
            }
            return List.of();
        }
    }
}