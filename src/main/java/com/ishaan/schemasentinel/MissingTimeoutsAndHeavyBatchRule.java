package com.ishaan.schemasentinel;

import java.util.List;

public class MissingTimeoutsAndHeavyBatchRule implements Rule {
    @Override
    public List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version) {
        if (op instanceof Operation.MigrationBatch batch) {
            if (!batch.hasLockTimeout() || !batch.hasStatementTimeout()) {
                return List.of(new Finding(
                        "R-MISSING-MIGRATION-TIMEOUTS",
                        "HIGH",
                        "Migration lacks explicit lock_timeout or statement_timeout settings",
                        "ACCESS EXCLUSIVE (queued)",
                        false,
                        "Without lock_timeout, a waiting ACCESS EXCLUSIVE lock can sit in the lock queue and block subsequent queries behind it; without statement_timeout, long DDL can stall connections",
                        "Set lock_timeout (e.g. 2s–5s with retry/backoff) and statement_timeout at the start of the migration session"
                ));
            }
            if (batch.heavyOperationCount() >= 3) {
                return List.of(new Finding(
                        "R-HEAVY-DDL-BATCH",
                        "MEDIUM",
                        "Migration bundles " + batch.heavyOperationCount() + " heavy/locking DDL operations together",
                        "ACCESS EXCLUSIVE",
                        false,
                        "Holding multiple table locks across a large batch increases lock contention, blast radius, and rollback complexity",
                        "Split heavy DDL steps into smaller, targeted migrations with clear verification between steps"
                ));
            }
        }
        return List.of();
    }
}