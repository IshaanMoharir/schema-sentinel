package com.ishaan.schemasentinel;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class AlterColumnTypeRule implements Rule {

    private static final Pattern VARCHAR_LEN =
            Pattern.compile("(?:varchar|character varying)\\s*\\(\\s*(\\d+)\\s*\\)");

    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (!(op instanceof Operation.AlterColumnType alter)) {
            return List.of();
        }

        String target = normalizeType(alter.newType());
        String currentType = findCurrentColumnType(ctx, alter.table(), alter.column())
                .map(AlterColumnTypeRule::normalizeType)
                .orElse(null);

        boolean likelyNoRewrite = isSafeWiden(currentType, target);
        String severity = likelyNoRewrite ? "MEDIUM" : "HIGH";
        boolean rewritesTable = !likelyNoRewrite;

        String detail = likelyNoRewrite
                ? "Holds ACCESS EXCLUSIVE briefly; widening varchar/text avoids full rewrite when compatible, but narrowing or type shifts can still fail or rewrite"
                : "Holds ACCESS EXCLUSIVE and typically rewrites the entire table and indexes";

        return List.of(new Finding(
                "R-ALTER-COLUMN-TYPE",
                severity,
                "Altering column '" + alter.table() + "." + alter.column() + "' type to '" + alter.newType() + "'",
                "ACCESS EXCLUSIVE",
                rewritesTable,
                detail,
                "Test type compatibility on a copy, avoid narrowing without data checks, and schedule heavy rewrites carefully"
        ));
    }

    private static Optional<String> findCurrentColumnType(SchemaContext ctx, String tableName, String columnName) {
        if (ctx == null || ctx.snapshot() == null || tableName == null || columnName == null) {
            return Optional.empty();
        }
        return ctx.snapshot().tables().stream()
                .filter(t -> t.name().equalsIgnoreCase(tableName))
                .findFirst()
                .flatMap(t -> t.columns().stream()
                        .filter(c -> c.name().equalsIgnoreCase(columnName))
                        .map(Column::dataType)
                        .findFirst());
    }

    private static boolean isSafeWiden(String currentType, String targetType) {
        if (currentType == null || targetType.isBlank()) {
            return false;
        }
        if (targetType.equals("text") && (currentType.equals("text") || isVarchar(currentType))) {
            return true;
        }
        if (isVarchar(currentType) && isVarchar(targetType)) {
            Integer fromLen = extractLength(currentType);
            Integer toLen = extractLength(targetType);
            if (fromLen == null) {
                return toLen == null;
            }
            return toLen == null || toLen >= fromLen;
        }
        return false;
    }

    private static boolean isVarchar(String t) {
        return t.startsWith("varchar") || t.startsWith("character varying");
    }

    private static Integer extractLength(String t) {
        Matcher m = VARCHAR_LEN.matcher(t);
        return m.find() ? Integer.parseInt(m.group(1)) : null;
    }

    private static String normalizeType(String raw) {
        if (raw == null) {
            return "";
        }
        return raw.trim().toLowerCase(Locale.ROOT).replaceAll("\\s+", " ");
    }
}