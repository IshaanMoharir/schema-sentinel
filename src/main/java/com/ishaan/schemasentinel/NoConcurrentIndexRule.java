package com.ishaan.schemasentinel;

import java.util.List;

public class NoConcurrentIndexRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.CreateIndex create && !create.concurrent()) {
            return List.of(new Finding(
                    "R-CREATE-INDEX-LOCK",
                    "HIGH",
                    "Creating index '" + create.indexName() + "' on '" + create.table() + "' without CONCURRENTLY",
                    "SHARE",
                    false,
                    "Blocks INSERT, UPDATE, and DELETE operations on the table while building the index",
                    "Use CREATE INDEX CONCURRENTLY (outside a transaction block) on active tables"
            ));
        }
        return List.of();
    }
}