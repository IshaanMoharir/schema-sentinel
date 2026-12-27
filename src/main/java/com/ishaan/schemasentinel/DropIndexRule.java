package com.ishaan.schemasentinel;

import java.util.List;

public class DropIndexRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.DropIndex drop) {
            if (drop.backsConstraint()) {
                return List.of(new Finding(
                        "R-DROP-CONSTRAINT-INDEX",
                        "CRITICAL",
                        "Dropping index '" + drop.indexName() + "' which backs a constraint on '" + drop.table() + "'",
                        "ACCESS EXCLUSIVE",
                        false,
                        "Dropping an index backing a primary key or unique constraint affects constraint enforcement and dependent objects",
                        "Drop or alter the underlying constraint intentionally after verifying all dependents and application impact"
                ));
            }
            if (!drop.concurrently()) {
                return List.of(new Finding(
                        "R-DROP-INDEX-NO-CONCURRENTLY",
                        "MEDIUM",
                        "Dropping index '" + drop.indexName() + "' on '" + drop.table() + "' without CONCURRENTLY",
                        "ACCESS EXCLUSIVE",
                        false,
                        "Acquires ACCESS EXCLUSIVE on the table while dropping the index",
                        "Use DROP INDEX CONCURRENTLY (outside a transaction block) on active tables"
                ));
            }
        }
        return List.of();
    }
}