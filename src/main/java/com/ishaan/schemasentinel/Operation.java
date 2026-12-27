package com.ishaan.schemasentinel;

public sealed interface Operation permits
        Operation.AddColumn,
        Operation.DropColumn,
        Operation.CreateIndex,
        Operation.DropTable,
        Operation.Truncate,
        Operation.SetNotNull,
        Operation.AlterColumnType,
        Operation.RenameColumn,
        Operation.RenameTable,
        Operation.AddCheck,
        Operation.AddUnique,
        Operation.DropIndex,
        Operation.MigrationBatch,
        Operation.AddForeignKey,
        Operation.UnknownOperation {

    record AddColumn(
            String table,
            String column,
            String type,
            boolean nullable,
            String defaultExpr,
            boolean defaultVolatile
    ) implements Operation {}

    record DropColumn(
            String table,
            String column
    ) implements Operation {}

    record CreateIndex(
            String table,
            String indexName,
            boolean concurrent,
            boolean unique
    ) implements Operation {}

    record DropTable(
            String table
    ) implements Operation {}

    record Truncate(
            String table
    ) implements Operation {}

    record UnknownOperation(
            String rawSql,
            String reason
    ) implements Operation {}
    record SetNotNull(String table, String column) implements Operation {}
    record AlterColumnType(String table, String column, String newType) implements Operation {}
    record AddForeignKey(String table, String column, String targetTable, String targetColumn, boolean notValid) implements Operation {}
    record RenameColumn(String table, String oldColumn, String newColumn) implements Operation {}
    record RenameTable(String oldTable, String newTable) implements Operation {}
    record AddCheck(String table, String constraintName, boolean notValid) implements Operation {}
    record AddUnique(String table, String constraintName) implements Operation {}
    record DropIndex(String indexName, String table, boolean concurrently, boolean backsConstraint) implements Operation {}
    record MigrationBatch(int heavyOperationCount, boolean hasLockTimeout, boolean hasStatementTimeout) implements Operation {}
}