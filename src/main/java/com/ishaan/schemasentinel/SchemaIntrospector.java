package com.ishaan.schemasentinel;

import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Component
public class SchemaIntrospector {

    private final DataSource dataSource;

    public SchemaIntrospector(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    public SchemaSnapshot introspect(String targetSchema) throws SQLException {
        String schema = (targetSchema == null || targetSchema.isBlank()) ? "public" : targetSchema;

        try (Connection conn = dataSource.getConnection()) {
            String dbName = conn.getCatalog();
            String pgVersion = querySingleString(conn, "SELECT version()");

            Map<String, List<Column>> columnsByTable = loadColumns(conn, schema);
            List<Table> tables = loadTables(conn, schema, columnsByTable);

            return new SchemaSnapshot(
                    dbName,
                    pgVersion,
                    Instant.now(),
                    tables
            );
        }
    }

    public List<Index> introspectIndexes(String targetSchema) throws SQLException {
        String schema = (targetSchema == null || targetSchema.isBlank()) ? "public" : targetSchema;
        String sql = """
                SELECT
                    idx_cls.relname AS index_name,
                    tbl_cls.relname AS table_name,
                    idx.indisunique AS is_unique,
                    idx.indisprimary AS is_primary,
                    idx.indisvalid AS is_valid,
                    pg_get_expr(idx.indpred, idx.indrelid) AS predicate,
                    string_agg(att.attname, ',' ORDER BY ord.nr) AS cols
                FROM pg_index idx
                JOIN pg_class idx_cls ON idx_cls.oid = idx.indexrelid
                JOIN pg_class tbl_cls ON tbl_cls.oid = idx.indrelid
                JOIN pg_namespace ns ON ns.oid = tbl_cls.relnamespace
                LEFT JOIN LATERAL unnest(idx.indkey) WITH ORDINALITY AS ord(attnum, nr) ON ord.attnum > 0
                LEFT JOIN pg_attribute att ON att.attrelid = tbl_cls.oid AND att.attnum = ord.attnum
                WHERE ns.nspname = ?
                  AND tbl_cls.relkind IN ('r', 'p')
                GROUP BY idx_cls.relname, tbl_cls.relname, idx.indisunique, idx.indisprimary, idx.indisvalid, idx.indpred, idx.indrelid
                ORDER BY tbl_cls.relname, idx_cls.relname
                """;

        List<Index> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, schema);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String colsRaw = rs.getString("cols");
                    List<String> cols = (colsRaw == null || colsRaw.isBlank())
                            ? List.of()
                            : List.of(colsRaw.split(","));
                    result.add(new Index(
                            rs.getString("index_name"),
                            rs.getString("table_name"),
                            cols,
                            rs.getBoolean("is_unique"),
                            rs.getBoolean("is_primary"),
                            rs.getBoolean("is_valid"),
                            rs.getString("predicate")
                    ));
                }
            }
        }
        return result;
    }

    public List<Constraint> introspectConstraints(String targetSchema) throws SQLException {
        String schema = (targetSchema == null || targetSchema.isBlank()) ? "public" : targetSchema;
        String sql = """
                SELECT
                    con.conname AS constraint_name,
                    tbl.relname AS table_name,
                    con.contype::text AS constraint_type,
                    con.convalidated AS is_validated,
                    pg_get_constraintdef(con.oid) AS definition,
                    string_agg(att.attname, ',' ORDER BY ord.nr) AS cols
                FROM pg_constraint con
                JOIN pg_class tbl ON tbl.oid = con.conrelid
                JOIN pg_namespace ns ON ns.oid = con.connamespace
                LEFT JOIN LATERAL unnest(con.conkey) WITH ORDINALITY AS ord(attnum, nr) ON true
                LEFT JOIN pg_attribute att ON att.attrelid = tbl.oid AND att.attnum = ord.attnum
                WHERE ns.nspname = ?
                  AND tbl.relkind IN ('r', 'p')
                GROUP BY con.conname, tbl.relname, con.contype, con.convalidated, con.oid
                ORDER BY tbl.relname, con.conname
                """;

        List<Constraint> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, schema);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String colsRaw = rs.getString("cols");
                    List<String> cols = (colsRaw == null || colsRaw.isBlank())
                            ? List.of()
                            : List.of(colsRaw.split(","));
                    result.add(new Constraint(
                            rs.getString("constraint_name"),
                            rs.getString("table_name"),
                            rs.getString("constraint_type"),
                            cols,
                            rs.getBoolean("is_validated"),
                            rs.getString("definition")
                    ));
                }
            }
        }
        return result;
    }

    public List<ForeignKey> introspectForeignKeys(String targetSchema) throws SQLException {
        String schema = (targetSchema == null || targetSchema.isBlank()) ? "public" : targetSchema;
        String sql = """
                SELECT
                    con.conname AS fk_name,
                    src_tbl.relname AS source_table,
                    tgt_tbl.relname AS target_table,
                    con.convalidated AS is_validated,
                    (SELECT string_agg(att.attname, ',' ORDER BY ord.nr)
                     FROM unnest(con.conkey) WITH ORDINALITY AS ord(attnum, nr)
                     JOIN pg_attribute att ON att.attrelid = src_tbl.oid AND att.attnum = ord.attnum) AS src_cols,
                    (SELECT string_agg(att.attname, ',' ORDER BY ord.nr)
                     FROM unnest(con.confkey) WITH ORDINALITY AS ord(attnum, nr)
                     JOIN pg_attribute att ON att.attrelid = tgt_tbl.oid AND att.attnum = ord.attnum) AS tgt_cols
                FROM pg_constraint con
                JOIN pg_class src_tbl ON src_tbl.oid = con.conrelid
                JOIN pg_class tgt_tbl ON tgt_tbl.oid = con.confrelid
                JOIN pg_namespace ns ON ns.oid = src_tbl.relnamespace
                WHERE con.contype = 'f'
                  AND ns.nspname = ?
                ORDER BY src_tbl.relname, con.conname
                """;

        List<ForeignKey> result = new ArrayList<>();
        try (Connection conn = dataSource.getConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, schema);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String srcRaw = rs.getString("src_cols");
                    String tgtRaw = rs.getString("tgt_cols");
                    result.add(new ForeignKey(
                            rs.getString("fk_name"),
                            rs.getString("source_table"),
                            (srcRaw == null || srcRaw.isBlank()) ? List.of() : List.of(srcRaw.split(",")),
                            rs.getString("target_table"),
                            (tgtRaw == null || tgtRaw.isBlank()) ? List.of() : List.of(tgtRaw.split(",")),
                            rs.getBoolean("is_validated")
                    ));
                }
            }
        }
        return result;
    }

    private Map<String, List<Column>> loadColumns(Connection conn, String schema) throws SQLException {
        String sql = """
                SELECT
                    table_name,
                    column_name,
                    data_type,
                    is_nullable,
                    column_default,
                    ordinal_position
                FROM information_schema.columns
                WHERE table_schema = ?
                ORDER BY table_name, ordinal_position
                """;

        Map<String, List<Column>> map = new HashMap<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, schema);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String tableName = rs.getString("table_name");
                    Column col = new Column(
                            rs.getString("column_name"),
                            rs.getString("data_type"),
                            "YES".equalsIgnoreCase(rs.getString("is_nullable")),
                            rs.getString("column_default"),
                            rs.getInt("ordinal_position")
                    );
                    map.computeIfAbsent(tableName, k -> new ArrayList<>()).add(col);
                }
            }
        }
        return map;
    }

    private List<Table> loadTables(Connection conn, String schema, Map<String, List<Column>> columnsByTable) throws SQLException {
        String sql = """
                SELECT
                    ns.nspname AS schema_name,
                    c.relname AS table_name,
                    c.reltuples AS est_rows,
                    pg_total_relation_size(c.oid) AS total_bytes
                FROM pg_class c
                JOIN pg_namespace ns ON ns.oid = c.relnamespace
                WHERE ns.nspname = ?
                  AND c.relkind IN ('r', 'p')
                ORDER BY c.relname
                """;

        List<Table> tables = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setString(1, schema);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    String tableName = rs.getString("table_name");
                    tables.add(new Table(
                            rs.getString("schema_name"),
                            tableName,
                            columnsByTable.getOrDefault(tableName, List.of()),
                            rs.getDouble("est_rows"),
                            rs.getLong("total_bytes")
                    ));
                }
            }
        }
        return tables;
    }

    private String querySingleString(Connection conn, String sql) throws SQLException {
        try (PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getString(1) : "unknown";
        }
    }
}