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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.12.0: the database work of PHP code, by rules (no PHP is run): query builder chains (DB::table, DB::connection),
 * Eloquent model calls and raw SQL (DB::select, DB::update, DB::statement ...). Each use knows its connection, its
 * tables, the columns it names and how (filter, set, insert, select, order), the literal values it writes or looks
 * for, and its file and line. Names built at run time are reported as not known, never guessed.
 */
public final class QueryScanner {

    /** A model the code can call: its table and connection ("" = the default). */
    public static final class ModelInfo {
        public final String table;
        public final String connection;

        public ModelInfo(String table, String connection) {
            this.table = table;
            this.connection = connection;
        }
    }

    /** A column a use names. */
    public static final class Col {
        /** The table or alias written before it ("" when none). */
        public final String qualifier;
        public final String name;
        /** filter, set, insert, select, order, group, join */
        public final String how;

        Col(String qualifier, String name, String how) {
            this.qualifier = qualifier;
            this.name = name;
            this.how = how;
        }
    }

    /** A literal value a use writes to a column (set) or looks for in it (filter). */
    public static final class Value {
        public final String column;
        public final String value;
        public final String how;

        Value(String column, String value, String how) {
            this.column = column;
            this.value = value;
            this.how = how;
        }
    }

    /** One database use. */
    public static final class Use {
        public final String file;
        public final int line;
        /** "" = the default connection; null = chosen at run time. */
        public String connection = "";
        /** query builder, model NAME, raw SQL */
        public String kind = "query builder";
        /** table name -> alias ("" when none); a name is null-free; "?" marks a name made at run time. */
        public final Map<String, String> tables = new LinkedHashMap<>();
        public final List<Col> columns = new ArrayList<>();
        public final List<Value> values = new ArrayList<>();
        public boolean write;
        public boolean delete;
        /** A table or column name is made at run time somewhere in this use. */
        public boolean dynamic;
        /** Raw SQL with a sub-query, a comma join or a UNION: names without a table are not checked. */
        public boolean complex;
        /** The first line of the code, for the report. */
        public String snippet = "";

        Use(String file, int line) {
            this.file = file;
            this.line = line;
        }

        /** The table names that are known (not made at run time). */
        public List<String> knownTables() {
            List<String> out = new ArrayList<>();
            for (String t : tables.keySet()) {
                if (!t.contains("?")) {
                    out.add(t);
                }
            }
            return out;
        }

        /** The table a qualifier (alias or table name) stands for, or null. */
        public String tableOf(String qualifier) {
            for (Map.Entry<String, String> e : tables.entrySet()) {
                if (e.getValue().equalsIgnoreCase(qualifier) || e.getKey().equalsIgnoreCase(qualifier)
                        || last(e.getKey()).equalsIgnoreCase(qualifier)) {
                    return e.getKey();
                }
            }
            return null;
        }

        /** "read", "write" or "delete". */
        public String access() {
            return delete ? "delete" : write ? "write" : "read";
        }
    }

    static String last(String qualified) {
        int dot = qualified.lastIndexOf('.');
        return dot < 0 ? qualified : qualified.substring(dot + 1);
    }

    private static final String UNKNOWN = "\u0001";

    private final String file;
    private final String raw;
    private final String code;
    private final Map<String, String> strings;
    private final Map<String, String> imports;
    private final Map<String, ModelInfo> models;
    private final List<Use> uses = new ArrayList<>();

    private QueryScanner(String file, String php, Map<String, ModelInfo> models) {
        this.file = file;
        this.raw = php;
        this.code = PhpSource.code(php);
        this.strings = PhpSource.strings(php);
        this.imports = PhpSource.uses(php);
        this.models = models == null ? Map.of() : models;
    }

    /**
     * The database uses of a PHP file. {@code models}: short class name (as the project names it) -> table and
     * connection.
     */
    public static List<Use> scan(String file, String php, Map<String, ModelInfo> models) {
        QueryScanner s = new QueryScanner(file, php, models);
        s.run(0, s.code.length());
        return s.uses;
    }

    /** The uses inside a part of the file (a method body). */
    public static List<Use> scan(String file, String php, Map<String, ModelInfo> models, int from, int to) {
        QueryScanner s = new QueryScanner(file, php, models);
        s.run(from, to);
        return s.uses;
    }

    private static final Pattern DB_START = Pattern.compile("(?<![\\w$>\\\\])\\\\?DB\\s*::\\s*(\\w+)\\s*\\(");
    private static final Pattern MODEL_START = Pattern.compile("(?<![\\w$>:\\\\])\\\\?((?:[A-Z]\\w*\\\\)*[A-Z]\\w*)\\s*::\\s*(\\w+)\\s*\\(");
    private static final Set<String> MODEL_CALLS = Set.of("query", "where", "orwhere", "wherein", "wherenotin", "wherenull",
            "wherenotnull", "wherebetween", "wheredate", "wherekey", "find", "findorfail", "findmany", "first", "firstorfail",
            "firstwhere", "firstorcreate", "firstornew", "updateorcreate", "updateorinsert", "create", "forcecreate",
            "insert", "insertgetid", "insertorignore", "update", "upsert", "destroy", "select", "addselect", "orderby",
            "orderbydesc", "latest", "oldest", "pluck", "count", "all", "get", "with", "wherehas", "join", "leftjoin",
            "max", "min", "sum", "avg", "exists", "value", "paginate", "simplepaginate", "chunk", "truncate", "withtrashed",
            "onlytrashed", "increment", "decrement", "groupby", "distinct", "limit", "take", "skip", "having", "make",
            "withcount", "on");

    private void run(int from, int to) {
        Matcher d = DB_START.matcher(code);
        d.region(from, to);
        while (d.find()) {
            chain(d.start(), d.end() - 1, d.group(1), null);
        }
        Matcher m = MODEL_START.matcher(code);
        m.region(from, to);
        while (m.find()) {
            String cls = m.group(1);
            String shortName = cls.replaceFirst("^.*\\\\", "");
            if (shortName.equals("DB") || !MODEL_CALLS.contains(m.group(2).toLowerCase(Locale.ROOT))) {
                continue;
            }
            ModelInfo mi = model(shortName);
            if (mi != null) {
                chain(m.start(), m.end() - 1, m.group(2), shortName);
            }
        }
        uses.sort((a, b) -> a.line - b.line);
    }

    private ModelInfo model(String shortName) {
        ModelInfo mi = models.get(shortName);
        if (mi == null && imports.containsKey(shortName)) {
            mi = models.get(imports.get(shortName).replaceFirst("^.*\\\\", ""));
        }
        return mi;
    }

    /** One call of a chain: its name, the offset of its '(' and its arguments. */
    private static final class Call {
        final String name;
        final List<String> args;

        Call(String name, List<String> args) {
            this.name = name;
            this.args = args;
        }
    }

    private void chain(int start, int open, String first, String model) {
        List<Call> calls = new ArrayList<>();
        calls.add(new Call(first, PhpSource.args(code, open)));
        int close = PhpSource.matching(code, open);
        int at = close + 1;
        Pattern next = Pattern.compile("\\G\\s*->\\s*(\\w+)\\s*\\(");
        while (close > 0 && at < code.length()) {
            Matcher n = next.matcher(code);
            if (!n.find(at)) {
                break;
            }
            int o = n.end() - 1;
            calls.add(new Call(n.group(1), PhpSource.args(code, o)));
            close = PhpSource.matching(code, o);
            at = close + 1;
        }
        Use u = new Use(file, PhpSource.lineOf(raw, start));
        int eol = raw.indexOf('\n', start);
        u.snippet = raw.substring(start, eol < 0 ? raw.length() : eol).strip();
        if (u.snippet.length() > 140) {
            u.snippet = u.snippet.substring(0, 140) + " ...";
        }
        String table = null;
        if (model != null) {
            ModelInfo mi = model(model);
            u.kind = "model " + model;
            u.connection = mi.connection;
            table = mi.table;
            u.tables.put(table, "");
        }
        boolean rawDone = false;
        for (int k = 0; k < calls.size(); k++) {
            Call c = calls.get(k);
            String name = c.name.toLowerCase(Locale.ROOT);
            List<String> a = c.args;
            String a0 = a.isEmpty() ? "" : a.get(0);
            if (model == null && k <= 1 && name.equals("connection")) {
                String v = value(a0);
                u.connection = v == null || v.contains(UNKNOWN) ? null : v;
                continue;
            }
            if (model == null && table == null && (name.equals("table") || name.equals("from"))) {
                table = tableArg(u, a0);
                continue;
            }
            if (model == null && table == null && !rawDone && Set.of("select", "selectone", "scalar", "insert", "update",
                    "delete", "statement", "unprepared", "affectingstatement", "cursor").contains(name)) {
                String sql = value(a0);
                u.kind = "raw SQL";
                rawDone = true;
                if (sql == null) {
                    u.dynamic = true;
                } else {
                    Sql.read(sql, u);
                }
                continue;
            }
            builderCall(u, name, a);
        }
        if (u.tables.isEmpty() && !u.kind.equals("raw SQL")) {
            return; // DB::raw(), DB::beginTransaction() and others: no table
        }
        uses.add(u);
    }

    private String tableArg(Use u, String arg) {
        String v = value(arg);
        if (v == null || v.contains(UNKNOWN)) {
            u.dynamic = true;
            u.tables.put("?", "");
            return "?";
        }
        String[] parts = v.strip().split("(?i)\\s+as\\s+|\\s+");
        String t = parts[0];
        u.tables.put(t, parts.length > 1 ? parts[parts.length - 1] : "");
        return t;
    }

    private static final Set<String> FILTERS = Set.of("where", "orwhere", "wherein", "wherenotin", "orwherein", "orwherenotin",
            "wherenull", "wherenotnull", "orwherenull", "orwherenotnull", "wherebetween", "wherenotbetween", "wheredate",
            "wheremonth", "whereyear", "whereday", "wheretime", "wherelike", "orwherelike", "firstwhere", "having");
    private static final Set<String> ONE_COL = Set.of("orderby", "orderbydesc", "latest", "oldest", "value", "sum", "avg",
            "min", "max", "increment", "decrement", "pluck");

    private void builderCall(Use u, String name, List<String> a) {
        String a0 = a.isEmpty() ? "" : a.get(0);
        if (FILTERS.contains(name)) {
            List<String[]> arr = PhpSource.arrayEntries(a0);
            if (arr != null) {
                for (String[] e : arr) {
                    String col = value(e[0]);
                    if (!e[0].isEmpty() && col != null) {
                        column(u, col, "filter");
                        literal(u, col, e[1], "filter");
                    }
                }
                return;
            }
            String col = value(a0);
            if (col != null && !a0.contains("function") && !a0.contains("fn")) {
                column(u, col, "filter");
                if (a.size() == 2) {
                    literal(u, col, a.get(1), "filter");
                } else if (a.size() >= 3 && "=".equals(value(a.get(1)))) {
                    literal(u, col, a.get(2), "filter");
                }
            }
            return;
        }
        if (name.equals("wherecolumn") || name.equals("orwherecolumn")) {
            for (int i = 0; i < a.size(); i += a.size() == 3 ? 2 : 1) {
                String col = value(a.get(i));
                if (col != null && !col.matches("[=<>!]+")) {
                    column(u, col, "filter");
                }
            }
            return;
        }
        if (ONE_COL.contains(name)) {
            if (!a0.isEmpty()) {
                String col = value(a0);
                if (col != null) {
                    column(u, col, name.startsWith("order") || name.equals("latest") || name.equals("oldest") ? "order"
                            : "select");
                }
            }
            if (name.equals("pluck") && a.size() > 1 && value(a.get(1)) != null) {
                column(u, value(a.get(1)), "select");
            }
            if (name.equals("increment") || name.equals("decrement")) {
                u.write = true;
            }
            return;
        }
        if (name.equals("groupby") || name.equals("select") || name.equals("addselect") || name.equals("get")
                || name.equals("first") || name.equals("paginate")) {
            List<String> list = new ArrayList<>(a);
            if (name.equals("paginate") || name.equals("first") || name.equals("get")) {
                list = name.equals("paginate") && a.size() > 1 ? List.of(a.get(1)) : name.equals("paginate") ? List.of() : a;
            }
            for (String x : list) {
                List<String[]> arr = PhpSource.arrayEntries(x);
                if (arr != null) {
                    for (String[] e : arr) {
                        selectItem(u, e[1], name.equals("groupby") ? "group" : "select");
                    }
                } else {
                    selectItem(u, x, name.equals("groupby") ? "group" : "select");
                }
            }
            return;
        }
        if (name.equals("join") || name.equals("leftjoin") || name.equals("rightjoin") || name.equals("crossjoin")
                || name.equals("joinsub") || name.equals("leftjoinsub")) {
            if (!name.endsWith("sub")) {
                tableArg(u, a0);
            }
            for (int i = 1; i < a.size(); i++) {
                String col = value(a.get(i));
                if (col != null && col.contains(".") && !a.get(i).contains("function")) {
                    column(u, col, "join");
                }
            }
            return;
        }
        if (Set.of("update", "insert", "insertgetid", "insertorignore", "create", "forcecreate", "make", "fill",
                "updateorinsert", "updateorcreate", "firstorcreate", "firstornew", "upsert").contains(name)) {
            boolean writes = !name.equals("make") && !name.equals("fill") && !name.equals("firstornew");
            u.write |= writes;
            for (int i = 0; i < a.size() && i < 2; i++) {
                List<String[]> arr = PhpSource.arrayEntries(a.get(i));
                if (arr == null) {
                    continue;
                }
                if (!arr.isEmpty() && arr.get(0)[0].isEmpty() && PhpSource.arrayEntries(arr.get(0)[1]) != null) {
                    arr = PhpSource.arrayEntries(arr.get(0)[1]); // a list of rows: the first row
                }
                String how = name.startsWith("insert") || name.equals("create") || name.equals("forcecreate") ? "insert" : "set";
                boolean firstIsFilter = i == 0 && a.size() > 1 && (name.equals("updateorinsert") || name.equals("updateorcreate")
                        || name.equals("firstorcreate") || name.equals("firstornew"));
                if (name.equals("upsert") && i == 1) {
                    break;
                }
                for (String[] e : arr) {
                    String col = e[0].isEmpty() ? null : value(e[0]);
                    if (col != null && !col.contains(UNKNOWN)) {
                        column(u, col, firstIsFilter ? "filter" : how);
                        literal(u, col, e[1], firstIsFilter ? "filter" : "set");
                    } else if (col != null) {
                        u.dynamic = true;
                    }
                }
            }
            return;
        }
        if (name.equals("delete") || name.equals("truncate") || name.equals("destroy") || name.equals("forcedelete")) {
            u.write = true;
            u.delete = true;
        }
    }

    private void selectItem(Use u, String item, String how) {
        String v = value(item);
        if (v == null || item.contains("DB::raw") || item.contains("raw(")) {
            return;
        }
        String col = v.strip().split("(?i)\\s+as\\s+")[0].strip();
        if (col.matches("[\\w.\\[\\]\"`]+") && !col.endsWith("*")) {
            column(u, col, how);
        }
    }

    private void column(Use u, String col, String how) {
        if (col == null) {
            return;
        }
        if (col.contains(UNKNOWN)) {
            u.dynamic = true;
            return;
        }
        String c = col.strip().split("(?i)\\s+as\\s+")[0].strip().replaceAll("[\\[\\]\"`]", "");
        if (c.isEmpty() || c.equals("*") || c.endsWith(".*") || !c.matches("[\\w.$#@]+") || c.matches("\\d+")) {
            return;
        }
        if (c.contains("->")) {
            c = c.substring(0, c.indexOf("->")); // a JSON path: the column is before it
        }
        int dot = c.lastIndexOf('.');
        u.columns.add(new Col(dot < 0 ? "" : c.substring(0, dot), dot < 0 ? c : c.substring(dot + 1), how));
    }

    private void literal(Use u, String col, String expr, String how) {
        String v = value(expr);
        if (v != null && !v.contains(UNKNOWN) && expr.strip().matches("(?s)(['\"].*['\"]|\\$this\\s*->\\s*\\w+|(?:self|static)::\\w+"
                + "|[A-Z]\\w*::[A-Z_]+)")) {
            String c = col.contains(".") ? col.substring(col.lastIndexOf('.') + 1) : col;
            u.values.add(new Value(c, v, how));
        }
    }

    /** The string value of a PHP expression; parts made at run time hold the UNKNOWN mark. */
    private String value(String expr) {
        if (expr == null || expr.isBlank()) {
            return null;
        }
        String e = expr.strip();
        if (e.matches("(?s)(?:function|fn)\\b.*") || e.startsWith("[") || e.matches("(?s)array\\s*\\(.*")) {
            return null;
        }
        if (e.matches("\\$this\\s*->\\s*\\w+") || e.matches("(?:self|static)::\\w+")) {
            String v = strings.get(e.replaceFirst("^\\$this\\s*->\\s*", ""));
            return v == null ? UNKNOWN : v;
        }
        String v = PhpSource.value(e, strings, UNKNOWN);
        if (v == null) {
            return e.matches("\\$[\\w>\\-\\[\\]'\"]+|\\w+\\(.*\\)") ? UNKNOWN : null;
        }
        return v;
    }

    // ---------------------------------------------------------------- raw SQL

    /** A small reader of SQL: tables (FROM, JOIN, UPDATE, INTO), aliases, and columns where they are clear. */
    static final class Sql {
        private Sql() {
        }

        private static final String NAME = "(?:\\[[^\\]]+\\]|\"[^\"]+\"|`[^`]+`|[\\w$#@\\u0001]+)";
        private static final Pattern TABLE = Pattern.compile("(?i)\\b(FROM|JOIN|UPDATE|INTO)\\s+(" + NAME + "(?:\\s*\\.\\s*" + NAME
                + "){0,2})(\\s*\\()?(?:\\s+(?:AS\\s+)?([A-Za-z_]\\w*))?");
        private static final Set<String> KEYWORDS = Set.of("where", "set", "inner", "left", "right", "full", "outer", "cross",
                "join", "on", "group", "order", "with", "union", "values", "select", "limit", "having", "output", "as", "from",
                "and", "or", "not", "null", "is", "in", "like", "between", "case", "when", "then", "else", "end", "top",
                "distinct", "into", "update", "delete", "insert", "exists", "by", "asc", "desc", "nolock", "offset", "fetch",
                "next", "rows", "only", "returning", "using", "apply", "pivot", "unpivot", "except", "intersect", "all", "any",
                "some", "default", "true", "false", "count", "sum", "min", "max", "avg", "cast", "convert", "coalesce",
                "isnull", "ifnull", "nullif", "getdate", "now", "current_timestamp", "lower", "upper", "trim", "ltrim",
                "rtrim", "len", "length", "substring", "concat", "date", "year", "month", "day", "replace", "round", "abs",
                "datediff", "dateadd", "format", "if", "iif", "over", "partition", "row_number", "rank", "dense_rank",
                "collate", "escape", "interval", "ilike", "regexp", "binary", "unique", "primary", "key", "table", "view",
                "index", "procedure", "exec", "execute", "declare", "begin", "commit", "rollback", "transaction", "go",
                "merge", "matched", "target", "source", "lateral", "recursive", "ignore", "replace_into", "duplicate",
                "dbo", "sys");

        static void read(String sqlIn, Use u) {
            String sql = sqlIn.replace('\u0001', '?');
            Map<String, String> literals = new HashMap<>();
            // string literals out of the way (kept for the values), so their words are not read as names
            StringBuilder b = new StringBuilder();
            Matcher lit = Pattern.compile("'((?:[^']|'')*)'").matcher(sql);
            int n = 0;
            while (lit.find()) {
                String key = "__lit" + (n++) + "__";
                literals.put(key, lit.group(1).replace("''", "'"));
                lit.appendReplacement(b, key);
            }
            lit.appendTail(b);
            String s = b.toString().replaceAll("--[^\\n]*", " ").replaceAll("(?s)/\\*.*?\\*/", " ");
            List<String> ctes = new ArrayList<>();
            Matcher cte = Pattern.compile("(?i)(?:\\bWITH|,)\\s*([A-Za-z_]\\w*)\\s*(?:\\([^)]*\\))?\\s+AS\\s*\\(").matcher(s);
            while (cte.find()) {
                ctes.add(cte.group(1).toLowerCase(Locale.ROOT));
            }
            String head = s.strip().toLowerCase(Locale.ROOT);
            u.write |= head.startsWith("update") || head.startsWith("insert") || head.startsWith("delete")
                    || head.startsWith("merge") || head.startsWith("truncate");
            u.delete |= head.startsWith("delete") || head.startsWith("truncate");
            u.complex |= Pattern.compile("(?i)\\b(?:FROM|JOIN)\\s*\\(|\\bUNION\\b|\\bAPPLY\\b").matcher(s).find()
                    || Pattern.compile("(?i)\\bFROM\\s+" + NAME + "(?:\\s*\\.\\s*" + NAME + "){0,2}(?:\\s+(?:AS\\s+)?\\w+)?\\s*,")
                    .matcher(s).find();
            Matcher t = TABLE.matcher(s);
            List<int[]> nameSpans = new ArrayList<>();
            while (t.find()) {
                String kw = t.group(1).toUpperCase(Locale.ROOT);
                String name = t.group(2).replaceAll("[\\[\\]\"`\\s]", "");
                if (t.group(3) != null && !kw.equals("INTO")) {
                    continue; // a function (FROM dbo.fn(...))
                }
                nameSpans.add(new int[] {t.start(2), t.end(2)});
                if (name.startsWith("#") || name.startsWith("@") || ctes.contains(name.toLowerCase(Locale.ROOT))
                        || KEYWORDS.contains(name.toLowerCase(Locale.ROOT)) && !name.contains(".")) {
                    continue;
                }
                if (kw.equals("UPDATE") && u.tableOf(name) != null) {
                    continue;
                }
                String alias = t.group(4) == null || t.group(3) != null || KEYWORDS.contains(t.group(4).toLowerCase(Locale.ROOT))
                        ? "" : t.group(4);
                if (name.contains("?")) {
                    u.dynamic = true;
                }
                u.tables.putIfAbsent(name, alias);
            }
            // an UPDATE of an alias defined in its FROM (SQL Server): the alias is not a table
            List<String> known = u.knownTables();
            if (known.isEmpty()) {
                return;
            }
            // UPDATE t SET a = .., b = ..
            Matcher set = Pattern.compile("(?is)\\bSET\\s+(.*?)(?:\\bWHERE\\b|\\bFROM\\b|\\bOUTPUT\\b|$)").matcher(s);
            if (head.startsWith("update") && set.find()) {
                for (String part : splitTop(set.group(1))) {
                    Matcher a = Pattern.compile("^\\s*(" + NAME + "(?:\\s*\\.\\s*" + NAME + ")?)\\s*=\\s*(.*)$", Pattern.DOTALL)
                            .matcher(part);
                    if (a.find()) {
                        String col = a.group(1).replaceAll("[\\[\\]\"`\\s]", "");
                        add(u, col, "set");
                        String v = a.group(2).strip();
                        if (literals.containsKey(v)) {
                            u.values.add(new Value(last(col), literals.get(v), "set"));
                        }
                    }
                }
            }
            // INSERT INTO t (a, b)
            Matcher ins = Pattern.compile("(?is)\\bINSERT\\s+INTO\\s+" + NAME + "(?:\\s*\\.\\s*" + NAME + "){0,2}\\s*\\(([^)]*)\\)")
                    .matcher(s);
            if (ins.find()) {
                for (String col : ins.group(1).split(",")) {
                    add(u, col.replaceAll("[\\[\\]\"`\\s]", ""), "insert");
                }
            }
            // qualified names: alias.column
            Matcher q = Pattern.compile("(?<![\\w.@:$])(" + NAME + ")\\s*\\.\\s*(" + NAME + ")(?![\\w.(])").matcher(s);
            while (q.find()) {
                int at = q.start();
                if (nameSpans.stream().anyMatch(sp -> at >= sp[0] && at < sp[1])) {
                    continue;
                }
                String qual = q.group(1).replaceAll("[\\[\\]\"`]", "");
                String col = q.group(2).replaceAll("[\\[\\]\"`]", "");
                if (u.tableOf(qual) != null && !col.equals("*") && !col.startsWith("__lit")) {
                    u.columns.add(new Col(qual, col, "filter"));
                }
            }
            if (known.size() != 1 || u.tables.size() != 1 || u.complex) {
                return; // unqualified names in a join could belong to any table: not checked
            }
            // WHERE a = .., b IN (..), c IS NULL (one table only)
            Matcher w = Pattern.compile("(?is)\\bWHERE\\b(.*?)(?:\\bGROUP\\s+BY\\b|\\bORDER\\s+BY\\b|\\bHAVING\\b|\\bUNION\\b|$)")
                    .matcher(s);
            if (w.find()) {
                Matcher c = Pattern.compile("(?i)(?<![\\w.@:$#])(" + NAME + ")\\s*(=|<>|!=|<=|>=|<|>|\\bNOT\\s+LIKE\\b|\\bLIKE\\b"
                        + "|\\bNOT\\s+IN\\s*\\(|\\bIN\\s*\\(|\\bIS\\s+(?:NOT\\s+)?NULL\\b|\\bBETWEEN\\b)\\s*(__lit\\d+__)?").matcher(w.group(1));
                while (c.find()) {
                    String col = c.group(1).replaceAll("[\\[\\]\"`]", "");
                    if (add(u, col, "filter") && c.group(3) != null && c.group(2).equals("=")) {
                        u.values.add(new Value(col, literals.get(c.group(3)), "filter"));
                    }
                }
            }
            // SELECT a, b AS x FROM t (one table only)
            Matcher sel = Pattern.compile("(?is)^\\s*SELECT\\s+(?:DISTINCT\\s+)?(?:TOP\\s*\\(?\\s*\\d+\\s*\\)?\\s+)?(.*?)\\bFROM\\b")
                    .matcher(s);
            if (sel.find()) {
                for (String item : splitTop(sel.group(1))) {
                    Matcher one = Pattern.compile("(?i)^\\s*(" + NAME + ")(?:\\s+(?:AS\\s+)?\\w+)?\\s*$").matcher(item);
                    if (one.find()) {
                        add(u, one.group(1).replaceAll("[\\[\\]\"`]", ""), "select");
                    }
                }
            }
        }

        private static boolean add(Use u, String col, String how) {
            String c = col.strip();
            if (c.isEmpty() || c.equals("*") || c.contains("?") || c.startsWith("__lit") || c.matches("\\d+")
                    || c.startsWith("@") || c.startsWith(":") || KEYWORDS.contains(c.toLowerCase(Locale.ROOT))) {
                return false;
            }
            int dot = c.lastIndexOf('.');
            u.columns.add(new Col(dot < 0 ? "" : c.substring(0, dot), dot < 0 ? c : c.substring(dot + 1), how));
            return true;
        }

        static List<String> splitTop(String s) {
            List<String> out = new ArrayList<>();
            int depth = 0;
            int from = 0;
            for (int i = 0; i < s.length(); i++) {
                char c = s.charAt(i);
                if (c == '(') {
                    depth++;
                } else if (c == ')') {
                    depth--;
                } else if (c == ',' && depth == 0) {
                    out.add(s.substring(from, i));
                    from = i + 1;
                }
            }
            out.add(s.substring(from));
            return out;
        }
    }
}
