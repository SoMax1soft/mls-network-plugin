// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.tables;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class TableRegistry {

    private final Map<String, Table> tables = new LinkedHashMap<>();

    public synchronized Table register(String name, List<String> columns) {
        Table table = new Table(name, columns);
        Table existing = tables.get(name);
        if (existing != null) {
            if (!existing.equals(table)) {
                throw new IllegalStateException("table " + name + " is already registered with other columns");
            }
            return existing;
        }
        tables.put(name, table);
        return table;
    }

    public synchronized Table table(String name) {
        Table table = tables.get(name);
        if (table == null) {
            throw new IllegalArgumentException("unknown table " + name);
        }
        return table;
    }

    public synchronized List<Table> tables() {
        return List.copyOf(new ArrayList<>(tables.values()));
    }
}
