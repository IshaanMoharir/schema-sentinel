package com.ishaan.schemasentinel;

import java.util.List;

public record Index(
        String name,
        String tableName,
        List<String> columns,
        boolean unique,
        boolean primary,
        boolean valid,
        String predicate
) {}