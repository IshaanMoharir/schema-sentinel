package com.ishaan.schemasentinel;

import java.util.List;

public class AddForeignKeyRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.AddForeignKey fk && !fk.notValid()) {
            return List.of(new Finding(
                    "R-ADD-FK-NOT-VALID",
                    "HIGH",
                    "Adding foreign key on '" + fk.table() + "." + fk.column() + "' referencing '" + fk.targetTable() + "." + fk.targetColumn() + "' without NOT VALID",
                    "SHARE ROW EXCLUSIVE / ACCESS EXCLUSIVE",
                    false,
                    "Locks both child and parent tables and scans existing rows to validate all foreign keys immediately",
                    "Add the constraint with NOT VALID first, then run ALTER TABLE ... VALIDATE CONSTRAINT in a separate step"
            ));
        }
        return List.of();
    }
}