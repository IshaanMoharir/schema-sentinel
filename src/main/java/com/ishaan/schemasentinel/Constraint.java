package com.ishaan.schemasentinel;

import java.util.List;

public record Constraint(
        String name,
        String tableName,
        String type,
        List<String> columns,
        boolean validated,
        String definition
) {}