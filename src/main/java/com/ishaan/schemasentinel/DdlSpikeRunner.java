//
// Source code recreated from a .class file by IntelliJ IDEA
// (powered by Fernflower decompiler)
//

package com.ishaan.schemasentinel;

import java.io.PrintStream;
import java.util.List;
import net.sf.jsqlparser.parser.CCJSqlParserUtil;
import net.sf.jsqlparser.statement.Statement;
import net.sf.jsqlparser.statement.alter.Alter;
import net.sf.jsqlparser.statement.create.index.CreateIndex;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

@Component
public class DdlSpikeRunner implements CommandLineRunner {
    public void run(String... args) throws Exception {
        for(String sql : List.of("ALTER TABLE orders ADD COLUMN status TEXT", "ALTER TABLE orders ALTER COLUMN customer_id TYPE BIGINT", "CREATE INDEX CONCURRENTLY idx_orders_customer ON orders (customer_id)")) {
            Statement stmt = CCJSqlParserUtil.parse(sql);
            System.out.println("SQL   : " + sql);
            System.out.println("Class : " + stmt.getClass().getSimpleName());
            if (stmt instanceof Alter alter) {
                System.out.println("Table : " + alter.getTable().getName());
            } else if (stmt instanceof CreateIndex idx) {
                PrintStream var10000 = System.out;
                String var10001 = idx.getIndex().getName();
                var10000.println("Index : " + var10001 + " on " + idx.getTable().getName());
            }

            System.out.println("---");
        }

    }
}
