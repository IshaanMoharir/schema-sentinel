package com.ishaan.schemasentinel;

import java.util.List;

public interface Rule {
    List<Finding> evaluate(Operation op, SchemaContext ctx, PgVersion version);
}