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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.microrepair.jrnetbeanspilot.laravel.builder.JsCode;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;

/**
 * 0.12.0: a new action button for a DataTables grid, in one step and in the style of the code that is there (no AI):
 * the button in the grid's action column (the server-side yajra closure), the JavaScript that answers its click
 * (next to the handler of a button of the same column), the route (next to the grid's data route) and the
 * controller method (after the grid's data method), with the role check on the server as well as on the button.
 * Three kinds: run an action on the server (set a column, delete the record, or a method to fill in), download a
 * file named by a column, or open an existing page.
 */
public final class GridAction {

    /** A grid of a page with what its action column is made of. */
    public static final class Grid {
        public String viewFile = "";
        public String tableId = "";
        /** The variable that holds the DataTable ("" when none). */
        public String tableVar = "";
        public int initStart;
        public int initEnd;
        public String ajaxUrl = "";
        public final List<String> columns = new ArrayList<>();
        public String actionColumn = "";
        public RouteMap.Route route;
        public String controllerFile = "";
        public String dataMethod = "";
        /** The closure of the action column: [start, end) of its body in the controller. */
        public int closureStart = -1;
        public int closureEnd = -1;
        public String rowVar = "row";
        /** The button statement copied for the new one, its [start, end) and the button's HTML in it. */
        public String templateStatement = "";
        public int templateStart = -1;
        public int templateEnd = -1;
        public String templateHtml = "";
        public String templateClass = "";
        public String buttonVar = "";
        /** The closure's "return $btn;" (the new button goes before it, so every branch gets it), or -1. */
        public int returnAt = -1;
        /** The page's click handler of the template button: file, [start, end), text. */
        public String handlerFile = "";
        public int handlerStart = -1;
        public int handlerEnd = -1;
        public String handlerText = "";
        /** The key the buttons carry (data-id="'.$row->id.'"): attribute and column. */
        public String keyAttr = "id";
        public String keyColumn = "id";
        /** The grid's query: table expression as written ($this->orders_table, 'orders'), connection expression, model. */
        public String tableExpr = "";
        public String connectionExpr = "";
        public String model = "";
        public String table = "";
        /** How the grid's rows are read (query builder, model NAME, raw SQL) and on which connection. */
        public String queryKind = "";
        public String queryConnection = "";
        public String problem = "";

        /** The new method can find the grid's record (a table and the column the buttons carry). */
        public boolean findsRecord() {
            return !keyColumn.isEmpty() && (!table.isEmpty() || !model.isEmpty());
        }

        public String title() {
            return "#" + tableId + (route == null ? "" : "  (" + route.label() + " → " + route.action() + ")");
        }
    }

    /** What the developer chose in the dialog. */
    public static final class Plan {
        /** server, download, page */
        public String kind = "server";
        public String label = "";
        /** server: set, delete, custom */
        public String serverAction = "set";
        public String setColumn = "";
        public String setValue = "";
        public String fileColumn = "";
        /** page: the route to open. */
        public RouteMap.Route page;
        public String icon = "";
        public String color = "";
        public final List<String> roles = new ArrayList<>();
        public boolean confirm = true;
        public String uri = "";
        public String method = "";
        public String routeName = "";
        public String cssClass = "";
    }

    private final RadProject p;

    public GridAction(RadProject p) {
        this.p = p;
    }

    // ---------------------------------------------------------------- finding the grids

    private static final Pattern INIT = Pattern.compile("(?:(?:var|let|const)\\s+([\\w$]+)\\s*=\\s*|([\\w$.]+)\\s*=\\s*)?"
            + "(?:\\$|jQuery)\\(\\s*(?:['\"]#([\\w-]+)['\"]|([A-Za-z_$][\\w$]*))\\s*\\)\\s*\\.\\s*[dD]ataTable\\s*\\(\\s*\\{");

    /** The grids of the file in the editor (a view, a script or the controller of a grid), best first. */
    public List<Grid> grids(String fileRel, int caret) {
        List<Grid> out = new ArrayList<>();
        List<String> files = new ArrayList<>();
        if (fileRel.endsWith(".php") && !fileRel.endsWith(".blade.php")) {
            files.addAll(viewsOfController(fileRel, caret));
        } else {
            files.add(fileRel);
            if (fileRel.endsWith(".blade.php")) {
                // a tab or partial with the table: the page that includes it holds the script
                String t = p.text(fileRel);
                if (!INIT.matcher(t).find()) {
                    files.addAll(ButtonTrace.parents(p, fileRel, 3));
                }
            }
        }
        for (String f : files) {
            String t = p.text(f);
            Matcher m = INIT.matcher(t);
            while (m.find()) {
                String id = m.group(3);
                if (id == null) {
                    // $(customGrid).DataTable({...}): the nearest variable before it that holds '#id'
                    Matcher v = Pattern.compile("(?:var|let|const)\\s+" + Pattern.quote(m.group(4)) + "\\s*=\\s*['\"]#([\\w-]+)['\"]")
                            .matcher(t.substring(0, m.start()));
                    while (v.find()) {
                        id = v.group(1);
                    }
                    if (id == null) {
                        continue;
                    }
                }
                Grid g = read(f, t, m, id);
                if (out.stream().noneMatch(x -> x.viewFile.equals(g.viewFile) && x.tableId.equals(g.tableId))) {
                    out.add(g);
                }
            }
        }
        if (fileRel.equals(files.isEmpty() ? "" : files.get(0)) && caret >= 0) {
            out.sort((a, b) -> Math.abs(a.initStart - caret) - Math.abs(b.initStart - caret));
        }
        return out;
    }

    /** Views and scripts with a grid whose ajax URL reaches a DataTables method of the controller. */
    private List<String> viewsOfController(String controllerFile, int caret) {
        String php = p.text(controllerFile);
        String ctl = PhpSource.className(php);
        List<String> methods = new ArrayList<>();
        for (PhpSource.Method m : PhpSource.methods(php)) {
            String body = php.substring(m.bodyStart, m.bodyEnd);
            if (Pattern.compile("(?:DataTables|Datatables)\\s*::|(?<![\\w$>])datatables\\s*\\(").matcher(body).find()) {
                if (caret >= m.start && caret <= m.bodyEnd) {
                    methods.add(0, m.name);
                } else {
                    methods.add(m.name);
                }
            }
        }
        Set<String> tokens = new LinkedHashSet<>();
        for (RouteMap.Route r : p.routes().routes) {
            if (r.controller.equals(ctl) && methods.contains(r.method)) {
                tokens.add(r.uri.replaceAll("\\{[^}]*\\}", ""));
                if (!r.name.isEmpty()) {
                    tokens.add("'" + r.name + "'");
                    tokens.add("\"" + r.name + "\"");
                }
            }
        }
        List<String> out = new ArrayList<>();
        List<String> all = new ArrayList<>(p.files("resources/views", ".blade.php", 4000));
        all.addAll(p.files("resources/js", ".js", 600));
        all.addAll(p.files("public/js", ".js", 600));
        for (String f : all) {
            if (f.contains("/vendor/") || f.endsWith(".min.js")) {
                continue;
            }
            String t = p.text(f);
            if (!t.contains("ataTable(")) {
                continue;
            }
            for (String tok : tokens) {
                if (!tok.isBlank() && t.contains(tok)) {
                    out.add(f);
                    break;
                }
            }
        }
        return out;
    }

    /** The offset of the '{' of the named function around {@code at} (its variables are its own), or -1. */
    static int namedFunctionAround(String text, int at) {
        int depth = 0;
        for (int i = at - 1; i >= 0; i--) {
            char c = text.charAt(i);
            if (c == '}') {
                depth++;
            } else if (c == '{') {
                if (depth == 0) {
                    String before = text.substring(Math.max(0, i - 200), i);
                    if (Pattern.compile("function\\s+[\\w$]+\\s*\\([^)]*\\)\\s*$").matcher(before).find()) {
                        return i;
                    }
                    if (Pattern.compile("<script[^>]*>\\s*$").matcher(before).find()) {
                        return -1;
                    }
                } else {
                    depth--;
                }
            }
        }
        return -1;
    }

    private Grid read(String file, String text, Matcher m, String id) {
        Grid g = new Grid();
        g.viewFile = file;
        g.tableId = id;
        g.tableVar = m.group(1) != null ? m.group(1) : m.group(2) != null ? m.group(2) : "";
        int fn = namedFunctionAround(text, m.start());
        if (fn >= 0) {
            g.tableVar = ""; // a variable of a function: the click handlers do not see it
        }
        String scope = (fn >= 0 ? text.substring(fn, m.start()) + "\n" : "") + text;
        g.initStart = m.start();
        int open = m.end() - 1;
        int close = PhpSource.matching(text, open);
        g.initEnd = close < 0 ? text.length() : close;
        String opts = text.substring(open, g.initEnd);
        Matcher aj = Pattern.compile("(?<![\\w$])ajax\\s*:\\s*").matcher(opts);
        String verb = "GET";
        if (aj.find()) {
            String expr = JsRequests.expression(opts, aj.end());
            if (expr.startsWith("{")) {
                Matcher u = Pattern.compile("(?<![\\w$])url\\s*:\\s*").matcher(expr);
                if (u.find()) {
                    expr = JsRequests.expression(expr, u.end());
                }
                Matcher t = Pattern.compile("(?<![\\w$])(?:type|method)\\s*:\\s*['\"](\\w+)['\"]").matcher(opts);
                if (t.find()) {
                    verb = t.group(1).toUpperCase(Locale.ROOT);
                }
            }
            String url = JsRequests.resolve(expr, scope, 0);
            g.ajaxUrl = url == null ? "" : url;
        }
        Matcher c = Pattern.compile("(?<![\\w$])data\\s*:\\s*['\"]([\\w.]+)['\"]").matcher(opts);
        while (c.find()) {
            g.columns.add(c.group(1));
        }
        for (String col : g.columns) {
            if (col.toLowerCase(Locale.ROOT).matches("action|actions|accion|acciones|options|buttons|btn|tools")) {
                g.actionColumn = col;
            }
        }
        if (g.ajaxUrl.isEmpty()) {
            g.problem = "The grid #" + g.tableId + " has no ajax URL (its rows are not loaded from the server).";
            return g;
        }
        if (g.ajaxUrl.startsWith("@route:")) {
            g.route = p.routes().named(g.ajaxUrl.substring(7).replaceFirst("\\{\\}.*$", ""));
        } else {
            List<RouteMap.Route> rs = p.routes().match(JsRequests.normal(g.ajaxUrl), verb);
            g.route = rs.isEmpty() ? null : rs.get(0);
        }
        if (g.route == null || g.route.controller.isEmpty()) {
            g.problem = "The ajax URL of the grid #" + g.tableId + " (" + g.ajaxUrl + ") reaches no controller route.";
            return g;
        }
        g.controllerFile = p.classFile(g.route.controllerClass, g.route.controller);
        g.dataMethod = g.route.method;
        if (g.controllerFile.isEmpty()) {
            g.problem = "The controller " + g.route.controller + " was not found.";
            return g;
        }
        readController(g);
        if (g.closureStart >= 0) {
            readHandler(g, text);
        }
        return g;
    }

    private void readController(Grid g) {
        String php = p.text(g.controllerFile);
        String code = PhpSource.code(php);
        List<PhpSource.Method> methods = PhpSource.methods(php);
        PhpSource.Method m = PhpSource.method(methods, g.dataMethod);
        if (m == null) {
            g.problem = g.route.controller + " has no method " + g.dataMethod + "().";
            return;
        }
        List<PhpSource.Method> look = new ArrayList<>();
        look.add(m);
        Matcher calls = Pattern.compile("\\$this\\s*->\\s*(\\w+)\\s*\\(").matcher(code.substring(m.bodyStart, m.bodyEnd));
        while (calls.find()) {
            PhpSource.Method x = PhpSource.method(methods, calls.group(1));
            if (x != null && !look.contains(x)) {
                look.add(x);
            }
        }
        String col = g.actionColumn.isEmpty() ? "action" : g.actionColumn;
        Pattern add = Pattern.compile("->\\s*(?:addColumn|editColumn)\\s*\\(\\s*['\"]" + Pattern.quote(col)
                + "['\"]\\s*,\\s*(?:static\\s+)?function\\s*\\(\\s*(?:[\\w\\\\]+\\s+)?\\$(\\w+)");
        for (PhpSource.Method x : look) {
            Matcher a = add.matcher(code);
            a.region(x.bodyStart, x.bodyEnd);
            if (a.find()) {
                int brace = code.indexOf('{', a.end());
                int end = brace < 0 ? -1 : PhpSource.matching(code, brace);
                if (end > 0) {
                    g.rowVar = a.group(1);
                    g.closureStart = brace + 1;
                    g.closureEnd = end;
                }
                break;
            }
        }
        if (g.closureStart < 0) {
            // rows made in a loop: ['action' => $actionBtn, ...]; the buttons are the statements of that loop
            Pattern entry = Pattern.compile("['\"]" + Pattern.quote(col) + "['\"]\\s*=>\\s*\\$(\\w+)");
            for (PhpSource.Method x : look) {
                Matcher e = entry.matcher(code);
                e.region(x.bodyStart, x.bodyEnd);
                if (e.find()) {
                    int loop = loopAround(code, x.bodyStart, e.start());
                    g.closureStart = loop < 0 ? x.bodyStart + 1 : loop + 1;
                    g.closureEnd = loop < 0 ? x.bodyEnd : PhpSource.matching(code, loop);
                    g.buttonVar = e.group(1);
                    g.rowVar = "";
                    break;
                }
            }
        }
        // the grid's query: the one that gives DataTables::of() its rows (else the first one)
        for (PhpSource.Method x : look) {
            List<QueryScanner.Use> found = QueryScanner.scan(g.controllerFile, php, p.models(), x.bodyStart, x.bodyEnd);
            Matcher of = Pattern.compile("(?:DataTables|Datatables)\\s*::\\s*(?:of|eloquent|query|collection)\\s*\\(\\s*\\$(\\w+)"
                    + "|datatables\\s*\\(\\s*\\)\\s*->\\s*(?:of|eloquent)\\s*\\(\\s*\\$(\\w+)").matcher(code);
            of.region(x.bodyStart, x.bodyEnd);
            if (of.find()) {
                String var = of.group(1) != null ? of.group(1) : of.group(2);
                Matcher as = Pattern.compile("\\$" + Pattern.quote(var) + "\\s*=(?!=)").matcher(code);
                as.region(x.bodyStart, of.start());
                int line = -1;
                while (as.find()) {
                    line = PhpSource.lineOf(php, as.start());
                }
                List<QueryScanner.Use> first = new ArrayList<>();
                for (QueryScanner.Use u : found) {
                    if (u.line == line) {
                        first.add(u);
                    }
                }
                found.removeAll(first);
                found.addAll(0, first);
            }
            // the signed-in user's own row (for a role check) is not the grid's
            found.removeIf(u -> u.snippet.matches("(?s).*(?:auth\\(\\)|Auth\\s*::|->\\s*id\\(\\)).*"));
            for (QueryScanner.Use u : found) {
                if (!u.knownTables().isEmpty() || u.kind.startsWith("model ")) {
                    g.queryKind = u.kind;
                    g.queryConnection = u.connection == null ? "" : u.connection;
                    g.table = u.knownTables().isEmpty() ? "" : u.knownTables().get(0);
                    if (u.kind.startsWith("model ")) {
                        g.model = u.kind.substring(6);
                    } else {
                        Matcher tb = Pattern.compile("DB\\s*::\\s*(?:connection\\s*\\(([^)]*)\\)\\s*->\\s*)?table\\s*\\(")
                                .matcher(code);
                        tb.region(PhpSource.lineStart(php, u.line), x.bodyEnd);
                        if (tb.find()) {
                            g.connectionExpr = tb.group(1) == null ? "" : tb.group(1).strip();
                            List<String> args = PhpSource.args(code, tb.end() - 1);
                            g.tableExpr = args.isEmpty() ? "" : php.substring(tb.end(), tb.end() + php.substring(tb.end())
                                    .indexOf(args.get(0)) + args.get(0).length()).strip();
                        }
                    }
                    break;
                }
            }
            if (!g.table.isEmpty() || !g.model.isEmpty()) {
                break;
            }
        }
        if (g.closureStart < 0) {
            g.problem = "The grid's data method " + g.route.controller + "::" + g.dataMethod + "() has no addColumn('" + col
                    + "', function ...) and no '" + col + "' => $buttons in its rows.";
            return;
        }
        // the button statements of the column, at any depth (if/else blocks too); a top-level one is the model
        String body = code.substring(g.closureStart, g.closureEnd);
        int from = 0;
        int paren = 0;
        int blocks = 0;
        int[] best = null;
        boolean bestTop = false;
        for (int i = 0; i < body.length(); i++) {
            char ch = body.charAt(i);
            if (ch == '\'' || ch == '"') {
                i = PhpSource.stringEnd(body, i);
            } else if (ch == '(' || ch == '[') {
                paren++;
            } else if (ch == ')' || ch == ']') {
                paren = Math.max(0, paren - 1);
            } else if ((ch == '{' || ch == '}') && paren == 0) {
                blocks += ch == '{' ? 1 : -1;
                from = i + 1;
            } else if (ch == ';' && paren == 0) {
                // where the statement starts: after spaces and comments (blank in the code text)
                String stCode = body.substring(from, i + 1);
                int lead = 0;
                while (lead < stCode.length() && Character.isWhitespace(stCode.charAt(lead))) {
                    lead++;
                }
                String st = php.substring(g.closureStart + from + lead, g.closureStart + i + 1);
                Matcher html = Pattern.compile("(?is)<(a|button)\\b.*?</\\1\\s*>").matcher(st);
                Matcher v = Pattern.compile("^\\$(\\w+)\\s*\\.?=").matcher(st);
                String var = v.find() ? v.group(1) : "";
                Matcher ret = Pattern.compile("^return\\s+\\$(\\w+)\\s*;").matcher(st);
                if (ret.find() && blocks == 0 && (g.buttonVar.isEmpty() || g.buttonVar.equals(ret.group(1)))) {
                    g.returnAt = g.closureStart + from + lead;
                    g.buttonVar = ret.group(1);
                } else if (html.find() && (!var.isEmpty() && (!g.rowVar.isEmpty() || var.equals(g.buttonVar))
                        || var.isEmpty() && st.startsWith("return"))) {
                    boolean top = blocks == 0;
                    if (best == null || top || !bestTop) {
                        best = new int[] {g.closureStart + from + lead, g.closureStart + i + 1, html.start(), html.end()};
                        bestTop = top;
                        g.buttonVar = var.isEmpty() ? g.buttonVar : var;
                    }
                }
                from = i + 1;
            }
        }
        if (best != null) {
            g.templateStart = best[0];
            g.templateEnd = best[1];
            g.templateStatement = php.substring(best[0], best[1]);
            g.templateHtml = g.templateStatement.substring(best[2], best[3]);
        }
        if (g.returnAt >= 0 && g.returnAt < g.templateEnd) {
            g.returnAt = -1;
        }
        if (g.templateHtml.isEmpty()) {
            g.problem = "The action column of " + g.route.controller + "::" + g.dataMethod + "() builds no <a> or <button> to copy.";
            return;
        }
        Matcher key = Pattern.compile("data-([\\w-]+)\\s*=\\s*[\"']['\"]\\s*\\.\\s*\\$(\\w+)(?:\\s*->\\s*(\\w+)|\\s*\\[\\s*['\"](\\w+)"
                + "['\"]\\s*\\])?").matcher(g.templateHtml);
        boolean any = false;
        while (key.find()) {
            // data-id when the button has it, else its first data-* value
            if (!any || key.group(1).equals("id")) {
                any = true;
                g.keyAttr = key.group(1);
                boolean ofRow = !g.rowVar.isEmpty() && key.group(2).equals(g.rowVar);
                g.keyColumn = ofRow && key.group(3) != null ? key.group(3) : ofRow && key.group(4) != null ? key.group(4) : "";
            }
        }
        if (!any) {
            g.keyColumn = "";
        }
    }

    /** The '{' of the loop (foreach, for, while) around {@code at} inside a method body, or -1. */
    private static int loopAround(String code, int bodyStart, int at) {
        int depth = 0;
        for (int i = at - 1; i > bodyStart; i--) {
            char c = code.charAt(i);
            if (c == '}') {
                depth++;
            } else if (c == '{') {
                if (depth == 0) {
                    String before = code.substring(Math.max(bodyStart, i - 300), i);
                    if (Pattern.compile("\\b(?:foreach|for|while)\\s*\\((?s:.*)\\)\\s*$").matcher(before).find()) {
                        return i;
                    }
                } else {
                    depth--;
                }
            }
        }
        return -1;
    }

    private void readHandler(Grid g, String pageText) {
        ButtonTrace.Element e = ButtonTrace.tagAt(g.templateHtml, 0);
        Set<String> classes = e == null ? Set.of() : e.classes();
        // the class the page's script listens to
        String best = "";
        Map<String, String> files = new LinkedHashMap<>();
        files.put(g.viewFile, pageText);
        if (g.viewFile.endsWith(".blade.php")) {
            for (String parent : ButtonTrace.parents(p, g.viewFile, 2)) {
                files.put(parent, p.text(parent));
            }
        }
        for (String js : p.files("resources/js", ".js", 600)) {
            files.put(js, p.text(js));
        }
        for (String js : p.files("public/js", ".js", 600)) {
            if (!js.endsWith(".min.js") && !js.contains("/vendor/")) {
                files.put(js, p.text(js));
            }
        }
        for (String c : classes) {
            for (Map.Entry<String, String> f : files.entrySet()) {
                Matcher h = Pattern.compile("(?:\\$|jQuery)\\(\\s*(?:document|window|['\"](?:body|html)['\"]|['\"]#" + Pattern.quote(
                        g.tableId) + "['\"])\\s*\\)\\s*\\.\\s*on\\(\\s*['\"]click['\"]\\s*,\\s*['\"][^'\"]*\\." + Pattern.quote(c)
                        + "(?![\\w-])[^'\"]*['\"]").matcher(f.getValue());
                if (h.find()) {
                    best = c;
                    g.handlerFile = f.getKey();
                    int line = PhpSource.lineOf(f.getValue(), h.start());
                    Map<String, Object> at = JsCode.at(f.getValue(), line);
                    if (at != null) {
                        g.handlerStart = ((Number) at.get("start")).intValue();
                        g.handlerEnd = ((Number) at.get("end")).intValue();
                        g.handlerText = String.valueOf(at.get("original"));
                    }
                    break;
                }
            }
            if (!best.isEmpty()) {
                break;
            }
        }
        if (best.isEmpty()) {
            for (String c : classes) {
                if (!c.matches("(?i)btn(-\\w+)*|fa.*|m[lrxytb]?-\\d|p[lrxytb]?-\\d|float-\\w+|pull-\\w+|text-\\w+")) {
                    best = c;
                }
            }
        }
        g.templateClass = best;
    }

    // ---------------------------------------------------------------- suggestions for the dialog

    /** A method name for the action ("Approve" -> approveOrder), not used in the controller yet. */
    public String suggestMethod(Grid g, String label) {
        String base = Inflector.camel(label.replaceAll("[^A-Za-z0-9 ]", " ").strip().replaceAll("\\s+", "_").toLowerCase(Locale.ROOT));
        if (base.isEmpty()) {
            base = "action";
        }
        String subject = g.model.isEmpty() ? Inflector.studly(Inflector.singular(QueryScanner.last(g.table.isEmpty() ? "record"
                : g.table).replaceFirst("(?i)^tbl_?", ""))) : g.model;
        String name = base + (subject.isEmpty() || base.toLowerCase(Locale.ROOT).contains(subject.toLowerCase(Locale.ROOT)) ? ""
                : subject.replaceAll("[^A-Za-z0-9]", ""));
        String php = p.text(g.controllerFile);
        List<PhpSource.Method> ms = PhpSource.methods(php);
        String n = name;
        for (int i = 2; PhpSource.method(ms, n) != null; i++) {
            n = name + i;
        }
        return n;
    }

    /** The new route's URL in the style of the grid's data route (orders-data -> orders-approve). */
    public String suggestUri(Grid g, String label) {
        String slug = label.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        if (slug.isEmpty()) {
            slug = "action";
        }
        String uri = g.route == null ? "" : g.route.uri.replaceAll("/\\{[^}]*\\}", "");
        String out;
        int slash = uri.lastIndexOf('/');
        String last = slash < 0 ? uri : uri.substring(slash + 1);
        String head = slash < 0 ? "" : uri.substring(0, slash + 1);
        int dash = last.lastIndexOf('-');
        if (dash > 0) {
            out = head + last.substring(0, dash + 1) + slug;
        } else if (!head.isEmpty()) {
            out = head + slug;
        } else {
            out = (last.isEmpty() ? "" : last + "/") + slug;
        }
        String o = out;
        for (int i = 2; taken(out); i++) {
            out = o + "-" + i;
        }
        return out;
    }

    /**
     * The route name in the style of the grid's: the URL when the project names routes by their URL, else the grid's
     * name with its last part changed (orders.data -> orders.approve); "" when the grid's route has no name.
     */
    public String suggestRouteName(Grid g, String uri, String label) {
        if (g.route == null || g.route.name.isEmpty()) {
            return "";
        }
        String n = g.route.name;
        String u = uri.replaceAll("^/+", "");
        if (n.equals(g.route.uri) || g.route.uri.endsWith("/" + n) || n.equals(g.route.uri.replace('/', '.'))) {
            return n.equals(g.route.uri.replace('/', '.')) && !n.equals(g.route.uri) ? u.replace('/', '.') : u;
        }
        String slug = label.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-").replaceAll("^-|-$", "");
        int dot = n.lastIndexOf('.');
        return dot < 0 ? (slug.isEmpty() ? u : n.replaceFirst("[\\w]+$", "") + slug) : n.substring(0, dot + 1) + (slug.isEmpty()
                ? "action" : slug);
    }

    /** The class the new button gets, named like the template's (editbutton -> approvebutton, edit-btn -> approve-btn). */
    public static String suggestClass(Grid g, String label) {
        String slug = label.strip().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "");
        String t = g.templateClass;
        if (slug.isEmpty()) {
            slug = "action";
        }
        Matcher m = Pattern.compile("^(?:[a-z]+)((?:-|_)?(?:button|btn|Button|Btn|link|action))$").matcher(t);
        if (m.find()) {
            String suffix = m.group(1);
            return slug + suffix;
        }
        Matcher pre = Pattern.compile("^((?:btn|button|js|action)(?:-|_))[a-z]+$").matcher(t);
        if (pre.find()) {
            return pre.group(1) + slug;
        }
        return slug + "button";
    }

    private boolean taken(String uri) {
        return p.routes().routes.stream().anyMatch(r -> r.uri.equalsIgnoreCase(uri));
    }

    /** Roles the project checks (hasRole('X') and friends), most used first. */
    public List<String> knownRoles() {
        Map<String, Integer> count = new TreeMap<>();
        List<String> files = p.files("app", ".php", 3000);
        files.addAll(p.files("routes", ".php", 200));
        Pattern role = Pattern.compile("(?:hasRole|hasAnyRole|hasAllRoles|role:)\\s*\\(?\\s*\\[?([^)\\]]*)");
        for (String f : files) {
            String t = p.text(f);
            if (!t.contains("ole")) {
                continue;
            }
            Matcher m = role.matcher(t);
            while (m.find()) {
                Matcher q = Pattern.compile("['\"]([\\w .|-]+)['\"]|role:([\\w|,-]+)").matcher(m.group());
                while (q.find()) {
                    String v = q.group(1) != null ? q.group(1) : q.group(2);
                    for (String r : v.split("[|,]")) {
                        if (!r.isBlank()) {
                            count.merge(r.strip(), 1, Integer::sum);
                        }
                    }
                }
            }
        }
        List<String> out = new ArrayList<>(count.keySet());
        out.sort((a, b) -> count.get(b) - count.get(a));
        return out;
    }

    /** GET routes without required parameters other than one key, for "open a page". */
    public List<RouteMap.Route> pages() {
        List<RouteMap.Route> out = new ArrayList<>();
        for (RouteMap.Route r : p.routes().routes) {
            long params = r.uri.chars().filter(ch -> ch == '{').count();
            if (r.verbs.contains("GET") && params <= 1 && !r.uri.startsWith("api/") && !r.controller.isEmpty()) {
                out.add(r);
            }
        }
        out.sort((a, b) -> a.uri.compareTo(b.uri));
        return out;
    }

    // ---------------------------------------------------------------- the changes

    /** The changes for the plan: controller (button and method), routes file and the page's script. */
    public List<Change> generate(Grid g, Plan plan, List<String> notes) {
        List<Change> out = new ArrayList<>();
        String php = p.text(g.controllerFile);
        String ctl = php;
        boolean newRoute = !plan.kind.equals("page");
        // the controller: the button first (the grid's offsets are of the file as it is), then the method (found again
        // in the changed text) and its imports
        ctl = addButton(g, plan, ctl, roleCheck(php, plan.roles, true), notes);
        if (newRoute) {
            ctl = addMethod(g, plan, ctl, roleCheck(php, plan.roles, false), notes);
        }
        out.add(Change.edit(g.controllerFile, php, ctl, "The " + plan.label + " button in the grid's action column"
                + (newRoute ? " and the method " + plan.method + "() it calls" : "")));
        if (newRoute) {
            String rf = g.route.file;
            String routes = p.text(rf);
            String after = addRoute(g, plan, routes);
            if (after.equals(routes)) {
                notes.add("Add the route by hand: " + verb(plan) + " /" + plan.uri + " → " + g.route.controller + "@" + plan.method);
            } else {
                out.add(Change.edit(rf, routes, after, "The route " + verb(plan) + " /" + fullUri(g, plan)));
            }
        }
        String jsFile = g.handlerFile.isEmpty() ? g.viewFile : g.handlerFile;
        String page = p.text(jsFile);
        String withJs = addHandler(g, plan, page);
        out.add(Change.edit(jsFile, page, withJs, "The click handler of the " + plan.label + " button"));
        return out;
    }

    static String verb(Plan plan) {
        return plan.kind.equals("download") ? "GET" : "POST";
    }

    /** The URL the page calls: the group prefix of the data route stays in front. */
    private static String fullUri(Grid g, Plan plan) {
        return plan.uri.replaceAll("^/+", "");
    }

    /** The role check in the style of the controller (or the project), or "" when no roles were chosen. */
    String roleCheck(String php, List<String> roles, boolean inClosure) {
        if (roles.isEmpty()) {
            return "";
        }
        String who = "auth()->user()";
        String fn = roles.size() > 1 ? "hasAnyRole" : "hasRole";
        Matcher m = Pattern.compile("(auth\\(\\)\\s*->\\s*user\\(\\)|Auth::user\\(\\)|\\$request\\s*->\\s*user\\(\\)|"
                + "Auth::guard\\([^)]*\\)\\s*->\\s*user\\(\\))\\s*->\\s*(hasRole|hasAnyRole)\\s*\\(").matcher(php);
        Map<String, Integer> seen = new LinkedHashMap<>();
        while (m.find()) {
            seen.merge(m.group(1).replaceAll("\\s+", ""), 1, Integer::sum);
        }
        if (!seen.isEmpty()) {
            who = seen.entrySet().stream().max((a, b) -> a.getValue() - b.getValue()).get().getKey();
            if (inClosure && who.startsWith("$request")) {
                who = "auth()->user()"; // the grid's closure has no $request
            }
        } else if (php.contains("Auth::user()") && !php.contains("auth()->user()")) {
            who = "Auth::user()";
        }
        boolean spatie = p.text("composer.json").contains("spatie/laravel-permission") || seen.size() > 0
                || Pattern.compile("->\\s*hasRole\\s*\\(").matcher(php).find();
        String q = quote(php);
        String list;
        if (roles.size() == 1) {
            list = q + roles.get(0) + q;
        } else {
            List<String> qs = new ArrayList<>();
            for (String r : roles) {
                qs.add(q + r + q);
            }
            list = "[" + String.join(", ", qs) + "]";
        }
        if (!spatie) {
            return roles.size() == 1 ? who + "->can(" + list + ")" : "collect(" + list + ")->contains(fn ($role) => " + who
                    + "->can($role))";
        }
        return who + "->" + fn + "(" + list + ")";
    }

    /** The quote the PHP file uses most for strings. */
    private static String quote(String php) {
        int single = php.split("'", -1).length;
        int dbl = php.split("\"", -1).length;
        return single >= dbl ? "'" : "\"";
    }

    private static String nlAt(String text, int offset) {
        int eol = text.indexOf('\n', Math.min(offset, text.length()));
        if (eol > 0 && text.charAt(eol - 1) == '\r') {
            return "\r\n";
        }
        if (eol < 0) {
            return PhpSource.newline(text);
        }
        return "\n";
    }

    private static String indentOf(String text, int offset) {
        int ls = text.lastIndexOf('\n', Math.max(0, offset - 1)) + 1;
        int i = ls;
        while (i < text.length() && (text.charAt(i) == ' ' || text.charAt(i) == '\t')) {
            i++;
        }
        return text.substring(ls, i);
    }

    // ---- the button

    String newHtml(Grid g, Plan plan) {
        String h = g.templateHtml;
        ButtonTrace.Element e = ButtonTrace.tagAt(h, 0);
        String cls = e == null ? "" : e.attr("class");
        String newCls = cls;
        if (!g.templateClass.isEmpty()) {
            newCls = newCls.replaceAll("(?<![\\w-])" + Pattern.quote(g.templateClass) + "(?![\\w-])", Matcher.quoteReplacement(plan.cssClass));
        } else {
            newCls = (newCls + " " + plan.cssClass).strip();
        }
        if (!plan.color.isEmpty()) {
            newCls = newCls.replaceAll("(?<![\\w-])btn-(?:outline-)?(?:primary|secondary|success|danger|warning|info|light|dark|link)"
                    + "(?![\\w-])", Matcher.quoteReplacement(plan.color.startsWith("btn-") ? plan.color : "btn-" + plan.color));
        }
        if (e != null && e.attrs.containsKey("class")) {
            h = replaceAttr(h, "class", cls, newCls);
        }
        // the label: the text of the button (icons and PHP parts stay), found in the tag as it is now
        ButtonTrace.Element now = ButtonTrace.tagAt(h, 0);
        int open = now == null ? h.indexOf('>') + 1 : now.end;
        int close = h.toLowerCase(Locale.ROOT).lastIndexOf("</");
        if (open > 0 && close > open) {
            String inner = h.substring(open, close);
            String newInner;
            Matcher text = Pattern.compile("(>|^)([^<>]*[A-Za-z\\p{L}][^<>]*)(<|$)").matcher(inner);
            if (text.find() && !text.group(2).contains("'.") && !text.group(2).contains("\".")) {
                String lead = text.group(2).replaceFirst("(?s)^(\\s*).*$", "$1");
                String trail = text.group(2).replaceFirst("(?s)^.*?(\\s*)$", "$1");
                newInner = inner.substring(0, text.start(2)) + lead + escapeFor(g, plan.label) + trail + inner.substring(text.end(2));
            } else {
                newInner = inner + " " + escapeFor(g, plan.label);
            }
            if (!plan.icon.isEmpty()) {
                newInner = newInner.replaceFirst("(class\\s*=\\s*[\"'][^\"']*?)(?<![\\w-])(?:fa|bi|glyphicon|ti|mdi)-(?!fw\\b|lg\\b|"
                        + "sm\\b|xs\\b|\\dx\\b)[\\w-]+", "$1" + Matcher.quoteReplacement(plan.icon.replaceFirst("^(?:fa|fas|far|bi)\\s+",
                        "")));
            }
            h = h.substring(0, open) + newInner + h.substring(close);
        }
        for (String a : new String[] {"title", "data-original-title", "data-bs-original-title", "aria-label", "data-title"}) {
            if (e != null && e.attrs.containsKey(a) && !e.attr(a).contains("'.")) {
                h = replaceAttr(h, a, e.attr(a), escapeFor(g, plan.label));
            }
        }
        if (e != null && e.tag.equals("a") && !e.attr("href").isEmpty() && !e.attr("href").startsWith("javascript")
                && !e.attr("href").equals("#")) {
            h = replaceAttr(h, "href", e.attr("href"), "javascript:void(0)");
        }
        // what the template does stays with it: modal toggles and targets, its own action and inline handlers
        if (e != null) {
            for (String a : e.attrs.keySet()) {
                String v = e.attr(a);
                boolean modal = (a.equals("data-toggle") || a.equals("data-bs-toggle")) && !v.equalsIgnoreCase("tooltip")
                        && !v.equalsIgnoreCase("popover");
                if (modal || a.matches("data-(?:bs-)?target|data-modal|data-action|data-url|data-href|onclick|wire:click|@click"
                        + "|x-on:click|formaction")) {
                    h = h.replaceFirst("\\s" + Pattern.quote(a) + "\\s*=\\s*([\"'])" + Pattern.quote(v) + "\\1", "");
                }
            }
        }
        if (e != null && e.attrs.containsKey("id")) {
            String id = e.attr("id");
            Matcher lit = Pattern.compile("^[A-Za-z_-]+").matcher(id);
            if (lit.find()) {
                h = replaceAttr(h, "id", id, plan.cssClass + id.substring(lit.end()));
            }
        }
        return h;
    }

    private static String replaceAttr(String html, String attr, String oldValue, String newValue) {
        Matcher m = Pattern.compile("(?i)(\\s" + Pattern.quote(attr) + "\\s*=\\s*)([\"'])" + Pattern.quote(oldValue) + "\\2").matcher(html);
        if (m.find()) {
            return html.substring(0, m.start()) + m.group(1) + m.group(2) + newValue + m.group(2) + html.substring(m.end());
        }
        return html;
    }

    /** A label inside the PHP string of the button: its quote escaped. */
    private static String escapeFor(Grid g, String label) {
        char q = g.templateStatement.contains("= '") || g.templateStatement.contains(".'") ? '\'' : '"';
        String s = label.replace("<", "&lt;").replace(">", "&gt;");
        return q == '\'' ? s.replace("'", "\\'") : s.replace("\"", "&quot;").replace("$", "\\$");
    }

    private String addButton(Grid g, Plan plan, String php, String check, List<String> notes) {
        String html = newHtml(g, plan);
        String st = g.templateStatement;
        // the quote of the PHP string that holds the button: the nearest one before it
        int at = st.indexOf(g.templateHtml);
        char q = ' ';
        for (int k = at - 1; k >= 0; k--) {
            if (st.charAt(k) == '\'' || st.charAt(k) == '"') {
                q = st.charAt(k);
                break;
            }
        }
        if (g.buttonVar.isEmpty() || q != '\'' && q != '"') {
            // return '<a ...>...</a>'; : the new button goes into the same string
            String updated = php.substring(0, g.templateStart) + st.replace(g.templateHtml, g.templateHtml + " " + html)
                    + php.substring(g.templateEnd);
            if (!check.isEmpty()) {
                notes.add("The action column returns its buttons in one string, so the new button is in it for every user: "
                        + "add the role check (" + check + ") around it by hand.");
            }
            return updated;
        }
        // a statement of its own, in the way the column adds its buttons ($btn .= '...' or $btn = $btn.'...')
        String v = g.buttonVar;
        String closure = php.substring(g.closureStart, g.closureEnd);
        boolean dotEquals = Pattern.compile("\\$" + v + "\\s*\\.=").matcher(closure).find();
        Matcher self = Pattern.compile("\\$" + v + "\\s*=\\s*\\$" + v + "(\\s*\\.\\s*)").matcher(closure);
        String join = self.find() ? self.group(1) : ".";
        String stmt = dotEquals && !self.reset().find() ? "$" + v + " .= " + q + " " + html + q + ";"
                : "$" + v + " = $" + v + join + q + " " + html + q + ";";
        int insertAt;
        String indent;
        String nl;
        String unit = PhpSource.indentUnit(php);
        if (g.returnAt >= 0) {
            insertAt = PhpSource.lineStart(php, PhpSource.lineOf(php, g.returnAt));
            indent = indentOf(php, g.returnAt);
            nl = nlAt(php, g.returnAt);
            String block = check.isEmpty() ? indent + stmt + nl
                    : indent + "if (" + check + ") {" + nl + indent + unit + stmt + nl + indent + "}" + nl;
            return php.substring(0, insertAt) + block + php.substring(insertAt);
        }
        indent = indentOf(php, g.templateStart);
        nl = nlAt(php, g.templateStart);
        String block = check.isEmpty() ? nl + indent + stmt
                : nl + indent + "if (" + check + ") {" + nl + indent + unit + stmt + nl + indent + "}";
        return php.substring(0, g.templateEnd) + block + php.substring(g.templateEnd);
    }

    // ---- the controller method

    private String addMethod(Grid g, Plan plan, String php, String check, List<String> notes) {
        List<PhpSource.Method> ms = PhpSource.methods(php);
        PhpSource.Method data = PhpSource.method(ms, g.dataMethod);
        int at = data == null ? php.lastIndexOf('}') : data.bodyEnd + 1;
        String nl = nlAt(php, data == null ? at - 1 : data.bodyEnd);
        String indent = data == null ? PhpSource.indentUnit(php) : indentOf(php, data.start);
        String unit = PhpSource.indentUnit(php);
        String in1 = indent + unit;
        String in2 = in1 + unit;
        boolean braceOnNewLine = data == null || php.substring(data.start, data.bodyStart).contains("\n");
        String q = quote(php);
        boolean jsonEncode = count(php, "json_encode(") > count(php, "->json(");
        String key = jsonKey(php);
        StringBuilder b = new StringBuilder();
        b.append(nl).append(nl).append(indent).append("public function ").append(plan.method).append("(Request $request)")
                .append(braceOnNewLine ? nl + indent + "{" : " {").append(nl);
        if (!check.isEmpty()) {
            b.append(in1).append("if (!").append(check.startsWith("collect(") ? "(" + check + ")" : check).append(") {").append(nl)
                    .append(in2).append(reply(jsonEncode, key, q, "You are not allowed to do this.", 403)).append(nl)
                    .append(in1).append("}").append(nl);
        }
        b.append(in1).append("$id = $request->input(").append(q).append(g.keyAttr).append(q).append(");").append(nl);
        String find = query(g, q);
        if (!g.findsRecord()) {
            // the buttons carry a value that is not a column of a table (a file name, a code): the method gets it
            b.append(in1).append("if (empty($id)) {").append(nl).append(in2).append(reply(jsonEncode, key, q, "Nothing was chosen.", 422))
                    .append(nl).append(in1).append("}").append(nl).append(nl);
            b.append(in1).append(reply(jsonEncode, key, q, plan.label + ": done.", 200)).append(nl);
            notes.add(g.route.controller + "::" + plan.method + "() gets the button's " + g.keyAttr + " and answers; write what the "
                    + "button does before the answer.");
            find = "";
        } else if (plan.kind.equals("download")) {
            b.append(in1).append("$record = ").append(find).append("->first();").append(nl);
            b.append(in1).append("if (!$record) {").append(nl).append(in2).append(reply(jsonEncode, key, q, "The record was not found.", 404))
                    .append(nl).append(in1).append("}").append(nl);
            String col = plan.fileColumn.isEmpty() ? "file" : plan.fileColumn;
            b.append(in1).append("if (empty($record->").append(col).append(") || !Storage::exists($record->").append(col).append(")) {")
                    .append(nl).append(in2).append(reply(jsonEncode, key, q, "The file was not found.", 404)).append(nl)
                    .append(in1).append("}").append(nl);
            b.append(in1).append("return Storage::download($record->").append(col).append(");").append(nl);
        } else if (plan.serverAction.equals("delete")) {
            b.append(in1).append("$done = ").append(find).append("->delete();").append(nl);
            b.append(in1).append("if (!$done) {").append(nl).append(in2).append(reply(jsonEncode, key, q, "The record was not found.", 404))
                    .append(nl).append(in1).append("}").append(nl);
            b.append(in1).append(reply(jsonEncode, key, q, plan.label + ": done.", 200)).append(nl);
        } else if (plan.serverAction.equals("set") && !plan.setColumn.isEmpty()) {
            b.append(in1).append("$done = ").append(find).append("->update([").append(q).append(plan.setColumn).append(q)
                    .append(" => ").append(value(plan.setValue, q)).append("]);").append(nl);
            b.append(in1).append("if (!$done) {").append(nl).append(in2).append(reply(jsonEncode, key, q, "The record was not found or "
                    + "was not changed.", 404)).append(nl).append(in1).append("}").append(nl);
            b.append(in1).append(reply(jsonEncode, key, q, plan.label + ": done.", 200)).append(nl);
        } else {
            b.append(in1).append("$record = ").append(find).append("->first();").append(nl);
            b.append(in1).append("if (!$record) {").append(nl).append(in2).append(reply(jsonEncode, key, q, "The record was not found.", 404))
                    .append(nl).append(in1).append("}").append(nl).append(nl);
            b.append(in1).append(reply(jsonEncode, key, q, plan.label + ": done.", 200)).append(nl);
            notes.add(g.route.controller + "::" + plan.method + "() finds the record and answers; write what the button does "
                    + "between the record check and the answer.");
        }
        b.append(indent).append("}");
        if (g.queryKind.equals("raw SQL") && g.findsRecord() && !plan.serverAction.equals("custom")) {
            notes.add("The grid's rows come from raw SQL (" + g.table + "); the new method uses DB::table() on it: check that it is the "
                    + "table to change (not a view).");
        }
        String out = php.substring(0, at) + b + php.substring(at);
        out = imports(out, find.isEmpty() ? new Plan() : plan, find);
        return out;
    }

    private static int count(String s, String what) {
        return s.split(Pattern.quote(what), -1).length - 1;
    }

    /** The key the controller's JSON answers use for their message (message when not known). */
    private static String jsonKey(String php) {
        Map<String, Integer> keys = new LinkedHashMap<>();
        Matcher m = Pattern.compile("(?:->json|json_encode)\\(\\s*\\[\\s*['\"](\\w+)['\"]\\s*=>").matcher(php);
        while (m.find()) {
            keys.merge(m.group(1), 1, Integer::sum);
        }
        for (String k : new String[] {"message", "msg", "mensaje"}) {
            if (keys.containsKey(k)) {
                return k;
            }
        }
        return "message";
    }

    private static String reply(boolean jsonEncode, String key, String q, String message, int status) {
        String msg = q + message.replace(q, "\\" + q) + q;
        if (jsonEncode) {
            return status == 200 ? "return json_encode([" + q + key + q + " => " + msg + "]);"
                    : "return response(json_encode([" + q + key + q + " => " + msg + "]), " + status + ");";
        }
        return "return response()->json([" + q + key + q + " => " + msg + "]" + (status == 200 ? "" : ", " + status) + ");";
    }

    private static String value(String v, String q) {
        String s = v == null ? "" : v.strip();
        if (s.matches("-?\\d+(\\.\\d+)?") || s.equalsIgnoreCase("null") || s.equalsIgnoreCase("true") || s.equalsIgnoreCase("false")
                || s.matches("now\\(\\)") || s.startsWith("$")) {
            return s;
        }
        return q + s.replace(q, "\\" + q) + q;
    }

    /** The record's query in the style of the grid's ($this->table, DB::connection(...), Model::). */
    private static String query(Grid g, String q) {
        String key = q + g.keyColumn + q;
        if (!g.model.isEmpty()) {
            return g.model + "::where(" + key + ", $id)";
        }
        String table = g.tableExpr.isEmpty() ? q + g.table + q : g.tableExpr;
        String conn = !g.connectionExpr.isEmpty() ? g.connectionExpr : g.queryConnection.isEmpty() ? "" : q + g.queryConnection + q;
        return "DB::" + (conn.isEmpty() ? "" : "connection(" + conn + ")->") + "table(" + table + ")->where(" + key + ", $id)";
    }

    private static String imports(String php, Plan plan, String find) {
        String out = php;
        List<String> need = new ArrayList<>();
        if (!Pattern.compile("(?m)^\\s*use\\s+Illuminate\\\\Http\\\\Request\\s*;").matcher(out).find()) {
            need.add("Illuminate\\Http\\Request");
        }
        if (find.startsWith("DB::") && !Pattern.compile("(?m)^\\s*use\\s+(?:Illuminate\\\\Support\\\\Facades\\\\)?DB\\s*;").matcher(out).find()) {
            need.add("Illuminate\\Support\\Facades\\DB");
        }
        if (plan.kind.equals("download") && !Pattern.compile("(?m)^\\s*use\\s+Illuminate\\\\Support\\\\Facades\\\\Storage\\s*;")
                .matcher(out).find()) {
            need.add("Illuminate\\Support\\Facades\\Storage");
        }
        if (need.isEmpty()) {
            return out;
        }
        Matcher last = Pattern.compile("(?m)^use\\s+[\\w\\\\]+(?:\\s+as\\s+\\w+)?\\s*;[ \\t]*\\r?$").matcher(out);
        int at = -1;
        while (last.find()) {
            at = last.end();
        }
        String nl = PhpSource.newline(out);
        StringBuilder b = new StringBuilder();
        for (String n : need) {
            b.append(nl).append("use ").append(n).append(";");
        }
        if (at < 0) {
            Matcher ns = Pattern.compile("(?m)^namespace\\s+[\\w\\\\]+\\s*;").matcher(out);
            if (!ns.find()) {
                return out;
            }
            at = ns.end();
            b.insert(0, nl);
        }
        if (at > 0 && out.charAt(at - 1) == '\r') {
            at--;
        }
        return out.substring(0, at) + b + out.substring(at);
    }

    // ---- the route

    private String addRoute(Grid g, Plan plan, String routes) {
        RouteMap.Route r = g.route;
        int ls = PhpSource.lineStart(routes, r.line);
        String code = PhpSource.code(routes);
        int end = ls;
        int depth = 0;
        for (int i = ls; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == '\'' || c == '"') {
                i = PhpSource.stringEnd(code, i);
            } else if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            } else if (c == ';' && depth == 0) {
                end = i + 1;
                break;
            }
        }
        if (end <= ls) {
            return routes;
        }
        String st = routes.substring(ls, end);
        String verb = verb(plan).toLowerCase(Locale.ROOT);
        String n = st.replaceFirst("Route\\s*::\\s*\\w+\\s*\\(", "Route::" + verb + "(");
        // the URL: the data route's, as written (with or without the leading slash), changed to the new one
        Matcher u = Pattern.compile("Route::" + verb + "\\(\\s*(['\"])(/?)([^'\"]*)\\1").matcher(n);
        if (!u.find()) {
            return routes;
        }
        String prefix = r.uri.substring(0, Math.max(0, r.uri.length() - u.group(3).replaceAll("^/+", "").length()))
                .replaceAll("/+$", "");
        String local = plan.uri.replaceAll("^/+", "");
        if (!prefix.isEmpty() && local.startsWith(prefix + "/")) {
            local = local.substring(prefix.length() + 1);
        }
        n = n.substring(0, u.start(2)) + u.group(2) + local + n.substring(u.end(3));
        // the action
        n = n.replaceFirst("(\\[\\s*[\\w\\\\]+::class\\s*,\\s*['\"])\\w+(['\"]\\s*\\])", "$1" + plan.method + "$2");
        n = n.replaceFirst("(['\"][\\w\\\\]+@)\\w+(['\"])", "$1" + plan.method + "$2");
        if (r.controller.isEmpty() || !n.contains(plan.method)) {
            return routes;
        }
        if (!plan.routeName.isEmpty()) {
            if (Pattern.compile("->\\s*name\\(").matcher(n).find()) {
                n = n.replaceFirst("(->\\s*name\\(\\s*['\"])[^'\"]+(['\"])", "$1" + Matcher.quoteReplacement(localName(g, plan)) + "$2");
            }
        } else {
            n = n.replaceFirst("\\s*->\\s*name\\(\\s*['\"][^'\"]*['\"]\\s*\\)", "");
        }
        String nl = nlAt(routes, end);
        return routes.substring(0, end) + nl + n + routes.substring(end);
    }

    /** The name as the route file writes it: without the group's name prefix. */
    private static String localName(Grid g, Plan plan) {
        Matcher m = Pattern.compile("->\\s*name\\(\\s*['\"]([^'\"]+)['\"]").matcher(g.route.statement);
        String local = "";
        while (m.find()) {
            local = m.group(1);
        }
        String full = g.route.name;
        String prefix = full.endsWith(local) ? full.substring(0, full.length() - local.length()) : "";
        return plan.routeName.startsWith(prefix) ? plan.routeName.substring(prefix.length()) : plan.routeName;
    }

    // ---- the page's script

    /** How the page writes URLs: a variable with {{ url('/') }}, or {{ url('...') }} in each string. */
    String urlExpr(Grid g, String page, String uri) {
        Matcher base = Pattern.compile("(?:var|let|const)\\s+([\\w$]+)\\s*=\\s*(['\"])\\{\\{\\s*url\\(\\s*['\"]/?['\"]\\s*\\)\\s*\\}\\}\\2")
                .matcher(page);
        String q = jsQuote(g.handlerText.isEmpty() ? page : g.handlerText);
        String path = "/" + uri.replaceAll("^/+", "");
        if (base.find() && Pattern.compile("(?<![\\w$])" + Pattern.quote(base.group(1)) + "\\s*\\+").matcher(page).find()) {
            return base.group(1) + " + " + q + path + q;
        }
        String other = q.equals("'") ? "\"" : "'";
        return q + "{{ url(" + other + path + other + ") }}" + q;
    }

    private static String jsQuote(String js) {
        int single = js.split("'", -1).length;
        int dbl = js.split("\"", -1).length;
        return single >= dbl ? "'" : "\"";
    }

    String handlerCode(Grid g, Plan plan, String page, String indent, String nl) {
        String sample = g.handlerText.isEmpty() ? page : g.handlerText;
        String unit = jsIndentUnit(sample);
        String q = jsQuote(sample);
        String i1 = indent + unit;
        String i2 = i1 + unit;
        String i3 = i2 + unit;
        String head;
        Matcher h = Pattern.compile("^((?:\\$|jQuery)\\(\\s*(?:document|window|['\"](?:body|html)['\"]|['\"]#[\\w-]+['\"])\\s*\\)\\s*\\.\\s*on"
                + "\\(\\s*['\"]click['\"]\\s*,\\s*['\"])[^'\"]+(['\"]\\s*,\\s*)((?:async\\s+)?function\\s*\\([^)]*\\)\\s*\\{|\\([^)]*\\)\\s*=>"
                + "\\s*\\{)").matcher(g.handlerText);
        boolean arrow = false;
        if (h.find()) {
            head = h.group(1) + "." + plan.cssClass + h.group(2) + h.group(3);
            arrow = h.group(3).contains("=>");
        } else {
            head = "$(" + q + "body" + q + ").on(" + q + "click" + q + ", " + q + "." + plan.cssClass + q + ", function () {";
        }
        if (arrow) {
            head = head.replaceFirst("\\([^)]*\\)\\s*=>", "(e) =>");
        }
        String self = arrow ? "$(e.currentTarget)" : "$(this)";
        StringBuilder b = new StringBuilder();
        b.append(head).append(nl);
        // the first line of the template's handler that reads the key: copied when it reads the same attribute
        Matcher idLine = Pattern.compile("(?m)^[ \\t]*((?:var|let|const)\\s+([\\w$]+)\\s*=\\s*\\$\\((?:this|e\\.currentTarget)\\)\\s*\\."
                + "(?:data|attr)\\(\\s*['\"](?:data-)?" + Pattern.quote(g.keyAttr) + "['\"]\\s*\\)\\s*;?)").matcher(g.handlerText);
        String idVar = "id";
        if (idLine.find() && !arrow) {
            b.append(i1).append(idLine.group(1).endsWith(";") ? idLine.group(1) : idLine.group(1) + ";").append(nl);
            idVar = idLine.group(2);
        } else {
            b.append(i1).append("var id = ").append(self).append(".data(").append(q).append(g.keyAttr).append(q).append(");").append(nl);
        }
        if (plan.kind.equals("page")) {
            String uri = plan.page.uri;
            String url;
            if (uri.contains("{")) {
                url = urlExpr(g, page, uri.replaceFirst("\\{[^}]*\\}.*$", "")) + " + " + idVar + (uri.matches(".*\\}.+")
                        ? " + " + q + uri.replaceFirst("^.*\\}", "") + q : "");
            } else {
                url = urlExpr(g, page, uri) + " + " + q + "?" + g.keyAttr + "=" + q + " + encodeURIComponent(" + idVar + ")";
            }
            b.append(i1).append("window.location = ").append(url).append(";").append(nl);
            return b.append(indent).append("});").toString();
        }
        String url = urlExpr(g, page, plan.uri);
        if (plan.kind.equals("download")) {
            b.append(i1).append("window.location = ").append(url).append(" + ").append(q).append("?").append(g.keyAttr).append("=")
                    .append(q).append(" + encodeURIComponent(").append(idVar).append(");").append(nl);
            return b.append(indent).append("});").toString();
        }
        String ctl = p.text(g.controllerFile);
        String key = jsonKey(ctl);
        boolean swal2 = page.contains("Swal.fire");
        boolean swal = !swal2 && page.contains("swal(");
        boolean toastr = page.contains("toastr.");
        boolean csrf = page.contains("X-CSRF-TOKEN") || p.text("resources/views/layouts/app.blade.php").contains("X-CSRF-TOKEN");
        String data = "{" + g.keyAttr + ": " + idVar + (csrf ? "" : ", _token: " + q + "{{ csrf_token() }}" + q) + "}";
        String err = "(xhr.responseJSON && xhr.responseJSON." + key + ") || xhr.statusText";
        String ok = swal2 ? "Swal.fire(" + q + "Done" + q + ", data." + key + ", " + q + "success" + q + ");"
                : swal ? "swal(" + q + "Done" + q + ", data." + key + ", " + q + "success" + q + ");"
                : toastr ? "toastr.success(data." + key + ");" : "alert(data." + key + ");";
        String bad = swal2 ? "Swal.fire(" + q + "Error" + q + ", " + err + ", " + q + "error" + q + ");"
                : swal ? "swal(" + q + "Error" + q + ", " + err + ", " + q + "error" + q + ");"
                : toastr ? "toastr.error(" + err + ");" : "alert(" + err + ");";
        List<String> reload = reloads(g, page, q);
        boolean jsonEncode = count(ctl, "json_encode(") > count(ctl, "->json(");
        boolean inThen = plan.confirm && (swal2 || swal);
        String at = inThen ? i2 : i1;
        String a1 = at + unit;
        String a2 = a1 + unit;
        String ajax = at + "$.ajax({" + nl
                + a1 + "url: " + url + "," + nl
                + a1 + "type: " + q + "POST" + q + "," + nl
                + a1 + "data: " + data + "," + nl
                + (jsonEncode ? a1 + "dataType: " + q + "json" + q + "," + nl : "")
                + a1 + "success: function (data) {" + nl
                + a2 + ok + nl
                + String.join("", reload.stream().map(x -> a2 + x + nl).toArray(String[]::new))
                + a1 + "}," + nl
                + a1 + "error: function (xhr) {" + nl
                + a2 + bad + nl
                + a1 + "}" + nl
                + at + "});" + nl;
        String question = q + plan.label.replace(q, "\\" + q) + "?" + q;
        if (!plan.confirm) {
            b.append(ajax);
        } else if (swal2 || swal) {
            b.append(i1).append(swal2 ? "Swal.fire({" : "swal({").append(nl)
                    .append(i2).append("title: ").append(question).append(",").append(nl)
                    .append(i2).append("icon: ").append(q).append("warning").append(q).append(",").append(nl)
                    .append(i2).append(swal2 ? "showCancelButton: true" : "buttons: true").append(!swal2 && page.contains("dangerMode")
                    ? "," + nl + i2 + "dangerMode: true" : "").append(nl)
                    .append(i1).append(swal2 ? "}).then(function (result) {" : "}).then(function (ok) {").append(nl)
                    .append(i2).append(swal2 ? "if (!result.isConfirmed) {" : "if (!ok) {").append(nl)
                    .append(i3).append("return;").append(nl)
                    .append(i2).append("}").append(nl)
                    .append(ajax)
                    .append(i1).append("});").append(nl);
        } else {
            b.append(i1).append("if (!confirm(").append(question).append(")) {").append(nl)
                    .append(i2).append("return;").append(nl)
                    .append(i1).append("}").append(nl)
                    .append(ajax);
        }
        return b.append(indent).append("});").toString();
    }

    /**
     * How the new handler refreshes the grid: the template handler's reload (table.ajax.reload(), a call of the page's
     * refresh function), else the grid's DataTable found by its id.
     */
    List<String> reloads(Grid g, String page, String q) {
        List<String> out = new ArrayList<>();
        Matcher rl = Pattern.compile("((?:[\\w$]+|(?:\\$|jQuery)\\([^)]*\\)\\s*\\.\\s*DataTable\\(\\s*\\))\\s*\\.\\s*ajax\\s*\\.\\s*"
                + "reload\\([^;\\n]*?\\))\\s*;?").matcher(g.handlerText);
        while (rl.find()) {
            if (!out.contains(rl.group(1) + ";")) {
                out.add(rl.group(1) + ";");
            }
        }
        Matcher call = Pattern.compile("(?m)^[ \\t]*([A-Za-z_$][\\w$]*)\\(([^;\\n]*)\\)\\s*;").matcher(g.handlerText);
        while (call.find()) {
            Matcher def = Pattern.compile("function\\s+" + Pattern.quote(call.group(1)) + "\\s*\\(").matcher(page);
            if (def.find()) {
                int open = page.indexOf('{', def.end());
                int close = open < 0 ? -1 : PhpSource.matching(page, open);
                if (close > 0 && page.substring(open, close).contains("DataTable(")) {
                    String line = call.group().strip();
                    if (!out.contains(line)) {
                        out.add(line);
                    }
                }
            }
        }
        if (out.isEmpty()) {
            out.add((g.tableVar.isEmpty() ? "$(" + q + "#" + g.tableId + q + ").DataTable()" : g.tableVar) + ".ajax.reload(null, false);");
        }
        return out;
    }

    private static String jsIndentUnit(String js) {
        Matcher m = Pattern.compile("\\n([ \\t]+)\\S").matcher(js);
        int min = 99;
        boolean tab = false;
        while (m.find()) {
            String s = m.group(1);
            if (s.startsWith("\t")) {
                tab = true;
            } else {
                min = Math.min(min, s.length());
            }
        }
        if (tab) {
            return "\t";
        }
        int first = js.length() - js.stripLeading().length();
        return min == 99 ? "    " : " ".repeat(Math.max(2, Math.min(4, min - first > 0 ? min - first : min)));
    }

    private String addHandler(Grid g, Plan plan, String page) {
        int at;
        String indent;
        if (g.handlerEnd > 0) {
            at = g.handlerEnd;
            indent = indentOf(page, g.handlerStart);
        } else {
            at = g.initEnd;
            int semi = page.indexOf(';', at);
            at = semi < 0 ? at : semi + 1;
            indent = indentOf(page, g.initStart);
        }
        String nl = nlAt(page, Math.max(0, at - 1));
        return page.substring(0, at) + nl + indent + handlerCode(g, plan, page, indent, nl) + page.substring(at);
    }
}
