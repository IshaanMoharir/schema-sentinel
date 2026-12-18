package com.ishaan.schemasentinel;

import java.util.List;
import java.util.Locale;

public class AlterColumnTypeRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.AlterColumnType alter) {
            String target = alter.newType() == null ? "" : alter.newType().trim().toLowerCase(Locale.ROOT);
            boolean likelyNoRewrite = target.equals("text") || target.startsWith("varchar") || target.startsWith("character varying");

            return List.of(new Finding(
                    "R-ALTER-COLUMN-TYPE",
                    likelyNoRewrite ? "MEDIUM" : "HIGH",
                    "Altering column '" + alter.table() + "." + alter.column() + "' type to '" + alter.newType() + "'",
                    "ACCESS EXCLUSIVE",
                    !likelyNoRewrite,
                    likelyNoRewrite
                            ? "Holds ACCESS EXCLUSIVE briefly; widening varchar/text avoids full rewrite when compatible, but narrowing or type shifts can still fail or rewrite"
                            : "Holds ACCESS EXCLUSIVE and typically rewrites the entire table and indexes",
                    "Test type compatibility on a copy, avoid narrowing without data checks, and schedule heavy rewrites carefully"
            ));
        }
        return List.of();
    }
}