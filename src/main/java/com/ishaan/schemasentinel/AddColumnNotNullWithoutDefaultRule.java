package com.ishaan.schemasentinel;

import java.util.List;

public class AddColumnNotNullWithoutDefaultRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.AddColumn add
                && !add.nullable()
                && (add.defaultExpr() == null || add.defaultExpr().isBlank())) {
            String severity = ctx != null
                    ? ctx.findTable(add.table())
                    .filter(t -> t.estimatedRows() > 0)
                    .map(t -> "HIGH")
                    .orElse("MEDIUM")
                    : "HIGH";

            return List.of(new Finding(
                    "R-ADD-COL-NOT-NULL-NO-DEFAULT",
                    severity,
                    "Adding NOT NULL column '" + add.column() + "' without DEFAULT on '" + add.table() + "'",
                    "ACCESS EXCLUSIVE",
                    false,
                    "Fails immediately on tables containing rows because existing rows cannot satisfy NOT NULL without a default",
                    "Add column as nullable or with a safe DEFAULT first, backfill existing rows in batches, then SET NOT NULL"
            ));
        }
        return List.of();
    }
}