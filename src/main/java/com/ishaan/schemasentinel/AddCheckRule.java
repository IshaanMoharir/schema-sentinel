package com.ishaan.schemasentinel;

import java.util.List;

public class AddCheckRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.AddCheck check && !check.notValid()) {
            return List.of(new Finding(
                    "R-ADD-CHECK-NOT-VALID",
                    "MEDIUM",
                    "Adding CHECK constraint '" + check.constraintName() + "' on '" + check.table() + "' without NOT VALID",
                    "SHARE ROW EXCLUSIVE",
                    false,
                    "Scans existing table rows to validate the constraint while blocking writes/DDL conflicts",
                    "Add the constraint with NOT VALID first, then validate it in a separate step via VALIDATE CONSTRAINT"
            ));
        }
        return List.of();
    }
}