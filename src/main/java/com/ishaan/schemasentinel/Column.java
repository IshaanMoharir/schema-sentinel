package com.ishaan.schemasentinel;

public record Column(
        String name,
        String dataType,
        boolean nullable,
        String defaultValue,
        int ordinalPosition
) {}