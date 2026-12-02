// Copyright (c) 2026 MLSAC. All Rights Reserved.
package italy.mlsac.net.crystal.tables;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public record Table(String name, List<String> columns) {

    private static final Pattern NAME = Pattern.compile("[a-z][a-z0-9_]{0,47}");

    public Table {
        if (name == null || !NAME.matcher(name).matches()) {
            throw new IllegalArgumentException("bad table name " + name);
        }
        if (columns == null || columns.isEmpty()) {
            throw new IllegalArgumentException("table " + name + " has no columns");
        }
        columns = List.copyOf(columns);
        Set<String> seen = new HashSet<>();
        for (String column : columns) {
            if (column == null || column.isEmpty() || column.contains(",") || column.contains("\n")
                    || !seen.add(column)) {
                throw new IllegalArgumentException("bad or duplicate column " + column + " in " + name);
            }
        }
    }

    public String header() {
        return String.join(",", columns);
    }

    public String fileName() {
        return name + ".csv.gz";
    }
}
