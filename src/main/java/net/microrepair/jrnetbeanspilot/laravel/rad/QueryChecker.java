// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo - https://microrepair.net
// Project: https://github.com/jorodriguezpr/jrnetbeanspilot
//
// Licensed under the Apache License, Version 2.0 (the "License");
// you may not use this file except in compliance with the License.
// You may obtain a copy of the License at
//
//     http://www.apache.org/licenses/LICENSE-2.0
//
// Unless required by applicable law or agreed to in writing, software
// distributed under the License is distributed on an "AS IS" BASIS,
// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
// See the License for the specific language governing permissions and
// limitations under the License.
//
// SPDX-License-Identifier: Apache-2.0
package net.microrepair.jrnetbeanspilot.laravel.rad;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import net.microrepair.jrnetbeanspilot.laravel.expert.DbSchema;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelIndex;

/**
 * 0.12.0: checks the tables and columns that PHP code uses against the real database of the connection each query
 * runs on (the structure only: no rows are read). Finds tables and columns that do not exist (with the closest real
 * names), and maps the literal values the code writes to and looks for in each column (a status column's values and
 * where each is set), with values that differ only in case or are looked for but never written. No AI.
 */
public final class QueryChecker {

    /** One finding: error (not in the database), warning (could not check, values that may be wrong), info. */
    public static final class Finding {
        public final String level;
        public final String text;
        public final String file;
        public final int line;

        Finding(String level, String text, String file, int line) {
            this.level = level;
            this.text = text;
            this.file = file;
            this.line = line;
        }

        public String where() {
            return file + (line > 0 ? ":" + line : "");
        }
    }

    /** Reads a connection's structure ("" = the default connection); throws when it cannot. */
    public interface Schemas {
        DbSchema schema(String connection) throws IOException;
    }

    /** What the check found. */
    public static final class Report {
        public final List<Finding> findings = new ArrayList<>();
        /** "table.column (connection)" -> value -> where it is set ("set file:line") or looked for. */
        public final Map<String, Map<String, List<String>>> values = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        public final List<String> connections = new ArrayList<>();
        public int files;
        public int uses;
        public int checked;
        public int dynamic;

        public int count(String level) {
            int n = 0;
            for (Finding f : findings) {
                if (f.level.equals(level)) {
                    n++;
                }
            }
            return n;
        }

        /** The report as text for the transcript. */
        public String text() {
            StringBuilder b = new StringBuilder();
            b.append("Checked ").append(checked).append(" of ").append(uses).append(" database uses in ").append(files)
                    .append(files == 1 ? " file" : " files").append(connections.isEmpty() ? "" : " against "
                    + String.join(", ", connections)).append(".\n");
            int e = count("error");
            int w = count("warning");
            b.append(e == 0 ? "No missing tables or columns." : e + (e == 1 ? " problem" : " problems") + " found.")
                    .append(w > 0 ? " " + w + (w == 1 ? " warning." : " warnings.") : "").append("\n");
            for (String level : new String[] {"error", "warning", "info"}) {
                for (Finding f : findings) {
                    if (f.level.equals(level)) {
                        b.append("\n").append(level.equals("error") ? "Problem" : level.equals("warning") ? "Warning" : "Note")
                                .append(": ").append(f.text).append("\n    ").append(f.where());
                    }
                }
            }
            if (!values.isEmpty()) {
                b.append("\n\nValues the code writes and looks for (columns with more than one value):");
                for (Map.Entry<String, Map<String, List<String>>> col : values.entrySet()) {
                    b.append("\n\n").append(col.getKey());
                    for (Map.Entry<String, List<String>> v : col.getValue().entrySet()) {
                        b.append("\n  '").append(v.getKey()).append("': ").append(String.join(", ", v.getValue()));
                    }
                }
            }
            return b.toString().replaceAll("\n{3,}", "\n\n").strip();
        }
    }

    private QueryChecker() {
    }

    /** Checks the PHP files (project-relative). */
    public static Report check(RadProject p, List<String> files, Schemas schemas) {
        Report r = new Report();
        Map<String, DbSchema> read = new LinkedHashMap<>();
        Map<String, String> failed = new LinkedHashMap<>();
        Map<String, Integer> failedUses = new LinkedHashMap<>();
        List<String> dynamicAt = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        Map<String, Map<String, List<String[]>>> vals = new LinkedHashMap<>();
        Map<String, QueryScanner.ModelInfo> models = p.models();
        for (String f : files) {
            String text = p.text(f);
            if (text.isEmpty() || !text.contains("::")) {
                continue;
            }
            List<QueryScanner.Use> uses = QueryScanner.scan(f, text, models);
            if (uses.isEmpty()) {
                continue;
            }
            r.files++;
            for (QueryScanner.Use u : uses) {
                r.uses++;
                if (u.dynamic) {
                    r.dynamic++;
                    if (dynamicAt.size() < 6) {
                        dynamicAt.add(u.file + ":" + u.line);
                    }
                }
                if (u.connection == null) {
                    add(r, seen, "warning", "The connection of this query is chosen at run time, so it was not checked: "
                            + u.snippet, u.file, u.line);
                    continue;
                }
                String conn = u.connection;
                if (failed.containsKey(conn)) {
                    failedUses.merge(conn, 1, Integer::sum);
                    continue;
                }
                DbSchema db = read.get(conn);
                if (db == null) {
                    try {
                        db = schemas.schema(conn);
                        read.put(conn, db);
                        String shown = conn.isEmpty() ? "the default connection (" + db.connection + ")" : "connection '" + conn + "'";
                        r.connections.add(shown);
                    } catch (IOException | RuntimeException ex) {
                        failed.put(conn, ex.getMessage() == null ? ex.toString() : ex.getMessage());
                        failedUses.merge(conn, 1, Integer::sum);
                        continue;
                    }
                }
                r.checked++;
                checkUse(r, seen, u, db, conn);
                collectValues(vals, u, conn);
            }
        }
        for (Map.Entry<String, String> e : failed.entrySet()) {
            String name = e.getKey().isEmpty() ? "the default connection" : "connection '" + e.getKey() + "'";
            r.findings.add(new Finding("warning", "The database of " + name + " could not be read, so its "
                    + failedUses.get(e.getKey()) + " queries were not checked: " + e.getValue(), "config/database.php", 0));
        }
        if (r.dynamic > 0) {
            r.findings.add(new Finding("info", r.dynamic + (r.dynamic == 1 ? " query names" : " queries name")
                    + " a table or column made at run time (a variable); those names were not checked. First: "
                    + String.join(", ", dynamicAt), dynamicAt.isEmpty() ? "" : dynamicAt.get(0).replaceFirst(":\\d+$", ""),
                    dynamicAt.isEmpty() ? 0 : Integer.parseInt(dynamicAt.get(0).replaceFirst("^.*:", ""))));
        }
        values(r, vals);
        return r;
    }

    private static void add(Report r, Set<String> seen, String level, String text, String file, int line) {
        if (seen.add(level + "|" + text + "|" + file + "|" + line)) {
            r.findings.add(new Finding(level, text, file, line));
        }
    }

    private static String on(String conn, DbSchema db) {
        return conn.isEmpty() ? "the default connection (" + db.connection + ")" : "connection '" + conn + "'";
    }

    /** The table or view of a name as written (schema.table, [dbo].[t]); null when not there; "" for another database. */
    private static DbSchema.Table find(DbSchema db, String name) {
        String n = name.replaceAll("[\\[\\]\"`]", "");
        String[] parts = n.split("\\.");
        DbSchema.Table t = db.tableOrView(n);
        if (t == null && parts.length >= 2) {
            t = db.tableOrView(parts[parts.length - 1]);
        }
        return t;
    }

    private static void checkUse(Report r, Set<String> seen, QueryScanner.Use u, DbSchema db, String conn) {
        Map<String, DbSchema.Table> found = new LinkedHashMap<>();
        boolean allFound = true;
        for (String t : u.knownTables()) {
            if (t.replaceAll("[\\[\\]\"`]", "").split("\\.").length >= 3) {
                allFound = false; // another database (db.schema.table): not checked
                continue;
            }
            DbSchema.Table tb = find(db, t);
            if (tb == null) {
                allFound = false;
                List<String> names = new ArrayList<>();
                db.tables.forEach(x -> names.add(x.qualified()));
                db.views.forEach(x -> names.add(x.qualified()));
                List<String> near = LaravelIndex.closest(QueryScanner.last(t), names, 3);
                add(r, seen, "error", "Table '" + t + "' is not in the database of " + on(conn, db)
                        + (near.isEmpty() ? "" : ". Did you mean: " + String.join(", ", near) + "?")
                        + (db.viewsRead ? "" : " (Views were not read: read the database structure again to include them.)")
                        + " [" + u.kind + ", " + u.access() + "]", u.file, u.line);
            } else {
                found.put(t, tb);
            }
        }
        boolean oneTable = u.tables.size() == 1 && found.size() == 1 && !u.complex;
        for (QueryScanner.Col c : u.columns) {
            if (c.name.contains("?")) {
                continue;
            }
            DbSchema.Table tb = null;
            String tableName = null;
            if (!c.qualifier.isEmpty()) {
                tableName = u.tableOf(c.qualifier);
                tb = tableName == null ? null : found.get(tableName);
                if (tb == null) {
                    continue;
                }
            } else if (oneTable) {
                tableName = found.keySet().iterator().next();
                tb = found.get(tableName);
            } else {
                // without a table name in a join: wrong only when no table of the query has it
                if (!allFound || found.isEmpty() || u.complex || u.tables.containsKey("?")) {
                    continue;
                }
                boolean any = false;
                for (DbSchema.Table x : found.values()) {
                    any |= x.column(c.name) != null;
                }
                if (!any) {
                    add(r, seen, "error", "Column '" + c.name + "' (" + c.how + ") is in none of the tables "
                            + String.join(", ", found.keySet()) + " (" + on(conn, db) + ")", u.file, u.line);
                }
                continue;
            }
            if (tb.column(c.name) == null) {
                List<String> cols = new ArrayList<>();
                tb.columns.forEach(x -> cols.add(x.name));
                List<String> near = LaravelIndex.closest(c.name, cols, 3);
                add(r, seen, "error", "Column '" + c.name + "' (" + c.how + ") is not in " + (db.views.contains(tb) ? "view" : "table") + " '" + tableName + "' (" + on(conn, db) + ")"
                        + (near.isEmpty() ? "" : ". Did you mean: " + String.join(", ", near) + "?"), u.file, u.line);
            }
        }
    }

    private static void collectValues(Map<String, Map<String, List<String[]>>> vals, QueryScanner.Use u, String conn) {
        List<String> known = u.knownTables();
        if (u.values.isEmpty() || known.isEmpty()) {
            return;
        }
        for (QueryScanner.Value v : u.values) {
            String table = known.size() == 1 ? known.get(0) : null;
            if (table == null) {
                continue;
            }
            // dbo.orders and orders are the same table of the default schema
            String name = table.replaceAll("[\\[\\]\"`]", "").replaceFirst("(?i)^(?:dbo|public)\\.(?=[^.]+$)", "");
            String key = name + "." + v.column + (conn.isEmpty() ? "" : " (connection '" + conn + "')");
            vals.computeIfAbsent(key, k -> new LinkedHashMap<>()).computeIfAbsent(v.value, k -> new ArrayList<>())
                    .add(new String[] {v.how, u.file + ":" + u.line});
        }
    }

    private static void values(Report r, Map<String, Map<String, List<String[]>>> vals) {
        for (Map.Entry<String, Map<String, List<String[]>>> col : vals.entrySet()) {
            Map<String, List<String[]>> byValue = col.getValue();
            if (byValue.size() < 2) {
                continue;
            }
            Map<String, List<String>> shown = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            boolean anySet = false;
            for (Map.Entry<String, List<String[]>> v : byValue.entrySet()) {
                List<String> where = new ArrayList<>();
                boolean set = false;
                for (String[] w : v.getValue()) {
                    String one = (w[0].equals("set") ? "set " : "looked for ") + w[1];
                    if (!where.contains(one)) {
                        where.add(one);
                    }
                    set |= w[0].equals("set");
                }
                anySet |= set;
                shown.merge(v.getKey(), where, (a, b) -> {
                    List<String> m = new ArrayList<>(a);
                    m.addAll(b);
                    return m;
                });
            }
            r.values.put(col.getKey(), new LinkedHashMap<>(shown));
            // values that differ only in case
            Map<String, List<String>> lower = new LinkedHashMap<>();
            for (String v : byValue.keySet()) {
                lower.computeIfAbsent(v.toLowerCase(Locale.ROOT), k -> new ArrayList<>()).add(v);
            }
            for (List<String> same : lower.values()) {
                if (same.size() > 1) {
                    String[] first = byValue.get(same.get(1)).get(0);
                    r.findings.add(new Finding("warning", col.getKey() + ": the values " + String.join(" and ", same)
                            + " differ only in upper/lower case; check that the code uses one spelling.",
                            first[1].replaceFirst(":\\d+$", ""), Integer.parseInt(first[1].replaceFirst("^.*:", ""))));
                }
            }
            // looked for but never written, while a written value is spelled almost the same: a likely typo
            for (Map.Entry<String, List<String[]>> v : byValue.entrySet()) {
                boolean set = v.getValue().stream().anyMatch(w -> w[0].equals("set"));
                if (set || !anySet || lower.get(v.getKey().toLowerCase(Locale.ROOT)).size() > 1) {
                    continue;
                }
                for (Map.Entry<String, List<String[]>> w : byValue.entrySet()) {
                    boolean written = w.getValue().stream().anyMatch(x -> x[0].equals("set"));
                    String a = v.getKey().toLowerCase(Locale.ROOT);
                    String b = w.getKey().toLowerCase(Locale.ROOT);
                    if (written && !a.equals(b) && a.length() > 2 && RouteMap.distance(a, b) <= Math.max(1, b.length() / 5)) {
                        String[] first = v.getValue().get(0);
                        r.findings.add(new Finding("warning", col.getKey() + ": the code looks for '" + v.getKey()
                                + "' but writes '" + w.getKey() + "'; check the spelling.", first[1].replaceFirst(":\\d+$", ""),
                                Integer.parseInt(first[1].replaceFirst("^.*:", ""))));
                        break;
                    }
                }
            }
        }
    }
}
