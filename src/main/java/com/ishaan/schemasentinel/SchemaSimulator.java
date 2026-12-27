package com.ishaan.schemasentinel;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

public class SchemaSimulator {

    public SchemaSnapshot apply(SchemaSnapshot snapshot, Operation op) {
        if (snapshot == null) {
            return null;
        }

        List<Table> updatedTables = new ArrayList<>();
        for (Table table : snapshot.tables()) {
            if (!table.name().equalsIgnoreCase(targetTableName(op))) {
                updatedTables.add(table);
                continue;
            }

            if (op instanceof Operation.DropTable) {
                continue;
            }

            if (op instanceof Operation.Truncate) {
                updatedTables.add(new Table(
                        table.schema(),
                        table.name(),
                        table.columns(),
                        0.0,
                        0L
                ));
                continue;
            }

            if (op instanceof Operation.AddColumn addCol) {
                List<Column> newCols = new ArrayList<>(table.columns());
                newCols.add(new Column(
                        addCol.column(),
                        addCol.type(),
                        addCol.nullable(),
                        addCol.defaultExpr(),
                        newCols.size() + 1
                ));
                updatedTables.add(new Table(
                        table.schema(),
                        table.name(),
                        List.copyOf(newCols),
                        table.estimatedRows(),
                        table.totalSizeBytes()
                ));
                continue;
            }

            if (op instanceof Operation.DropColumn dropCol) {
                List<Column> remaining = new ArrayList<>();
                int pos = 1;
                for (Column col : table.columns()) {
                    if (!col.name().equalsIgnoreCase(dropCol.column())) {
                        remaining.add(new Column(
                                col.name(),
                                col.dataType(),
                                col.nullable(),
                                col.defaultValue(),
                                pos++
                        ));
                    }
                }
                updatedTables.add(new Table(
                        table.schema(),
                        table.name(),
                        List.copyOf(remaining),
                        table.estimatedRows(),
                        table.totalSizeBytes()
                ));
                continue;
            }

            updatedTables.add(table);
        }

        return new SchemaSnapshot(
                snapshot.databaseName(),
                snapshot.pgVersion(),
                Instant.now(),
                List.copyOf(updatedTables)
        );
    }

    private String targetTableName(Operation op) {
        return switch (op) {
            case Operation.AddColumn c -> c.table();
            case Operation.DropColumn c -> c.table();
            case Operation.CreateIndex c -> c.table();
            case Operation.DropTable t -> t.table();
            case Operation.Truncate t -> t.table();
            case Operation.UnknownOperation ignored -> "";
            default -> "";
        };
    }
    }
