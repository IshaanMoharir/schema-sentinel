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

@Service
public class DdlAnalyzerService {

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
            return new Operation.UnknownOperation(rawSql, "Unsupported DROP target: " + type);
        }

        if (stmt instanceof Truncate truncate) {
            String table = truncate.getTable() != null ? truncate.getTable().getName() : "unknown";
            return new Operation.Truncate(table);
        }

        if (stmt instanceof Alter alter) {
            String table = alter.getTable() != null ? alter.getTable().getName() : "unknown";
            if (alter.getAlterExpressions() != null) {
                for (var expr : alter.getAlterExpressions()) {
                    String opName = expr.getOperation() != null ? expr.getOperation().name().toUpperCase(Locale.ROOT) : "";
                    if (opName.contains("DROP")) {
                        String col = (expr.getColumnName() != null && !expr.getColumnName().isBlank())
                                ? expr.getColumnName()
                                : (expr.getColDataTypeList() != null && !expr.getColDataTypeList().isEmpty()
                                ? expr.getColDataTypeList().get(0).getColumnName()
                                : "unknown");
                        return new Operation.DropColumn(table, col);
                    }
                    if (opName.contains("ADD")) {
                        String col = (expr.getColDataTypeList() != null && !expr.getColDataTypeList().isEmpty())
                                ? expr.getColDataTypeList().get(0).getColumnName()
                                : (expr.getColumnName() != null ? expr.getColumnName() : "unknown");
                        String colType = (expr.getColDataTypeList() != null && !expr.getColDataTypeList().isEmpty()
                                && expr.getColDataTypeList().get(0).getColDataType() != null)
                                ? expr.getColDataTypeList().get(0).getColDataType().getDataType()
                                : "UNKNOWN";
                        boolean nullable = !normalized.contains("NOT NULL");
                        String defaultExpr = null;
                        boolean defaultVolatile = false;
                        if (normalized.contains("DEFAULT")) {
                            defaultExpr = "PRESENT";
                            defaultVolatile = normalized.matches("(?s).*\\bDEFAULT\\s+(RANDOM\\(\\)|GEN_RANDOM_UUID\\(\\)|CLOCK_TIMESTAMP\\(\\)|NOW\\(\\)).*");
                        }
                        return new Operation.AddColumn(table, col, colType, nullable, defaultExpr, defaultVolatile);
                    }
                }
            }
            return new Operation.UnknownOperation(rawSql, "Unhandled ALTER expression");
        }

        return new Operation.UnknownOperation(rawSql, "Unsupported statement type: " + stmt.getClass().getSimpleName());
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
            new NoConcurrentIndexRule(),
            new VolatileDefaultAddColumnRule(),
            new DropTableRule(),
            new DropColumnRule(),
            new TruncateRule()
    );

    public List<Finding> analyzeWithRules(String sql) throws JSQLParserException {
        Statement stmt = CCJSqlParserUtil.parse(sql);
        Operation op = toOperation(stmt, sql);
        List<Finding> findings = new ArrayList<>();
        for (Rule rule : rules) {
            findings.addAll(rule.evaluate(op, SchemaContext.empty(), PgVersion.ofMajor(16)));
        }
        return findings;
    }
    private final SchemaSimulator schemaSimulator = new SchemaSimulator();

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

        List<Finding> findings = new ArrayList<>();
        for (Rule rule : rules) {
            findings.addAll(rule.evaluate(op, SchemaContext.empty(), PgVersion.ofMajor(16)));;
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