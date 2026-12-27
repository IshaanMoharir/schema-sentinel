package com.ishaan.schemasentinel;

import net.sf.jsqlparser.JSQLParserException;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.Statements;
import net.sf.jsqlparser.statement.alter.Alter;
import net.sf.jsqlparser.statement.create.index.CreateIndex;
import net.sf.jsqlparser.statement.drop.Drop;
import net.sf.jsqlparser.statement.truncate.Truncate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class DdlAnalyzerService {

    private static final Pattern ALTER_TYPE_COLUMN = Pattern.compile(
            "(?is)\\bALTER\\s+TABLE\\s+\\S+\\s+ALTER\\s+(?:COLUMN\\s+)?[\"`]?([a-zA-Z0-9_]+)[\"`]?\\s+(?:SET\\s+DATA\\s+)?TYPE\\b"
    );
    private static final Pattern VOLATILE_DEFAULT_EXPR = Pattern.compile(
            "(?i)\\bDEFAULT\\s+(?:RANDOM\\(\\)|GEN_RANDOM_UUID\\(\\)|CLOCK_TIMESTAMP\\(\\)|TIMEOFDAY\\(\\)|TXID_CURRENT\\(\\)|PG_CURRENT_XACT_ID\\(\\))\\b"
    );
    private static final Pattern TX_START = Pattern.compile(
            "(?i)^\\s*(?:BEGIN(?:\\s+(?:WORK|TRANSACTION))?|START\\s+TRANSACTION)\\b"
    );
    private static final Pattern TX_END = Pattern.compile(
            "(?i)^\\s*(?:COMMIT|END|ROLLBACK|ABORT)(?:\\s+(?:WORK|TRANSACTION))?\\b"
    );

    private final SchemaIntrospector schemaIntrospector;
    private final SchemaSimulator schemaSimulator = new SchemaSimulator();

    public DdlAnalyzerService(SchemaIntrospector schemaIntrospector) {
        this.schemaIntrospector = schemaIntrospector;
    }

    private SchemaContext loadSchemaContext(String targetSchema) {
        if (schemaIntrospector == null) {
            return SchemaContext.empty();
        }
        try {
            SchemaSnapshot snapshot = schemaIntrospector.introspect(targetSchema);
            List<ForeignKey> foreignKeys = schemaIntrospector.introspectForeignKeys(targetSchema);

            DependencyGraph graph = new DependencyGraph();
            for (ForeignKey fk : foreignKeys) {
                graph.addEdge(fk.sourceTable(), fk.targetTable(), "FOREIGN_KEY");
            }

            long tableRows = snapshot.tables().stream()
                    .mapToLong(t -> (long) Math.max(0, t.estimatedRows()))
                    .sum();
            long tableBytes = snapshot.tables().stream()
                    .mapToLong(t -> Math.max(0L, t.totalSizeBytes()))
                    .sum();

            return new SchemaContext(snapshot, graph, tableRows, tableBytes);
        } catch (Exception ex) {
            return SchemaContext.empty();
        }
    }

    private List<Index> loadIndexesSafe(String targetSchema) {
        if (schemaIntrospector == null) {
            return List.of();
        }
        try {
            return schemaIntrospector.introspectIndexes(targetSchema);
        } catch (Exception ex) {
            return List.of();
        }
    }

    private SchemaContext buildContextFromSnapshot(SchemaSnapshot baseSnapshot, DependencyGraph graph) {
        if (baseSnapshot == null) {
            return loadSchemaContext("public");
        }
        DependencyGraph effectiveGraph = graph != null ? graph : new DependencyGraph();
        long tableRows = baseSnapshot.tables().stream()
                .mapToLong(t -> (long) Math.max(0, t.estimatedRows()))
                .sum();
        long tableBytes = baseSnapshot.tables().stream()
                .mapToLong(t -> Math.max(0L, t.totalSizeBytes()))
                .sum();
        return new SchemaContext(baseSnapshot, effectiveGraph, tableRows, tableBytes);
    }

    public DdlOperation analyze(String sql) throws JSQLParserException {
        Statement stmt = CCJSqlParserUtil.parse(sql);
        return analyzeStatement(sql, stmt);
    }

    public ScriptAnalysisResult analyzeScript(String sql) throws JSQLParserException {
        long startNs = System.nanoTime();

        Statements statements = CCJSqlParserUtil.parseStatements(sql);
        List<DdlOperation> operations = new ArrayList<>();

        int high = 0;
        int medium = 0;
        int low = 0;

        for (Statement statement : statements.getStatements()) {
            DdlOperation op = analyzeStatement(statement.toString(), statement);
            operations.add(op);

            switch (op.riskLevel()) {
                case "HIGH" -> high++;
                case "LOW" -> low++;
                default -> medium++;
            }
        }

        int total = operations.size();
        double highPct = total == 0 ? 0.0 : (high * 100.0) / total;
        double elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0;

        return new ScriptAnalysisResult(
                total,
                high,
                medium,
                low,
                Math.round(highPct * 100.0) / 100.0,
                Math.round(elapsedMs * 1000.0) / 1000.0,
                operations
        );
    }

    public Operation toOperation(Statement stmt, String rawSql) {
        String normalized = rawSql == null ? "" : rawSql.toUpperCase(Locale.ROOT);

        if (stmt instanceof CreateIndex createIndex) {
            String table = createIndex.getTable() != null ? createIndex.getTable().getName() : "unknown";
            String indexName = createIndex.getIndex() != null ? createIndex.getIndex().getName() : "unknown";
            String indexType = createIndex.getIndex() != null && createIndex.getIndex().getType() != null
                    ? createIndex.getIndex().getType().toUpperCase(Locale.ROOT)
                    : "";
            boolean unique = indexType.contains("UNIQUE") || normalized.contains("CREATE UNIQUE INDEX");
            boolean concurrent = normalized.matches("(?s).*\\bCREATE\\s+(UNIQUE\\s+)?INDEX\\s+CONCURRENTLY\\b.*");
            return new Operation.CreateIndex(table, indexName, concurrent, unique);
        }

        if (stmt instanceof Drop drop) {
            String name = drop.getName() != null ? drop.getName().getName() : "unknown";
            String type = drop.getType() != null ? drop.getType().toUpperCase(Locale.ROOT) : "";

            if ("TABLE".equals(type) || normalized.matches("(?s).*\\bDROP\\s+TABLE\\b.*")) {
                return new Operation.DropTable(name);
            }
            if ("INDEX".equals(type) || normalized.matches("(?s).*\\bDROP\\s+INDEX\\b.*")) {
                boolean concurrently = normalized.matches("(?s).*\\bDROP\\s+INDEX\\s+CONCURRENTLY\\b.*");
                return new Operation.DropIndex(name, "unknown", concurrently, false);
            }
            return new Operation.UnknownOperation(rawSql, "Unsupported DROP target: " + type);
        }

        if (stmt instanceof Truncate truncate) {
            String table = truncate.getTable() != null ? truncate.getTable().getName() : "unknown";
            return new Operation.Truncate(table);
        }

        if (stmt instanceof Alter alter) {
            String table = alter.getTable() != null ? alter.getTable().getName() : "unknown";
            List<Operation> ops = new ArrayList<>();

            // Table rename: ALTER TABLE foo RENAME TO bar
            if (normalized.matches("(?s).*\\bRENAME\\s+TO\\b.*")) {
                String newTable = extractAfterKeyword(rawSql, "RENAME TO");
                if (!newTable.isBlank()) {
                    return new Operation.RenameTable(table, newTable);
                }
            }

            if (alter.getAlterExpressions() != null) {
                for (var expr : alter.getAlterExpressions()) {
                    String exprSql = expr.toString().toUpperCase(Locale.ROOT);
                    String opName = expr.getOperation() != null ? expr.getOperation().name().toUpperCase(Locale.ROOT) : "";
                    boolean notValid = exprSql.contains("NOT VALID");

                    // 1. Constraint additions
                    if (exprSql.contains("ADD CONSTRAINT") || exprSql.contains("FOREIGN KEY")
                            || exprSql.contains("CHECK") || exprSql.contains("UNIQUE")) {
                        String constraintName = extractConstraintName(expr.toString());

                        if (exprSql.contains("FOREIGN KEY")) {
                            String col = extractFirstParenToken(expr.toString(), "FOREIGN KEY");
                            String targetTable = extractReferencesTable(expr.toString());
                            String targetCol = extractReferencesColumn(expr.toString());
                            ops.add(new Operation.AddForeignKey(table, col, targetTable, targetCol, notValid));
                            continue;
                        }
                        if (exprSql.contains("CHECK")) {
                            ops.add(new Operation.AddCheck(table, constraintName, notValid));
                            continue;
                        }
                        if (exprSql.contains("UNIQUE")) {
                            ops.add(new Operation.AddUnique(table, constraintName));
                            continue;
                        }
                    }

                    // 2. Constraint drops (not a column drop)
                    if (exprSql.contains("DROP CONSTRAINT") || opName.contains("CONSTRAINT")) {
                        ops.add(new Operation.UnknownOperation(expr.toString(), "DROP CONSTRAINT not yet mapped"));
                        continue;
                    }

                    // 3. Column renames
                    if (exprSql.contains("RENAME COLUMN") || opName.contains("RENAME")) {
                        String oldCol = expr.getColumnName() != null ? expr.getColumnName() : "unknown";
                        String newCol = extractAfterKeyword(expr.toString(), "TO");
                        ops.add(new Operation.RenameColumn(table, oldCol, newCol.isBlank() ? "unknown" : newCol));
                        continue;
                    }

                    // 4. SET NOT NULL
                    if (exprSql.contains("SET NOT NULL")) {
                        String col = expr.getColumnName() != null ? expr.getColumnName() : "unknown";
                        ops.add(new Operation.SetNotNull(table, col));
                        continue;
                    }

                    // 5. ALTER COLUMN ... TYPE
                    if (exprSql.contains(" TYPE ") || opName.contains("MODIFY") || opName.contains("ALTER")) {
                        String col = resolveAlterColumnName(expr.getColumnName(), rawSql, expr.toString());
                        String newType = extractAfterKeyword(expr.toString(), "TYPE");
                        ops.add(new Operation.AlterColumnType(table, col, newType.isBlank() ? "UNKNOWN" : newType));
                        continue;
                    }

                    // 6. DROP COLUMN
                    if (opName.contains("DROP")) {
                        String col = (expr.getColumnName() != null && !expr.getColumnName().isBlank())
                                ? expr.getColumnName()
                                : (expr.getColDataTypeList() != null && !expr.getColDataTypeList().isEmpty()
                                ? expr.getColDataTypeList().get(0).getColumnName()
                                : "unknown");
                        ops.add(new Operation.DropColumn(table, col));
                        continue;
                    }

                    // 7. ADD COLUMN
                    if (opName.contains("ADD")) {
                        String col = (expr.getColDataTypeList() != null && !expr.getColDataTypeList().isEmpty())
                                ? expr.getColDataTypeList().get(0).getColumnName()
                                : (expr.getColumnName() != null ? expr.getColumnName() : "unknown");
                        String colType = (expr.getColDataTypeList() != null && !expr.getColDataTypeList().isEmpty()
                                && expr.getColDataTypeList().get(0).getColDataType() != null)
                                ? expr.getColDataTypeList().get(0).getColDataType().getDataType()
                                : "UNKNOWN";
                        boolean nullable = !exprSql.contains("NOT NULL");
                        String defaultExpr = exprSql.contains("DEFAULT") ? "PRESENT" : null;
                        boolean defaultVolatile = VOLATILE_DEFAULT_EXPR.matcher(expr.toString()).find()
                                || VOLATILE_DEFAULT_EXPR.matcher(rawSql == null ? "" : rawSql).find();
                        ops.add(new Operation.AddColumn(table, col, colType, nullable, defaultExpr, defaultVolatile));
                    }
                }
            }

            if (ops.isEmpty()) {
                return new Operation.UnknownOperation(rawSql, "Unhandled ALTER expression");
            }
            if (ops.size() == 1) {
                return ops.get(0);
            }
            int heavyCount = (int) ops.stream()
                    .filter(op -> op instanceof Operation.DropTable
                            || op instanceof Operation.Truncate
                            || op instanceof Operation.DropColumn
                            || op instanceof Operation.AlterColumnType)
                    .count();
            return new Operation.MigrationBatch(heavyCount, false, false);
        }

        return new Operation.UnknownOperation(rawSql, "Unsupported statement type: " + stmt.getClass().getSimpleName());
    }

    private String resolveAlterColumnName(String astColumnName, String rawSql, String exprSql) {
        if (astColumnName != null && !astColumnName.isBlank() && !"unknown".equalsIgnoreCase(astColumnName)) {
            return stripQuotes(astColumnName);
        }
        Matcher rawMatcher = ALTER_TYPE_COLUMN.matcher(rawSql == null ? "" : rawSql);
        if (rawMatcher.find()) {
            return stripQuotes(rawMatcher.group(1));
        }
        Matcher exprMatcher = Pattern.compile("(?i)\\bALTER\\s+(?:COLUMN\\s+)?[\"`]?([a-zA-Z0-9_]+)[\"`]?\\b")
                .matcher(exprSql == null ? "" : exprSql);
        if (exprMatcher.find()) {
            return stripQuotes(exprMatcher.group(1));
        }
        return "unknown";
    }

    private String extractConstraintName(String exprSql) {
        Matcher m = Pattern.compile("(?i)\\bCONSTRAINT\\s+([\"`]?[a-zA-Z0-9_]+[\"`]?)").matcher(exprSql);
        return m.find() ? stripQuotes(m.group(1)) : "unnamed_constraint";
    }

    private String extractFirstParenToken(String exprSql, String afterKeyword) {
        Matcher m = Pattern.compile("(?i)\\b" + afterKeyword + "\\s*\\(([^)]+)\\)").matcher(exprSql);
        return m.find() ? stripQuotes(m.group(1).split(",")[0].trim()) : "unknown";
    }

    private String extractReferencesTable(String exprSql) {
        Matcher m = Pattern.compile("(?i)\\bREFERENCES\\s+([\"`]?[a-zA-Z0-9_.]+[\"`]?)").matcher(exprSql);
        return m.find() ? stripQuotes(m.group(1)) : "unknown";
    }

    private String extractReferencesColumn(String exprSql) {
        Matcher m = Pattern.compile("(?i)\\bREFERENCES\\s+[^\\s(]+\\s*\\(([^)]+)\\)").matcher(exprSql);
        return m.find() ? stripQuotes(m.group(1).split(",")[0].trim()) : "unknown";
    }

    private String extractAfterKeyword(String sql, String keyword) {
        Matcher m = Pattern.compile("(?i)\\b" + keyword + "\\s+([\"`]?[a-zA-Z0-9_().]+[\"`]?)").matcher(sql);
        return m.find() ? stripQuotes(m.group(1)) : "";
    }

    private String stripQuotes(String s) {
        return s == null ? "" : s.replace("\"", "").replace("`", "").trim();
    }

    private DdlOperation analyzeStatement(String sql, Statement stmt) {
        if (stmt instanceof Alter alter) {
            String table = alter.getTable() != null ? alter.getTable().getName() : "unknown";
            String upperSql = sql.toUpperCase();
            String riskLevel;
            String riskNote;

            if (upperSql.contains("DROP COLUMN") || upperSql.contains("DROP TABLE")) {
                riskLevel = "HIGH";
                riskNote = "Destructive change: dropping columns or tables can cause permanent data loss and break queries";
            } else if (upperSql.contains(" TYPE ") || upperSql.contains("ALTER COLUMN")) {
                riskLevel = "HIGH";
                riskNote = "Column type or alter operation: verify table lock duration and potential full-table rewrite";
            } else if (upperSql.contains("ADD COLUMN")) {
                riskLevel = "MEDIUM";
                riskNote = "Adding a column: check default values, NOT NULL constraints, and backward compatibility with running app code";
            } else {
                riskLevel = "MEDIUM";
                riskNote = "Check lock acquisition and column rewrite/type-change impact";
            }

            return new DdlOperation(
                    sql,
                    "ALTER_TABLE",
                    table,
                    false,
                    riskLevel,
                    riskNote
            );
        }

        if (stmt instanceof CreateIndex createIndex) {
            String table = createIndex.getTable() != null ? createIndex.getTable().getName() : "unknown";
            boolean concurrent = sql.toUpperCase().contains(" CONCURRENTLY ");
            String riskLevel = concurrent ? "LOW" : "HIGH";
            String riskNote = concurrent
                    ? "Non-blocking index build (CONCURRENTLY); monitor table bloat/long transactions"
                    : "Missing CONCURRENTLY; may block writes on the target table";

            return new DdlOperation(
                    sql,
                    "CREATE_INDEX",
                    table,
                    concurrent,
                    riskLevel,
                    riskNote
            );
        }

        if (stmt instanceof Truncate truncate) {
            String table = truncate.getTable() != null ? truncate.getTable().getName() : "unknown";
            return new DdlOperation(
                    sql,
                    "TRUNCATE_TABLE",
                    table,
                    false,
                    "HIGH",
                    "Truncating a table deletes all rows quickly and acquires an ACCESS EXCLUSIVE lock"
            );
        }

        if (stmt instanceof Drop drop) {
            String objectName = drop.getName() != null ? drop.getName().getName() : "unknown";
            String upperSql = sql.toUpperCase();
            String statementType = upperSql.contains("DROP TABLE") ? "DROP_TABLE" : "DROP_OBJECT";

            return new DdlOperation(
                    sql,
                    statementType,
                    objectName,
                    false,
                    "HIGH",
                    "Dropping database objects permanently removes them and can break dependent views, foreign keys, or queries"
            );
        }

        return new DdlOperation(
                sql,
                stmt.getClass().getSimpleName(),
                "unknown",
                false,
                "MEDIUM",
                "Unsupported or unreviewed DDL statement type"
        );
    }

    public BenchmarkResult runBenchmark(int statementCount) throws JSQLParserException {
        int count = Math.max(1, statementCount);
        StringBuilder script = new StringBuilder();

        for (int i = 0; i < count; i++) {
            switch (i % 4) {
                case 0 -> script.append("CREATE INDEX CONCURRENTLY idx_orders_c").append(i).append(" ON orders (user_id); ");
                case 1 -> script.append("ALTER TABLE orders ADD COLUMN col_").append(i).append(" TEXT; ");
                case 2 -> script.append("ALTER TABLE orders DROP COLUMN old_col_").append(i).append("; ");
                default -> script.append("CREATE INDEX idx_orders_u").append(i).append(" ON orders (created_at); ");
            }
        }

        long startNs = System.nanoTime();
        ScriptAnalysisResult analysis = analyzeScript(script.toString());
        double elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0;

        double avgMs = elapsedMs / count;
        double throughput = elapsedMs > 0 ? (count * 1000.0) / elapsedMs : 0.0;

        return new BenchmarkResult(
                analysis.totalStatements(),
                analysis.highRiskCount(),
                analysis.mediumRiskCount(),
                analysis.lowRiskCount(),
                Math.round(elapsedMs * 1000.0) / 1000.0,
                Math.round(avgMs * 10000.0) / 10000.0,
                Math.round(throughput * 100.0) / 100.0
        );
    }

    private final List<Rule> rules = List.of(
            new RenameColumnRule(),
            new NoConcurrentIndexRule(),
            new SetNotNullRule(),
            new DropColumnRule(),
            new AddColumnNotNullWithoutDefaultRule(),
            new AddForeignKeyRule(),
            new VolatileDefaultAddColumnRule(),
            new RenameTableRule(),
            new DropTableRule(),
            new AddUniqueRule(),
            new TruncateRule(),
            new UnindexedForeignKeyRule(),
            new AlterColumnTypeRule(),
            new AddCheckRule(),
            new DropIndexRule(),
            new MissingTimeoutsAndHeavyBatchRule()
    );

    public List<Finding> analyzeWithRules(String sql) throws JSQLParserException {
        if (sql == null || sql.isBlank()) {
            return List.of();
        }

        SchemaContext context = loadSchemaContext("public");
        List<Index> indexes = loadIndexesSafe("public");
        List<String> rawStatements = splitStatementsForTxGuard(sql);
        Statements statements = CCJSqlParserUtil.parseStatements(sql);
        List<Finding> findings = new ArrayList<>();
        int txDepth = 0;

        List<Statement> parsed = statements.getStatements();
        for (int i = 0; i < parsed.size(); i++) {
            Statement stmt = parsed.get(i);
            String stmtSql = i < rawStatements.size() ? rawStatements.get(i) : stmt.toString();

            if (TX_START.matcher(stmtSql).find()) {
                txDepth++;
                continue;
            }
            if (TX_END.matcher(stmtSql).find()) {
                txDepth = Math.max(0, txDepth - 1);
                continue;
            }

            Operation op = toOperation(stmt, stmtSql);
            if (txDepth > 0 && isConcurrentIndexOp(op)) {
                findings.add(new Finding(
                        "R-CONCURRENT-IN-TX",
                        "HIGH",
                        "Concurrent index operation inside an explicit transaction block",
                        "ERROR / TRANSACTION ABORT",
                        false,
                        "PostgreSQL rejects CREATE/DROP INDEX CONCURRENTLY inside BEGIN...COMMIT blocks",
                        "Execute CONCURRENTLY index DDL outside explicit transaction blocks"
                ));
            }

            for (Rule rule : rules) {
                if (rule instanceof UnindexedForeignKeyRule fkRule) {
                    findings.addAll(fkRule.evaluate(op, context, PgVersion.ofMajor(16), indexes));
                } else {
                    findings.addAll(rule.evaluate(op, context, PgVersion.ofMajor(16)));
                }
            }
        }
        return findings;
    }

    private boolean isConcurrentIndexOp(Operation op) {
        return (op instanceof Operation.CreateIndex ci && ci.concurrent())
                || (op instanceof Operation.DropIndex di && di.concurrently());
    }

    private List<String> splitStatementsForTxGuard(String sql) {
        List<String> parts = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inSingleQuote = false;
        boolean inDoubleQuote = false;

        for (int i = 0; i < sql.length(); i++) {
            char c = sql.charAt(i);
            if (c == '\'' && !inDoubleQuote) {
                inSingleQuote = !inSingleQuote;
            } else if (c == '"' && !inSingleQuote) {
                inDoubleQuote = !inDoubleQuote;
            }
            if (c == ';' && !inSingleQuote && !inDoubleQuote) {
                String trimmed = current.toString().trim();
                if (!trimmed.isEmpty()) {
                    parts.add(trimmed);
                }
                current.setLength(0);
            } else {
                current.append(c);
            }
        }
        String tail = current.toString().trim();
        if (!tail.isEmpty()) {
            parts.add(tail);
        }
        return parts;
    }

    public record MigrationCheckResult(
            Operation operation,
            List<Finding> findings,
            List<String> impactedDependents,
            SchemaSnapshot simulatedSnapshot
    ) {}

    public MigrationCheckResult analyzeMigration(String sql, SchemaSnapshot baseSnapshot, DependencyGraph graph)
            throws JSQLParserException {
        Statement stmt = CCJSqlParserUtil.parse(sql);
        Operation op = toOperation(stmt, sql);
        SchemaContext context = buildContextFromSnapshot(baseSnapshot, graph);
        List<Index> indexes = loadIndexesSafe("public");

        List<Finding> findings = new ArrayList<>();
        for (Rule rule : rules) {
            if (rule instanceof UnindexedForeignKeyRule fkRule) {
                findings.addAll(fkRule.evaluate(op, context, PgVersion.ofMajor(16), indexes));
            } else {
                findings.addAll(rule.evaluate(op, context, PgVersion.ofMajor(16)));
            }
        }

        String target = switch (op) {
            case Operation.AddColumn c -> c.table();
            case Operation.DropColumn c -> c.table();
            case Operation.SetNotNull s -> s.table();
            case Operation.CreateIndex c -> c.table();
            case Operation.DropTable t -> t.table();
            case Operation.Truncate t -> t.table();
            case Operation.AlterColumnType a -> a.table();
            case Operation.RenameColumn rc -> rc.table();
            case Operation.RenameTable rt -> rt.oldTable();
            case Operation.AddCheck ac -> ac.table();
            case Operation.AddUnique au -> au.table();
            case Operation.DropIndex di -> di.table();
            case Operation.AddForeignKey fk -> fk.table();
            case Operation.MigrationBatch ignored -> "";
            case Operation.UnknownOperation ignored -> "";
        };

        List<String> impacted = (graph != null && !target.isBlank())
                ? List.copyOf(graph.getTransitiveDependentsOf(target))
                : List.of();

        SchemaSnapshot nextSnapshot = (baseSnapshot != null)
                ? schemaSimulator.apply(baseSnapshot, op)
                : null;

        return new MigrationCheckResult(op, findings, impacted, nextSnapshot);
    }
}