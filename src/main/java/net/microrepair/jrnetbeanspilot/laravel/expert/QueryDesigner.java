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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.microrepair.jrnetbeanspilot.laravel.Json;

/**
 * 0.18.0: the visual Query builder: a query (a table or model, joins, columns with sums and counts, filters with
 * parameters, groups, order, limit) written as a class of app/Queries with query() and get(). The design is kept in
 * the class (the "@jrpilot-query" line), so the builder opens it again. Optionally a JSON / CSV page per query.
 */
public final class QueryDesigner extends AppKit {

    public static final String DIR = "app/Queries";
    public static final String TAG = "@jrpilot-query ";
    public static final List<String> AGGREGATES = List.of("", "count", "count distinct", "sum", "avg", "min", "max");
    public static final List<String> OPS = List.of("=", "!=", "<", "<=", ">", ">=", "contains", "starts with", "ends with", "in",
            "between", "is empty", "is not empty");

    public static final class Join {
        public String type = "left";
        public String table = "";
        /** "table.column" of a table before it. */
        public String left = "";
        /** "table.column" of the joined table. */
        public String right = "";
    }

    public static final class Col {
        /** "table.column", or "*" (with count). */
        public String expr = "";
        public String agg = "";
        public String alias = "";

        public Col() {
        }

        public Col(String expr, String agg, String alias) {
            this.expr = expr;
            this.agg = agg;
            this.alias = alias;
        }

        /** The name the column has in the rows. */
        public String name() {
            if (!alias.isBlank()) {
                return alias.strip();
            }
            if (!agg.isEmpty()) {
                String base = expr.equals("*") ? "rows" : expr.substring(expr.indexOf('.') + 1);
                return agg.replace(' ', '_') + (expr.equals("*") ? "" : "_" + base);
            }
            return expr.substring(expr.indexOf('.') + 1);
        }
    }

    public static final class Filter {
        public String expr = "";
        public String op = "=";
        /** The value written in the query (when no parameter). in: a, b, c; between: a, b. */
        public String value = "";
        /** A parameter name: the value comes from query($params); left out, the filter is not applied. */
        public String param = "";
    }

    public static final class Order {
        /** "table.column" or the name of a column of the result. */
        public String expr = "";
        public boolean desc;
    }

    public static final class Spec {
        public String name = "";
        public String description = "";
        public String table = "";
        /** Start from the model (its scopes, such as ownership, apply); false = DB::table(). */
        public boolean useModel = true;
        public final List<Join> joins = new ArrayList<>();
        public final List<Col> cols = new ArrayList<>();
        public final List<Filter> filters = new ArrayList<>();
        public final List<Order> orders = new ArrayList<>();
        public int limit = 0;
        public boolean distinct;
        /** A JSON / CSV page for the query (/queries/{name}). */
        public boolean page = true;
    }

    private final Spec s;
    private final AppData data;
    public boolean tests = true;
    /** Make the class again even when it was changed outside its keep blocks. */
    public boolean force;

    public QueryDesigner(LaravelProfile p, AppData data, Spec s) {
        super(p);
        this.s = s;
        this.data = data;
    }

    public String file() {
        return DIR + "/" + s.name + ".php";
    }

    public static String slug(String name) {
        return name.replaceAll("(?<=[a-z0-9])(?=[A-Z])", "-").replaceAll("[^A-Za-z0-9]+", "-").toLowerCase(Locale.ROOT).replaceAll("^-|-$", "");
    }

    private AppData.Source base() {
        return data.sources.get(s.table);
    }

    private boolean model() {
        AppData.Source b = base();
        return s.useModel && b != null && !b.model.isEmpty();
    }

    // ---------------------------------------------------------------- checks

    private static final String IDENT = "[A-Za-z_]\\w*";
    private static final String COLUMN = IDENT + "\\." + IDENT;

    public String problem() {
        if (!s.name.matches("[A-Z]\\w*")) {
            return "The query's name must be a class name, such as SalesPerCustomer.";
        }
        if (s.table.isBlank() || !s.table.matches(IDENT)) {
            return "Choose the table the query starts from.";
        }
        Set<String> tables = new LinkedHashSet<>(List.of(s.table.toLowerCase(Locale.ROOT)));
        for (Join j : s.joins) {
            if (!j.table.matches(IDENT)) {
                return "Every join needs a table.";
            }
            if (!j.left.matches(COLUMN) || !j.right.matches(COLUMN)) {
                return "The join of " + j.table + " needs its two columns (table.column = table.column).";
            }
            if (!tables.contains(table(j.left)) && !table(j.left).equals(j.table.toLowerCase(Locale.ROOT))) {
                return "The join of " + j.table + ": " + j.left + " is not of a table before it.";
            }
            tables.add(j.table.toLowerCase(Locale.ROOT));
        }
        if (s.cols.isEmpty()) {
            return "Choose at least one column.";
        }
        Set<String> names = new LinkedHashSet<>();
        for (Col c : s.cols) {
            if (!(c.expr.equals("*") && c.agg.startsWith("count")) && !c.expr.matches(COLUMN)) {
                return "\"" + c.expr + "\" is not a column (table.column; * only with count).";
            }
            if (!c.expr.equals("*") && !tables.contains(table(c.expr))) {
                return c.expr + ": its table is not in the query (add a join).";
            }
            if (!AGGREGATES.contains(c.agg)) {
                return "Unknown sum or count: " + c.agg;
            }
            if (!c.alias.isBlank() && !c.alias.strip().matches(IDENT)) {
                return "\"" + c.alias + "\" cannot name a column (letters, digits and _).";
            }
            if (!names.add(c.name().toLowerCase(Locale.ROOT))) {
                return "Two columns are named " + c.name() + ": give one another name.";
            }
        }
        Set<String> params = new LinkedHashSet<>();
        for (Filter f : s.filters) {
            if (!f.expr.matches(COLUMN) || !tables.contains(table(f.expr))) {
                return "Filter \"" + f.expr + "\": choose a column of the query.";
            }
            if (!OPS.contains(f.op)) {
                return "Unknown comparison: " + f.op;
            }
            if (!f.param.isBlank()) {
                if (!f.param.strip().matches(IDENT)) {
                    return "\"" + f.param + "\" cannot name a parameter (letters, digits and _).";
                }
                if (f.op.equals("between") && !params.add(f.param.strip())) {
                    return "between with a parameter: use two filters (>= and <=), one parameter each.";
                }
                params.add(f.param.strip());
            } else if (f.op.equals("between") && f.value.split(",").length != 2) {
                return "between needs two values: from, to.";
            }
        }
        for (Order o : s.orders) {
            if (!o.expr.matches(COLUMN) && !names.contains(o.expr.toLowerCase(Locale.ROOT))) {
                return "Order by \"" + o.expr + "\": choose a column of the query or of the result.";
            }
        }
        if (s.limit < 0) {
            return "The limit cannot be below 0.";
        }
        return "";
    }

    private static String table(String expr) {
        return expr.substring(0, expr.indexOf('.')).toLowerCase(Locale.ROOT);
    }

    // ---------------------------------------------------------------- the class

    /** The joins of the foreign keys between the tables (for "Add the joins"): base first, one per table. */
    public static List<Join> suggestJoins(AppData data, String table, List<Join> have) {
        List<Join> out = new ArrayList<>();
        Set<String> in = new LinkedHashSet<>(List.of(table.toLowerCase(Locale.ROOT)));
        have.forEach(j -> in.add(j.table.toLowerCase(Locale.ROOT)));
        AppData.Source b = data.sources.get(table);
        if (b == null) {
            return out;
        }
        for (AppData.Col c : b.cols) {
            if (c.foreign() && !c.references.isEmpty() && data.sources.containsKey(c.references) && in.add(c.references.toLowerCase(Locale.ROOT))) {
                Join j = new Join();
                j.table = c.references;
                j.left = table + "." + c.name;
                j.right = c.references + "." + c.refColumn;
                out.add(j);
            }
        }
        return out;
    }

    /** The PHP of query(): the builder chain. */
    String chain(Map<String, String> paramDocs) {
        StringBuilder b = new StringBuilder();
        AppData.Source base = base();
        b.append(model() ? base.model + "::query()" : "DB::table(" + q(s.table) + ")");
        String ind = "\n            ";
        for (Join j : s.joins) {
            String m = j.type.equals("inner") ? "join" : j.type.equals("right") ? "rightJoin" : "leftJoin";
            b.append(ind).append("->").append(m).append("(").append(q(j.table)).append(", ").append(q(j.left)).append(", '=', ").append(q(j.right)).append(")");
        }
        boolean grouped = s.cols.stream().anyMatch(c -> !c.agg.isEmpty());
        List<String> sel = new ArrayList<>();
        for (Col c : s.cols) {
            String alias = c.alias.isBlank() ? (c.agg.isEmpty() ? "" : c.name()) : c.alias.strip();
            if (c.agg.isEmpty()) {
                sel.add(q(c.expr + (alias.isEmpty() || alias.equals(c.expr.substring(c.expr.indexOf('.') + 1)) && !dup(c) ? "" : " as " + alias)));
            } else {
                String fn = c.agg.equals("count distinct") ? "count(distinct " + c.expr + ")" : c.agg + "(" + c.expr + ")";
                sel.add("DB::raw(" + q(fn + " as " + alias) + ")");
            }
        }
        b.append(ind).append("->select([").append(String.join(", ", sel)).append("])");
        if (s.distinct) {
            b.append(ind).append("->distinct()");
        }
        for (Filter f : s.filters) {
            b.append(ind).append(filter(f, paramDocs));
        }
        if (grouped) {
            List<String> g = new ArrayList<>();
            for (Col c : s.cols) {
                if (c.agg.isEmpty()) {
                    g.add(q(c.expr));
                }
            }
            if (!g.isEmpty()) {
                b.append(ind).append("->groupBy([").append(String.join(", ", g)).append("])");
            }
        }
        for (Order o : s.orders) {
            b.append(ind).append(o.desc ? "->orderByDesc(" : "->orderBy(").append(q(o.expr)).append(")");
        }
        if (s.limit > 0) {
            b.append(ind).append("->limit(").append(s.limit).append(")");
        }
        return b.toString();
    }

    /** True when two plain columns of different tables have the same name (the second one needs "as"). */
    private boolean dup(Col c) {
        String n = c.expr.substring(c.expr.indexOf('.') + 1);
        for (Col o : s.cols) {
            if (o == c) {
                return false;
            }
            if (o.agg.isEmpty() && o.name().equalsIgnoreCase(n)) {
                return true;
            }
        }
        return false;
    }

    private String filter(Filter f, Map<String, String> paramDocs) {
        String col = q(f.expr);
        if (f.op.equals("is empty")) {
            return "->whereNull(" + col + ")";
        }
        if (f.op.equals("is not empty")) {
            return "->whereNotNull(" + col + ")";
        }
        String p = f.param.strip();
        String v;
        if (!p.isEmpty()) {
            paramDocs.put(p, f.expr + " " + f.op);
            v = "$params[" + q(p) + "]";
        } else {
            v = null;
        }
        String w;
        switch (f.op) {
            case "contains":
            case "starts with":
            case "ends with": {
                String pre = f.op.equals("starts with") ? "" : "%";
                String post = f.op.equals("ends with") ? "" : "%";
                String val = v != null ? (pre.isEmpty() ? "" : "'" + pre + "'.") + "static::like(" + v + ")" + (post.isEmpty() ? "" : ".'" + post + "'")
                        : q(pre + likeLiteral(f.value) + post);
                w = "->where(" + col + ", 'like', " + val + ")";
                break;
            }
            case "in":
                w = "->whereIn(" + col + ", " + (v != null ? "static::list(" + v + ")" : list(f.value)) + ")";
                break;
            case "between":
                w = "->whereBetween(" + col + ", " + (v != null ? "array_slice(static::list(" + v + "), 0, 2)" : list(f.value)) + ")";
                break;
            default:
                w = "->where(" + col + ", " + q(f.op) + ", " + (v != null ? v : literal(f.value)) + ")";
        }
        if (v == null) {
            return w;
        }
        return "->when(static::given($params, " + q(p) + "), fn ($q) => $q" + w + ")";
    }

    private static String likeLiteral(String v) {
        return v.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
    }

    private static String literal(String v) {
        String t = v.strip();
        if (t.matches("-?\\d{1,15}(\\.\\d+)?")) {
            return t;
        }
        if (t.equalsIgnoreCase("true") || t.equalsIgnoreCase("false")) {
            return t.toLowerCase(Locale.ROOT);
        }
        if (t.equalsIgnoreCase("now") || t.equalsIgnoreCase("today")) {
            return "now()" + (t.equalsIgnoreCase("today") ? "->startOfDay()" : "");
        }
        return q(v);
    }

    private static String list(String v) {
        List<String> out = new ArrayList<>();
        for (String x : v.split(",")) {
            if (!x.isBlank()) {
                out.add(literal(x.strip()));
            }
        }
        return "[" + String.join(", ", out) + "]";
    }

    /** The class of app/Queries ({@code name}: its class name; the preview uses another one). */
    public String php(String name, String namespace) {
        Map<String, String> params = new LinkedHashMap<>();
        String chain = chain(params);
        boolean m = model();
        AppData.Source base = base();
        StringBuilder b = new StringBuilder("<?php\n\nnamespace ").append(namespace).append(";\n\n");
        List<String> uses = new ArrayList<>();
        if (m) {
            uses.add("App\\Models\\" + base.model.replace('/', '\\'));
            uses.add("Illuminate\\Database\\Eloquent\\Builder");
        } else {
            uses.add("Illuminate\\Database\\Query\\Builder");
        }
        uses.add("Illuminate\\Support\\Collection");
        uses.add("Illuminate\\Support\\Facades\\DB");
        uses.sort(String::compareToIgnoreCase);
        for (String u : uses) {
            b.append("use ").append(u).append(";\n");
        }
        b.append("// @jrpilot-keep uses begin\n// @jrpilot-keep uses end\n\n");
        b.append("/**\n * ").append(s.description.isBlank() ? s.name.replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ") : s.description.strip().replace("*/", "* /"))
                .append("\n *\n * Made by JR NetBeans Pilot's Query builder: open it there to change it (what is inside the @jrpilot-keep blocks\n")
                .append(" * is kept). ").append(m ? "It starts from the " + base.model + " model, so its scopes (such as record ownership) apply.\n"
                        : "It reads the table directly (DB::table): model scopes do not apply.\n");
        if (!params.isEmpty()) {
            b.append(" *\n * Parameters (a parameter left out or empty is not applied):\n");
            params.forEach((k, v) -> b.append(" *   ").append(k).append(": ").append(v).append("\n"));
        }
        b.append(" *\n * ").append(TAG).append(Json.write(spec()).replace("*/", "*\\/")).append("\n */\n");
        b.append("final class ").append(name).append("\n{\n");
        b.append("    /** The parameters: name => what it filters. */\n    public const PARAMS = [");
        List<String> pd = new ArrayList<>();
        params.forEach((k, v) -> pd.add(q(k) + " => " + q(v)));
        b.append(String.join(", ", pd)).append("];\n\n");
        b.append("    /** The query (with the parameters given): add ->paginate(), ->first() or more where it is used. */\n");
        b.append("    public static function query(array $params = []): Builder\n    {\n        return ").append(chain).append(";\n    }\n\n");
        b.append("    /** The rows (plain values: the model's casts and appended fields are not applied). */\n");
        b.append("    public static function get(array $params = []): Collection\n    {\n        return static::query($params)")
                .append(m ? "->toBase()" : "").append("->get();\n    }\n");
        if (!params.isEmpty()) {
            b.append("\n    private static function given(array $params, string $name): bool\n    {\n")
                    .append("        return isset($params[$name]) && $params[$name] !== '' && $params[$name] !== [];\n    }\n");
            if (chain.contains("static::list(")) {
                b.append("\n    /** a, b, c (or an array) as a list. */\n    private static function list($value): array\n    {\n")
                        .append("        return array_values(array_filter(array_map('trim', is_array($value) ? $value : explode(',', (string) $value)), fn ($v) => $v !== ''));\n    }\n");
            }
            if (chain.contains("static::like(")) {
                b.append("\n    /** The value with LIKE's own characters taken literally. */\n    private static function like($value): string\n    {\n")
                        .append("        return str_replace(['\\\\', '%', '_'], ['\\\\\\\\', '\\\\%', '\\\\_'], (string) $value);\n    }\n");
            }
        }
        b.append("\n    // @jrpilot-keep methods begin (your own functions: kept when the query is made again)\n    // @jrpilot-keep methods end\n}\n");
        return b.toString();
    }

    /** The query as the builder's chain (for the dialog's preview of the code). */
    public String code() {
        return php(s.name.isEmpty() ? "Query" : s.name, "App\\Queries");
    }

    // ---------------------------------------------------------------- the design kept in the class

    Map<String, Object> spec() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("v", 1);
        m.put("table", s.table);
        m.put("model", s.useModel);
        if (!s.description.isBlank()) {
            m.put("description", s.description.strip());
        }
        List<Object> js = new ArrayList<>();
        for (Join j : s.joins) {
            js.add(Json.obj("type", j.type, "table", j.table, "left", j.left, "right", j.right));
        }
        m.put("joins", js);
        List<Object> cs = new ArrayList<>();
        for (Col c : s.cols) {
            cs.add(Json.obj("expr", c.expr, "agg", c.agg, "alias", c.alias.strip()));
        }
        m.put("cols", cs);
        List<Object> fs = new ArrayList<>();
        for (Filter f : s.filters) {
            fs.add(Json.obj("expr", f.expr, "op", f.op, "value", f.value, "param", f.param.strip()));
        }
        m.put("filters", fs);
        List<Object> os = new ArrayList<>();
        for (Order o : s.orders) {
            os.add(Json.obj("expr", o.expr, "desc", o.desc));
        }
        m.put("orders", os);
        m.put("limit", s.limit);
        m.put("distinct", s.distinct);
        m.put("page", s.page);
        return m;
    }

    /** The design kept in a class of app/Queries; null when the file has none. */
    @SuppressWarnings("unchecked")
    public static Spec read(String name, String php) {
        Matcher t = Pattern.compile(Pattern.quote(TAG) + "(\\{.*\\})\\s*$", Pattern.MULTILINE).matcher(php == null ? "" : php);
        if (!t.find()) {
            return null;
        }
        Map<String, Object> m = Json.parseObjectOrNull(t.group(1));
        if (m == null) {
            return null;
        }
        Spec s = new Spec();
        s.name = name;
        s.table = Json.str(m, "table", "");
        s.useModel = Json.bool(m, "model", true);
        s.description = Json.str(m, "description", "");
        for (Object o : AppKit.list(m.get("joins"))) {
            Map<String, Object> x = (Map<String, Object>) o;
            Join j = new Join();
            j.type = Json.str(x, "type", "left");
            j.table = Json.str(x, "table", "");
            j.left = Json.str(x, "left", "");
            j.right = Json.str(x, "right", "");
            s.joins.add(j);
        }
        for (Object o : AppKit.list(m.get("cols"))) {
            Map<String, Object> x = (Map<String, Object>) o;
            s.cols.add(new Col(Json.str(x, "expr", ""), Json.str(x, "agg", ""), Json.str(x, "alias", "")));
        }
        for (Object o : AppKit.list(m.get("filters"))) {
            Map<String, Object> x = (Map<String, Object>) o;
            Filter f = new Filter();
            f.expr = Json.str(x, "expr", "");
            f.op = Json.str(x, "op", "=");
            f.value = Json.str(x, "value", "");
            f.param = Json.str(x, "param", "");
            s.filters.add(f);
        }
        for (Object o : AppKit.list(m.get("orders"))) {
            Map<String, Object> x = (Map<String, Object>) o;
            Order or = new Order();
            or.expr = Json.str(x, "expr", "");
            or.desc = Json.bool(x, "desc", false);
            s.orders.add(or);
        }
        s.limit = Json.num(m, "limit", 0);
        s.distinct = Json.bool(m, "distinct", false);
        s.page = Json.bool(m, "page", true);
        return s;
    }

    /** The queries of app/Queries made by the builder: class name -&gt; design. */
    public static Map<String, Spec> saved(Path root) {
        Map<String, Spec> out = new java.util.TreeMap<>();
        Path dir = root.resolve(DIR);
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (Stream<Path> files = Files.list(dir)) {
            for (Path f : (Iterable<Path>) files.sorted()::iterator) {
                String n = f.getFileName().toString();
                if (!n.endsWith(".php")) {
                    continue;
                }
                String cls = n.substring(0, n.length() - 4);
                Spec s = read(cls, Files.readString(f, StandardCharsets.UTF_8));
                if (s != null) {
                    out.put(cls, s);
                }
            }
        } catch (IOException ex) {
            // none
        }
        return out;
    }

    // ---------------------------------------------------------------- the preview

    public static final String MARK = "@@JRQUERY@@";

    /**
     * Runs the query as the builder writes it (the same class, under another name) with the project's connection,
     * in a transaction rolled back: its SQL and first rows ({sql, bindings, columns, rows, more, ms} or {error}).
     */
    public Map<String, Object> preview(String php, Map<String, String> params, int max, net.microrepair.jrnetbeanspilot.laravel.CommandRunner runner,
            int timeoutSeconds) throws IOException {
        if (!Files.isRegularFile(p.root.resolve("artisan")) || !Files.isRegularFile(p.root.resolve("vendor/autoload.php"))) {
            throw new IOException("The preview needs the app's packages (artisan and vendor/autoload.php: run composer install).");
        }
        String problem = problem();
        if (!problem.isEmpty()) {
            return Json.obj("error", problem);
        }
        String cls = "JrPreview" + Long.toHexString(System.nanoTime());
        Path code = Files.createTempFile("jrpilot-query-", ".php");
        Path args = Files.createTempFile("jrpilot-query-", ".json");
        Path script = Files.createTempFile("jrpilot-dbquery-", ".php");
        try (java.io.InputStream in = QueryDesigner.class.getResourceAsStream("/net/microrepair/jrnetbeanspilot/laravel/laravel/dbquery.php")) {
            if (in == null) {
                throw new IOException("dbquery.php is missing from the plugin");
            }
            Files.write(script, in.readAllBytes());
            Files.writeString(code, php(cls, "App\\Queries\\Preview"), StandardCharsets.UTF_8);
            Map<String, Object> pm = new LinkedHashMap<>(params);
            Files.writeString(args, Json.write(pm), StandardCharsets.UTF_8);
            String cmd = DbSchema.quoteArg(php == null || php.isBlank() ? "php" : php) + " " + DbSchema.quoteArg(script.toString()) + " "
                    + DbSchema.quoteArg(p.root.toString()) + " " + DbSchema.quoteArg(code.toString()) + " "
                    + DbSchema.quoteArg("App\\Queries\\Preview\\" + cls) + " " + DbSchema.quoteArg(args.toString()) + " " + max;
            net.microrepair.jrnetbeanspilot.laravel.CommandRunner.Result r = runner.run(cmd, p.root, timeoutSeconds, line -> {
            });
            String out = r.output.toString();
            int at = out.lastIndexOf(MARK);
            if (at < 0) {
                String tail = out.strip();
                return Json.obj("error", "The query could not be run" + (tail.isEmpty() ? " (PHP printed nothing; is php on the PATH?)"
                        : ": " + tail.substring(Math.max(0, tail.length() - 600))));
            }
            Map<String, Object> m = Json.parseObjectOrNull(out.substring(at + MARK.length()).strip());
            return m == null ? Json.obj("error", "The preview's answer could not be read.") : m;
        } finally {
            Files.deleteIfExists(code);
            Files.deleteIfExists(args);
            Files.deleteIfExists(script);
        }
    }

    // ---------------------------------------------------------------- generate

    public List<Change> generate() {
        String problem = problem();
        if (!problem.isEmpty()) {
            throw new IllegalArgumentException(problem);
        }
        if (!made(file(), php(s.name, "App\\Queries"), "The query " + s.name + " (query() and get())", force)) {
            return changes;
        }
        Map<String, Spec> all = saved(p.root);
        all.put(s.name, s);
        boolean pages = all.values().stream().anyMatch(x -> x.page);
        if (pages) {
            once("app/Http/Controllers/JrQueryController.php", "JrQueryController.php", "Answers the query pages: JSON, or CSV with ?format=csv");
            StringBuilder block = new StringBuilder();
            for (Map.Entry<String, Spec> e : all.entrySet()) {
                if (e.getValue().page) {
                    String sl = slug(e.getKey());
                    block.append("Route::get('/queries/").append(sl).append("', \\App\\Http\\Controllers\\JrQueryController::class)")
                            .append("->defaults('jrquery', \\App\\Queries\\").append(e.getKey()).append("::class)->name('jrquery.").append(sl).append("');\n");
                }
            }
            routeBlock("queries", block.toString(), "The query pages (JSON / CSV)");
            accessRule("jrquery.*", "jrquery." + slug(s.name), "queries/" + slug(s.name), "The query pages",
                    "The query pages (/queries/...) open only on a local machine until Routes & Access limits who opens them.");
        } else if (current("routes/web.php").contains("// @jrpilot-queries begin")) {
            routeBlock("queries", "", "No query has a page now");
        }
        if (tests && s.page) {
            made("tests/Feature/JrQuery" + s.name + "Test.php", test(), "A feature test of the query " + s.name, force);
        }
        if (model() && !s.joins.isEmpty() && s.cols.stream().anyMatch(c -> c.expr.equals("*") && c.agg.isEmpty())) {
            notes.add("A join with *: name the columns so two tables' id do not clash.");
        }
        return changes;
    }

    String test() {
        String sl = slug(s.name);
        return "<?php\n\nnamespace Tests\\Feature;\n\nuse App\\Queries\\" + s.name + ";\nuse Illuminate\\Foundation\\Testing\\RefreshDatabase;\nuse Tests\\TestCase;\n\n"
                + "/** The query " + s.name + " (made by JR NetBeans Pilot). */\nclass JrQuery" + s.name + "Test extends TestCase\n{\n    use RefreshDatabase;\n\n"
                + "    public function test_it_runs(): void\n    {\n        $this->assertIsIterable(" + s.name + "::get());\n    }\n\n"
                + "    public function test_its_page_answers_json_or_csv(): void\n    {\n"
                + "        config(['jraccess.pages' => array_merge((array) config('jraccess.pages', []), ['jrquery.*' => ['guest']])]);\n"
                + "        $this->app->detectEnvironment(fn () => 'local');\n"
                + "        $this->getJson(route('jrquery." + sl + "'))->assertOk()->assertJsonStructure(['data', 'params']);\n"
                + "        $this->get(route('jrquery." + sl + "', ['format' => 'csv']))->assertOk()->assertHeader('content-type', 'text/csv; charset=UTF-8');\n"
                + "    }\n\n    // @jrpilot-keep tests begin (your own tests: kept when the query is made again)\n    // @jrpilot-keep tests end\n}\n";
    }
}
