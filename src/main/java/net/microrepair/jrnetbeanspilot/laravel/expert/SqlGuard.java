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
package net.microrepair.jrnetbeanspilot.laravel.expert;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.19.0 (no migrations mode): makes the SQL statements of a migration safe to run by hand, more than once.
 * Each statement that only ADDS (a table, a column, an index, a key) gets a check first, so it does nothing when the
 * object already exists. Each statement that DROPS, RENAMES or CHANGES something that exists is written as a comment
 * and is never run unless the user removes the comment marks.
 */
public final class SqlGuard {

    /** One statement of the script: its SQL, whether it is destructive, and the text written for it. */
    public static final class Part {
        public final String sql;
        public final boolean destructive;
        public final String text;

        Part(String sql, boolean destructive, String text) {
            this.sql = sql;
            this.destructive = destructive;
            this.text = text;
        }
    }

    private static final String IDENT_ONE = "(?:\"[^\"]+\"|\\[[^\\]]+\\]|`[^`]+`|[A-Za-z_][A-Za-z0-9_$#@]*)";
    private static final String IDENT = IDENT_ONE + "(?:\\s*\\.\\s*" + IDENT_ONE + ")*";

    private static final Pattern DESTRUCTIVE = Pattern.compile("(?is)\\b(?:drop|truncate|rename|sp_rename|modify|exec|execute)\\b"
            + "|\\balter\\s+column\\b|\\bchange\\s+(?:column\\b|[`\"\\[]|\\w)|\\bdelete\\s+from\\b|\\bupdate\\s+\\S+\\s+set\\b"
            + "|\\binsert\\s+into\\s+\\S*__temp__");

    private static final Pattern CREATE_TABLE = Pattern.compile("(?is)^\\s*create\\s+table\\s+(?!if\\s+not\\s+exists)(" + IDENT + ")");
    private static final Pattern ADD_CONSTRAINT = Pattern.compile("(?is)^\\s*alter\\s+table\\s+(" + IDENT + ")\\s+add\\s+constraint\\s+("
            + IDENT + ")");
    private static final Pattern ADD = Pattern.compile("(?is)^\\s*alter\\s+table\\s+(" + IDENT + ")\\s+add\\s+(?!constraint\\b)(.*)$");
    private static final Pattern CREATE_INDEX = Pattern.compile("(?is)^\\s*create\\s+(unique\\s+)?index\\s+(?!if\\s+not\\s+exists)("
            + IDENT + ")\\s+on\\s+(" + IDENT + ")");

    private SqlGuard() {
    }

    /** True when the statement drops, renames or changes something that exists (or runs dynamic SQL). */
    public static boolean destructive(String sql) {
        // quoted names are left out (a column called "drop_date" is not a DROP); string literals are kept on
        // purpose: SQL Server's "remove the default" statement has its DROP inside a string run by EXEC.
        String s = sql.replaceAll("\"[^\"]*\"|\\[[^\\]]*\\]|`[^`]*`", "x");
        return DESTRUCTIVE.matcher(s).find();
    }

    /**
     * The statements of one migration as safe script parts. On SQLite a destructive change rebuilds the table through
     * a "__temp__" copy: those helper statements are destructive too (they only make sense together).
     */
    public static List<Part> parts(List<String> statements, String driver) {
        boolean anyDestructive = statements.stream().anyMatch(SqlGuard::destructive);
        List<Part> out = new ArrayList<>();
        for (String raw : statements) {
            String sql = raw.strip();
            if (sql.endsWith(";")) {
                sql = sql.substring(0, sql.length() - 1).strip();
            }
            if (sql.isEmpty()) {
                continue;
            }
            boolean d = destructive(sql) || anyDestructive && sql.contains("__temp__");
            out.add(new Part(sql, d, d ? commented(sql, driver) : guarded(sql, driver)));
        }
        return out;
    }

    /** The whole body of the script (the header is written by {@link NoMigrations}). */
    public static String body(List<Part> parts) {
        StringBuilder b = new StringBuilder();
        for (Part p : parts) {
            b.append('\n').append(p.text).append('\n');
        }
        return b.toString();
    }

    // ------------------------------------------------------------------ writing

    static String commented(String sql, String driver) {
        StringBuilder b = new StringBuilder();
        b.append("-- DESTRUCTIVE, NOT RUN: it drops, renames or changes something that already exists.\n");
        b.append("-- Read it first. To run it, remove the \"-- \" at the start of the lines below.\n");
        for (String line : terminated(sql, driver).split("\n", -1)) {
            b.append("-- ").append(line).append('\n');
        }
        if (isSqlServer(driver)) {
            b.append("-- GO\n");
        }
        return b.toString().stripTrailing();
    }

    static String guarded(String sql, String driver) {
        String d = driver == null ? "" : driver.toLowerCase(Locale.ROOT);
        switch (d) {
            case "sqlsrv":
                return sqlServer(sql);
            case "pgsql":
                return postgres(sql);
            case "sqlite":
                return sqlite(sql);
            default:
                return mysql(sql);
        }
    }

    private static String sqlServer(String sql) {
        Matcher m = CREATE_TABLE.matcher(sql);
        if (m.find()) {
            return "IF OBJECT_ID(N'" + lit(m.group(1)) + "', N'U') IS NULL\nBEGIN\n    " + indent(sql) + "\nEND\nGO";
        }
        m = ADD_CONSTRAINT.matcher(sql);
        if (m.find()) {
            return "IF OBJECT_ID(N'" + lit(m.group(2)) + "') IS NULL\n    " + indent(sql) + "\nGO";
        }
        m = ADD.matcher(sql);
        if (m.find()) {
            String table = m.group(1);
            StringBuilder b = new StringBuilder();
            for (String def : columns(m.group(2))) {
                String col = unquote(firstIdent(def));
                if (b.length() > 0) {
                    b.append("\n\n");
                }
                b.append("IF COL_LENGTH(N'").append(lit(table)).append("', N'").append(lit(col)).append("') IS NULL\n    ")
                        .append("alter table ").append(table).append(" add ").append(indent(def.strip())).append("\nGO");
            }
            return b.toString();
        }
        m = CREATE_INDEX.matcher(sql);
        if (m.find()) {
            return "IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'" + lit(unquote(m.group(2)))
                    + "' AND object_id = OBJECT_ID(N'" + lit(m.group(3)) + "'))\n    " + indent(sql) + "\nGO";
        }
        return "-- (no existence check for this statement)\n" + sql + "\nGO";
    }

    private static String postgres(String sql) {
        Matcher m = CREATE_TABLE.matcher(sql);
        if (m.find()) {
            return sql.replaceFirst("(?i)^\\s*create\\s+table\\s+", "create table if not exists ") + ";";
        }
        if (CREATE_INDEX.matcher(sql).find()) {
            return sql.replaceFirst("(?i)^\\s*create\\s+(unique\\s+)?index\\s+", "create $1index if not exists ") + ";";
        }
        if (ADD.matcher(sql).find() && sql.matches("(?is).*\\badd\\s+column\\s+.*")) {
            return sql.replaceAll("(?i)\\badd\\s+column\\s+(?!if\\s+not\\s+exists)", "add column if not exists ") + ";";
        }
        Matcher c = ADD_CONSTRAINT.matcher(sql);
        if (c.find()) {
            return skipIf(sql.matches("(?is).*\\bforeign\\s+key\\b.*") ? "foreign" : "index", c.group(1), c.group(2)) + NO_CHECK + sql + ";";
        }
        return NO_CHECK + sql + ";";
    }

    /** The note of a statement the database cannot check first (the Run button checks it with the skip-if line). */
    static final String NO_CHECK = "-- (the database has no existence check for this statement: the Run button skips it when it "
            + "already exists; another SQL tool fails on it the second time and changes nothing)\n";

    /** The line the Run button reads to skip a statement whose column, index or foreign key already exists. */
    static String skipIf(String kind, String table, String name) {
        return "-- jrpilot:skip-if " + kind + " " + unquote(lastPart(table)) + " " + unquote(lastPart(name)) + "\n";
    }

    private static String lastPart(String ident) {
        List<String> parts = new ArrayList<>();
        Matcher m = Pattern.compile(IDENT_ONE).matcher(ident);
        while (m.find()) {
            parts.add(m.group());
        }
        return parts.isEmpty() ? ident.strip() : parts.get(parts.size() - 1);
    }

    /** SQLite and MySQL "alter table t add ...": one statement per added thing, each with its skip-if line. */
    private static String addEach(String sql, Matcher m, boolean mysql) {
        String table = m.group(1);
        StringBuilder b = new StringBuilder();
        for (String clause : columns(m.group(2))) {
            String cl = clause.strip().replaceFirst("(?i)^add\\s+", "");
            String kind = "column";
            String name;
            Matcher x;
            if ((x = Pattern.compile("(?is)^(?:index|key|unique(?:\\s+(?:index|key))?|fulltext(?:\\s+(?:index|key))?|spatial(?:\\s+(?:index|key))?)\\s+("
                    + IDENT_ONE + ")").matcher(cl)).find()) {
                kind = "index";
                name = x.group(1);
            } else if ((x = Pattern.compile("(?is)^constraint\\s+(" + IDENT_ONE + ")").matcher(cl)).find()) {
                kind = cl.matches("(?is).*\\bforeign\\s+key\\b.*") ? "foreign" : "index";
                name = x.group(1);
            } else if (cl.matches("(?is)^primary\\s+key\\b.*")) {
                kind = null;
                name = "";
            } else {
                name = firstIdent(cl.replaceFirst("(?i)^column\\s+", ""));
            }
            if (b.length() > 0) {
                b.append("\n\n");
            }
            if (kind != null) {
                b.append(skipIf(kind, table, name));
            }
            b.append(NO_CHECK).append("alter table ").append(table).append(" add ")
                    .append(mysql ? cl : (cl.matches("(?is)^column\\b.*") ? cl : "column " + cl)).append(';');
        }
        return b.toString();
    }

    private static String sqlite(String sql) {
        if (CREATE_TABLE.matcher(sql).find()) {
            return sql.replaceFirst("(?i)^\\s*create\\s+table\\s+", "create table if not exists ") + ";";
        }
        if (CREATE_INDEX.matcher(sql).find()) {
            return sql.replaceFirst("(?i)^\\s*create\\s+(unique\\s+)?index\\s+", "create $1index if not exists ") + ";";
        }
        Matcher m = ADD.matcher(sql);
        if (m.find()) {
            return addEach(sql, m, false);
        }
        return NO_CHECK + sql + ";";
    }

    private static String mysql(String sql) {
        if (CREATE_TABLE.matcher(sql).find()) {
            return sql.replaceFirst("(?i)^\\s*create\\s+table\\s+", "create table if not exists ") + ";";
        }
        Matcher c = ADD_CONSTRAINT.matcher(sql);
        if (c.find()) {
            return skipIf(sql.matches("(?is).*\\bforeign\\s+key\\b.*") ? "foreign" : "index", c.group(1), c.group(2)) + NO_CHECK + sql + ";";
        }
        Matcher m = ADD.matcher(sql);
        if (m.find()) {
            return addEach(sql, m, true);
        }
        Matcher i = CREATE_INDEX.matcher(sql);
        if (i.find()) {
            return skipIf("index", i.group(3), i.group(2)) + NO_CHECK + sql + ";";
        }
        return NO_CHECK + sql + ";";
    }

    private static boolean isSqlServer(String driver) {
        return "sqlsrv".equalsIgnoreCase(driver);
    }

    private static String terminated(String sql, String driver) {
        return isSqlServer(driver) ? sql : sql + ";";
    }

    private static String indent(String s) {
        return s.replace("\n", "\n    ");
    }

    /** A name as the text of a string literal: 'it''s'. */
    private static String lit(String s) {
        return s.strip().replace("'", "''");
    }

    static String unquote(String id) {
        String s = id.strip();
        if (s.length() >= 2 && (s.startsWith("\"") && s.endsWith("\"") || s.startsWith("[") && s.endsWith("]")
                || s.startsWith("`") && s.endsWith("`"))) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }

    private static String firstIdent(String def) {
        Matcher m = Pattern.compile("^\\s*(" + IDENT_ONE + ")").matcher(def);
        return m.find() ? m.group(1) : def.strip();
    }

    /** "a int null, b decimal(8, 2) not null" -> the column definitions (commas inside () or quotes kept). */
    static List<String> columns(String list) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        char quote = 0;
        int start = 0;
        for (int i = 0; i < list.length(); i++) {
            char c = list.charAt(i);
            if (quote != 0) {
                if (c == quote || quote == '[' && c == ']') {
                    quote = 0;
                }
                continue;
            }
            if (c == '\'' || c == '"' || c == '`' || c == '[') {
                quote = c;
            } else if (c == '(') {
                depth++;
            } else if (c == ')') {
                depth--;
            } else if (c == ',' && depth == 0) {
                out.add(list.substring(start, i));
                start = i + 1;
            }
        }
        out.add(list.substring(start));
        out.removeIf(s -> s.isBlank());
        return out;
    }

    // ------------------------------------------------------------------ running

    /**
     * Splits a script into the batches to run one by one: on "GO" lines when there are any (SQL Server), else on
     * lines that end with ";". Batches that are only comments are left out.
     */
    public static List<String> batches(String script) {
        String[] lines = script.replace("\r\n", "\n").replace('\r', '\n').split("\n", -1);
        boolean go = false;
        for (String l : lines) {
            if (l.strip().matches("(?i)go\\s*;?")) {
                go = true;
                break;
            }
        }
        List<String> out = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String l : lines) {
            if (go && l.strip().matches("(?i)go\\s*;?")) {
                add(out, cur);
                continue;
            }
            cur.append(l).append('\n');
            if (!go && !l.strip().startsWith("--") && l.strip().endsWith(";")) {
                add(out, cur);
            }
        }
        add(out, cur);
        return out;
    }

    private static void add(List<String> out, StringBuilder cur) {
        String b = cur.toString();
        cur.setLength(0);
        if (!code(b).isBlank()) {
            out.add(b.strip());
        }
    }

    /** The batch without its comment lines (what the database really runs). */
    public static String code(String batch) {
        StringBuilder b = new StringBuilder();
        for (String l : batch.split("\n", -1)) {
            if (!l.strip().startsWith("--")) {
                b.append(l).append('\n');
            }
        }
        return b.toString().strip();
    }

    /** The skip-if checks of a batch: [kind, table, name] each. */
    public static List<String[]> skipIfs(String batch) {
        List<String[]> out = new ArrayList<>();
        Matcher m = Pattern.compile("(?m)^\\s*--\\s*jrpilot:skip-if\\s+(column|index|foreign)\\s+(\\S+)\\s+(\\S+)\\s*$").matcher(batch);
        while (m.find()) {
            out.add(new String[] {m.group(1), m.group(2), m.group(3)});
        }
        return out;
    }

    /** The batches that would drop, rename or change something (the user removed the comment marks). */
    public static List<String> destructiveBatches(List<String> batches) {
        List<String> out = new ArrayList<>();
        for (String b : batches) {
            if (destructive(code(b))) {
                out.add(code(b));
            }
        }
        return out;
    }
}
