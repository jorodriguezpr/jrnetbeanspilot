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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 0.12.0: every route of a Laravel project with its URL, verbs, name, controller method, middleware and the file and
 * line that defines it, named or not. Read from the route files by rules (the application is not started): groups
 * with prefix(), name(), middleware(), controller() or an attribute array, route files required inside a group or
 * loaded with group(base_path(...)), resource routes, and the api prefix. A URL from a page finds its route.
 */
public final class RouteMap {

    /** One route. */
    public static final class Route {
        /** GET, POST, PUT, PATCH, DELETE, OPTIONS; "ANY" for Route::any. */
        public final List<String> verbs;
        /** The URL without the leading slash: "orders/{order}/edit"; "" for the home page. */
        public final String uri;
        public final String name;
        /** Short controller class name ("" for a closure or a view route). */
        public final String controller;
        /** Full controller class name when the route file imports it or names it in full, else "". */
        public final String controllerClass;
        /** The method; "__invoke" for an invokable controller; "" for a closure or a view route. */
        public final String method;
        public final List<String> middleware;
        public final String file;
        public final int line;
        /** The statement as written (one line, for the trace and for new routes in the same style). */
        public final String statement;

        Route(List<String> verbs, String uri, String name, String controller, String controllerClass, String method,
                List<String> middleware, String file, int line, String statement) {
            this.verbs = verbs;
            this.uri = uri;
            this.name = name;
            this.controller = controller;
            this.controllerClass = controllerClass;
            this.method = method;
            this.middleware = middleware;
            this.file = file;
            this.line = line;
            this.statement = statement;
        }

        /** "POST /orders/{order}". */
        public String label() {
            return String.join("|", verbs) + " /" + uri;
        }

        /** "OrderController@update", or "(closure)". */
        public String action() {
            return controller.isEmpty() ? (method.isEmpty() ? "(closure)" : method) : controller + "@" + method;
        }

        public boolean allows(String verb) {
            String v = verb == null ? "" : verb.toUpperCase(Locale.ROOT);
            return v.isEmpty() || verbs.contains("ANY") || verbs.contains(v) || v.equals("HEAD") && verbs.contains("GET");
        }
    }

    /** The group a statement is in. */
    private static final class Ctx {
        final String uri;
        final String name;
        final String controller;
        final String controllerClass;
        final List<String> middleware;

        Ctx(String uri, String name, String controller, String controllerClass, List<String> middleware) {
            this.uri = uri;
            this.name = name;
            this.controller = controller;
            this.controllerClass = controllerClass;
            this.middleware = middleware;
        }

        static final Ctx TOP = new Ctx("", "", "", "", List.of());
    }

    public final List<Route> routes = new ArrayList<>();
    private final Path root;
    private final Set<String> read = new LinkedHashSet<>();

    private RouteMap(Path root) {
        this.root = root;
    }

    /** Reads the routes of the project. */
    public static RouteMap of(Path root) {
        RouteMap m = new RouteMap(root);
        m.build();
        return m;
    }

    private void build() {
        // where the application loads its route files: bootstrap/app.php (Laravel 11+) or RouteServiceProvider
        for (String loader : new String[] {"bootstrap/app.php", "app/Providers/RouteServiceProvider.php"}) {
            String t = text(loader);
            if (t.isEmpty()) {
                continue;
            }
            Matcher api = Pattern.compile("api\\s*:\\s*__DIR__\\s*\\.\\s*['\"]/\\.\\./(routes/[\\w./-]+\\.php)['\"]").matcher(t);
            if (api.find()) {
                String prefix = "api";
                Matcher pre = Pattern.compile("apiPrefix\\s*:\\s*['\"]([^'\"]*)['\"]").matcher(t);
                if (pre.find()) {
                    prefix = pre.group(1).replaceAll("^/+|/+$", "");
                }
                readFile(api.group(1), new Ctx(prefix, "", "", "", List.of("api")));
            }
            Matcher web = Pattern.compile("web\\s*:\\s*__DIR__\\s*\\.\\s*['\"]/\\.\\./(routes/[\\w./-]+\\.php)['\"]").matcher(t);
            if (web.find()) {
                readFile(web.group(1), new Ctx("", "", "", "", List.of("web")));
            }
            loaders(loader, PhpSource.code(t));
        }
        if (!read.contains("routes/web.php")) {
            readFile("routes/web.php", new Ctx("", "", "", "", List.of("web")));
        }
        if (!read.contains("routes/api.php")) {
            readFile("routes/api.php", new Ctx("api", "", "", "", List.of("api")));
        }
        // route files not reached from the others (loaded some other way): read alone
        Path dir = root.resolve("routes");
        if (Files.isDirectory(dir)) {
            try (Stream<Path> s = Files.walk(dir, 3)) {
                s.filter(p -> p.toString().endsWith(".php")).sorted().forEach(p -> {
                    String rel = root.relativize(p).toString().replace('\\', '/');
                    if (!read.contains(rel) && !rel.equals("routes/console.php") && !rel.equals("routes/channels.php")) {
                        readFile(rel, Ctx.TOP);
                    }
                });
            } catch (IOException ex) {
                // what was read stays
            }
        }
    }

    private String text(String rel) {
        Path f = root.resolve(rel).normalize();
        if (!f.startsWith(root) || !Files.isRegularFile(f)) {
            return "";
        }
        try {
            return Files.readString(f, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            try {
                return new String(Files.readAllBytes(f), StandardCharsets.ISO_8859_1);
            } catch (IOException ex2) {
                return "";
            }
        }
    }

    private void readFile(String rel, Ctx ctx) {
        if (read.contains(rel) || read.size() > 200) {
            return;
        }
        String t = text(rel);
        if (t.isEmpty()) {
            return;
        }
        read.add(rel);
        statements(rel, PhpSource.code(t), t, ctx);
    }

    /** The route files that a loader (bootstrap/app.php, RouteServiceProvider) loads with group(base_path(...)). */
    private void loaders(String file, String code) {
        Matcher g = GROUP_LOAD.matcher(code);
        while (g.find()) {
            int hs = Math.max(Math.max(code.lastIndexOf(';', g.start()), code.lastIndexOf('{', g.start())),
                    code.lastIndexOf(',', g.start())) + 1;
            String head = code.substring(hs, g.start());
            readFile(g.group(1) != null ? g.group(1) : relTo(file, g.group(2)), group(head, Ctx.TOP, file));
        }
    }

    private static final Pattern GROUP_LOAD = Pattern.compile("->\\s*group\\(\\s*(?:base_path\\(\\s*['\"](routes/[\\w./-]+\\.php)"
            + "['\"]\\s*\\)|__DIR__\\s*\\.\\s*['\"]/?([\\w./-]+\\.php)['\"])");

    /**
     * The statements of a text: a group's closure is read with the group's prefixes; a route statement adds routes;
     * a require of a route file, or group(base_path(...)), reads that file in the group.
     */
    private void statements(String file, String code, String raw, Ctx ctx) {
        int i = 0;
        int start = 0;
        boolean grouped = false;
        int n = code.length();
        while (i < n) {
            char c = code.charAt(i);
            if (c == '\'' || c == '"') {
                i = PhpSource.stringEnd(code, i) + 1;
                continue;
            }
            if (c == '(' || c == '[') {
                int close = PhpSource.matching(code, i);
                if (close < 0) {
                    return;
                }
                // a group: Route::...->group(function () { ... }), Route::group([...], function () { ... }) or
                // ->group(base_path('routes/x.php'))
                String head = code.substring(start, i);
                if (c == '(' && head.matches("(?s).*(?:->|::)\\s*group\\s*")) {
                    String inside = code.substring(i + 1, close);
                    int fn = inside.indexOf('{');
                    Matcher load = LOAD.matcher(inside);
                    if (fn >= 0 && inside.substring(0, fn).matches("(?s).*\\b(?:function|fn)\\b.*")) {
                        int bodyOpen = i + 1 + fn;
                        int bodyClose = PhpSource.matching(code, bodyOpen);
                        if (bodyClose > 0) {
                            statements(file, part(code, bodyOpen + 1, bodyClose), raw, group(head + "(" + inside.substring(0, fn),
                                    ctx, file));
                        }
                        grouped = true;
                    } else if (load.find()) {
                        readFile(load.group(1) != null ? load.group(1) : relTo(file, load.group(2)), group(head + "(" + inside,
                                ctx, file));
                        grouped = true;
                    }
                }
                i = close + 1;
                continue;
            }
            if (c == '{') {
                // a block (if, foreach): its statements are read in the same group
                int close = PhpSource.matching(code, i);
                if (close > 0) {
                    statements(file, part(code, i + 1, close), raw, ctx);
                    i = close + 1;
                    start = i;
                    grouped = false;
                    continue;
                }
            }
            if (c == ';') {
                if (!grouped) {
                    statement(file, code.substring(start, i), raw, start, ctx);
                }
                grouped = false;
                start = i + 1;
            }
            i++;
        }
    }

    /** The text with everything outside [from, to) blanked (line breaks kept), so offsets and lines stay right. */
    private static String part(String code, int from, int to) {
        StringBuilder b = new StringBuilder(to);
        for (int k = 0; k < from; k++) {
            b.append(code.charAt(k) == '\n' ? '\n' : ' ');
        }
        b.append(code, from, to);
        return b.toString();
    }

    private static final Pattern LOAD = Pattern.compile("base_path\\(\\s*['\"](routes/[\\w./-]+\\.php)['\"]\\s*\\)"
            + "|__DIR__\\s*\\.\\s*['\"]/?([\\w./-]+\\.php)['\"]");
    private static final Pattern REQUIRE = Pattern.compile("^\\s*(?:require|include)(?:_once)?\\b");

    private static String relTo(String file, String path) {
        String dir = file.contains("/") ? file.substring(0, file.lastIndexOf('/')) : "";
        String p = path.replaceFirst("^/", "");
        while (p.startsWith("../")) {
            p = p.substring(3);
            dir = dir.contains("/") ? dir.substring(0, dir.lastIndexOf('/')) : "";
        }
        return dir.isEmpty() ? p : dir + "/" + p;
    }

    private static final Pattern PREFIX = Pattern.compile("(?:->|::)prefix\\(\\s*['\"]([^'\"]*)['\"]\\s*\\)"
            + "|['\"]prefix['\"]\\s*=>\\s*['\"]([^'\"]*)['\"]");
    private static final Pattern GROUP_NAME = Pattern.compile("(?:->|::)(?:name|as)\\(\\s*['\"]([^'\"]*)['\"]\\s*\\)"
            + "|['\"]as['\"]\\s*=>\\s*['\"]([^'\"]*)['\"]");
    private static final Pattern GROUP_CONTROLLER = Pattern.compile("(?:->|::)controller\\(\\s*([\\w\\\\]+)::class\\s*\\)"
            + "|['\"]controller['\"]\\s*=>\\s*([\\w\\\\]+)::class");
    private static final Pattern MIDDLEWARE = Pattern.compile("(?:->|::)middleware\\(\\s*(\\[[^\\]]*\\]|['\"][^'\"]*['\"])"
            + "|['\"]middleware['\"]\\s*=>\\s*(\\[[^\\]]*\\]|['\"][^'\"]*['\"])");

    private Ctx group(String head, Ctx ctx, String file) {
        String uri = ctx.uri;
        Matcher p = PREFIX.matcher(head);
        while (p.find()) {
            uri = join(uri, p.group(1) != null ? p.group(1) : p.group(2));
        }
        String name = ctx.name;
        Matcher g = GROUP_NAME.matcher(head);
        while (g.find()) {
            name += g.group(1) != null ? g.group(1) : g.group(2);
        }
        String ctl = ctx.controller;
        String ctlClass = ctx.controllerClass;
        Matcher c = GROUP_CONTROLLER.matcher(head);
        if (c.find()) {
            String full = c.group(1) != null ? c.group(1) : c.group(2);
            ctl = full.replaceFirst("^.*\\\\", "");
            ctlClass = full.contains("\\") ? full.replaceFirst("^\\\\", "") : PhpSource.uses(text(file)).getOrDefault(ctl, "");
        }
        List<String> mw = new ArrayList<>(ctx.middleware);
        mw.addAll(middleware(head));
        return new Ctx(uri, name, ctl, ctlClass, mw);
    }

    private static List<String> middleware(String st) {
        List<String> out = new ArrayList<>();
        Matcher m = MIDDLEWARE.matcher(st);
        while (m.find()) {
            String list = m.group(1) != null ? m.group(1) : m.group(2);
            Matcher q = Pattern.compile("['\"]([^'\"]+)['\"]|([\\w\\\\]+)::class").matcher(list);
            while (q.find()) {
                out.add(q.group(1) != null ? q.group(1) : q.group(2).replaceFirst("^.*\\\\", ""));
            }
        }
        return out;
    }

    private static String join(String a, String b) {
        String x = a.replaceAll("^/+|/+$", "");
        String y = b == null ? "" : b.replaceAll("^/+|/+$", "");
        return x.isEmpty() ? y : y.isEmpty() ? x : x + "/" + y;
    }

    private static final Pattern VERB = Pattern.compile("Route\\s*::\\s*(get|post|put|patch|delete|options|any|match|view|redirect"
            + "|permanentRedirect)\\s*\\(");
    private static final Pattern RESOURCE = Pattern.compile("Route\\s*::\\s*(resource|apiResource)\\s*\\(\\s*['\"]([\\w./{}-]+)['\"]"
            + "\\s*,\\s*([\\w\\\\]+)::class");
    private static final Pattern ACTION_ARRAY = Pattern.compile("^\\[\\s*([\\w\\\\]+)::class\\s*,\\s*['\"](\\w+)['\"]\\s*\\]$");
    private static final Pattern ACTION_STRING = Pattern.compile("^['\"]([\\w\\\\]+)@(\\w+)['\"]$");
    private static final Pattern INVOKABLE = Pattern.compile("^([\\w\\\\]+)::class$");
    private static final Pattern NAME = Pattern.compile("->\\s*name\\(\\s*['\"]([^'\"]+)['\"]\\s*\\)");
    private static final Pattern ONLY = Pattern.compile("->(only|except)\\(\\s*\\[?([^)\\]]*)");

    private void statement(String file, String st, String raw, int offset, Ctx ctx) {
        int lead = 0;
        while (lead < st.length() && Character.isWhitespace(st.charAt(lead))) {
            lead++;
        }
        int line = PhpSource.lineOf(raw, offset + lead);
        String one = raw.substring(Math.min(raw.length(), offset + lead), Math.min(raw.length(), offset + st.length()))
                .replaceAll("\\s+", " ").strip();
        if (REQUIRE.matcher(st).find()) {
            Matcher load = LOAD.matcher(st);
            if (load.find()) {
                readFile(load.group(1) != null ? load.group(1) : relTo(file, load.group(2)), ctx);
            }
            return;
        }
        Map<String, String> uses = null;
        Matcher r = RESOURCE.matcher(st);
        if (r.find()) {
            uses = PhpSource.uses(text(file));
            String base = r.group(2);
            String full = r.group(3);
            String ctl = full.replaceFirst("^.*\\\\", "");
            String ctlClass = full.contains("\\") ? full.replaceFirst("^\\\\", "") : uses.getOrDefault(ctl, "");
            String param = Inflector.singularSnake(base.replaceFirst("^.*[./]", ""));
            String uriBase = join(ctx.uri, base.replace('.', '/'));
            boolean api = r.group(1).equals("apiResource");
            String[][] all = {{"index", "GET", ""}, {"create", "GET", "/create"}, {"store", "POST", ""},
                {"show", "GET", "/{" + param + "}"}, {"edit", "GET", "/{" + param + "}/edit"},
                {"update", "PUT|PATCH", "/{" + param + "}"}, {"destroy", "DELETE", "/{" + param + "}"}};
            List<String> keep = new ArrayList<>();
            for (String[] a : all) {
                if (!api || !a[0].equals("create") && !a[0].equals("edit")) {
                    keep.add(a[0]);
                }
            }
            Matcher o = ONLY.matcher(st);
            while (o.find()) {
                List<String> named = new ArrayList<>();
                Matcher q = Pattern.compile("['\"](\\w+)['\"]").matcher(o.group(2));
                while (q.find()) {
                    named.add(q.group(1));
                }
                if (o.group(1).equals("only")) {
                    keep.retainAll(named);
                } else {
                    keep.removeAll(named);
                }
            }
            List<String> mw = new ArrayList<>(ctx.middleware);
            mw.addAll(middleware(st.substring(r.end())));
            for (String[] a : all) {
                if (keep.contains(a[0])) {
                    routes.add(new Route(List.of(a[1].split("\\|")), uriBase + a[2], ctx.name + base + "." + a[0], ctl, ctlClass,
                            a[0], mw, file, line, one));
                }
            }
            return;
        }
        Matcher v = VERB.matcher(st);
        if (!v.find()) {
            return;
        }
        List<String> args = PhpSource.args(st, v.end() - 1);
        if (args.isEmpty()) {
            return;
        }
        String verb = v.group(1).toLowerCase(Locale.ROOT);
        List<String> verbs = new ArrayList<>();
        int uriArg = 0;
        if (verb.equals("match")) {
            Matcher q = Pattern.compile("['\"](\\w+)['\"]").matcher(args.get(0));
            while (q.find()) {
                verbs.add(q.group(1).toUpperCase(Locale.ROOT));
            }
            uriArg = 1;
        } else if (verb.equals("any")) {
            verbs.add("ANY");
        } else if (verb.equals("view") || verb.contains("edirect")) {
            verbs.add("GET");
        } else {
            verbs.add(verb.toUpperCase(Locale.ROOT));
        }
        if (args.size() <= uriArg) {
            return;
        }
        String uriLit = PhpSource.literal(args.get(uriArg));
        if (uriLit == null) {
            return;
        }
        String uri = join(ctx.uri, uriLit);
        String ctl = "";
        String ctlClass = "";
        String method = "";
        String action = args.size() > uriArg + 1 ? args.get(uriArg + 1).strip() : "";
        Matcher aa = ACTION_ARRAY.matcher(action);
        Matcher as = ACTION_STRING.matcher(action);
        Matcher inv = INVOKABLE.matcher(action);
        String full = null;
        if (verb.equals("view")) {
            String view = PhpSource.literal(action);
            method = view == null ? "" : "view " + view;
        } else if (aa.find()) {
            full = aa.group(1);
            method = aa.group(2);
        } else if (as.find()) {
            full = as.group(1);
            method = as.group(2);
        } else if (inv.find()) {
            full = inv.group(1);
            method = "__invoke";
        } else if (PhpSource.literal(action) != null && !ctx.controller.isEmpty()) {
            ctl = ctx.controller;
            ctlClass = ctx.controllerClass;
            method = PhpSource.literal(action);
        }
        if (full != null) {
            uses = PhpSource.uses(text(file));
            ctl = full.replaceFirst("^.*\\\\", "");
            ctlClass = full.contains("\\") ? full.replaceFirst("^\\\\", "") : uses.getOrDefault(ctl, "");
        }
        String rest = st.substring(PhpSource.matching(st, v.end() - 1) + 1);
        String name = "";
        Matcher nm = NAME.matcher(rest);
        while (nm.find()) {
            name = nm.group(1);
        }
        List<String> mw = new ArrayList<>(ctx.middleware);
        mw.addAll(middleware(rest));
        routes.add(new Route(verbs, uri, name.isEmpty() ? "" : ctx.name + name, ctl, ctlClass, method, mw, file, line, one));
    }

    // ---------------------------------------------------------------- finding

    /** The route of this name, or null. */
    public Route named(String name) {
        for (Route r : routes) {
            if (r.name.equals(name)) {
                return r;
            }
        }
        return null;
    }

    /**
     * The routes a URL from a page reaches, best first: the verb matches, then fixed parts before parameters. The
     * URL may hold "{}" where a page adds a value ("orders/{}/edit"); a host, query and fragment are ignored.
     */
    public List<Route> match(String url, String verb) {
        String u = path(url);
        List<Route> exact = new ArrayList<>();
        List<Route> otherVerb = new ArrayList<>();
        for (Route r : routes) {
            if (matches(r.uri, u)) {
                (r.allows(verb) ? exact : otherVerb).add(r);
            }
        }
        exact.sort((a, b) -> fixed(b.uri) - fixed(a.uri));
        otherVerb.sort((a, b) -> fixed(b.uri) - fixed(a.uri));
        exact.addAll(otherVerb);
        return exact;
    }

    /** The path of a URL without host, query, fragment and the slashes at its ends. */
    public static String path(String url) {
        String u = url == null ? "" : url.strip();
        u = u.replaceFirst("^(?i)(?:https?:)?//[^/]+", "").replaceFirst("[?#].*$", "");
        return u.replaceAll("^/+|/+$", "").replaceAll("/{2,}", "/");
    }

    private static int fixed(String uri) {
        int n = 0;
        for (String s : uri.split("/")) {
            if (!s.startsWith("{")) {
                n++;
            }
        }
        return n;
    }

    static boolean matches(String uri, String url) {
        String[] a = uri.isEmpty() ? new String[0] : uri.split("/");
        String[] b = url.isEmpty() ? new String[0] : url.split("/");
        int i = 0;
        int j = 0;
        while (i < a.length && j < b.length) {
            String p = a[i];
            String s = b[j];
            if (p.startsWith("{")) {
                if (p.contains("?") || p.contains(".*") || !s.isEmpty()) {
                    i++;
                    j++;
                    continue;
                }
                return false;
            }
            if (s.equals("{}")) {
                // the page adds a value here that may be this fixed part
                i++;
                j++;
                continue;
            }
            if (s.contains("{}")) {
                String re = Pattern.quote(s).replace("{}", "\\E.*\\Q");
                if (!p.matches(re)) {
                    return false;
                }
            } else if (!p.equalsIgnoreCase(s)) {
                return false;
            }
            i++;
            j++;
        }
        while (i < a.length && a[i].startsWith("{") && a[i].contains("?")) {
            i++;
        }
        // a value added at the end may hold more than one part ("'/files/' + path")
        if (j < b.length && b[b.length - 1].equals("{}") && i == a.length && j == b.length - 1) {
            return false;
        }
        return i == a.length && j == b.length;
    }

    /** The route URLs closest to a URL that reaches none (typos, a missing or extra part), best first. */
    public List<String> closest(String url, int max) {
        String u = path(url).replace("{}", "x").toLowerCase(Locale.ROOT);
        List<String[]> scored = new ArrayList<>();
        for (Route r : routes) {
            String l = r.uri.replaceAll("\\{[^}]*\\}", "x").toLowerCase(Locale.ROOT);
            int d = distance(u, l);
            if (d <= Math.max(2, u.length() / 4) && scored.stream().noneMatch(s -> s[0].equals(r.uri))) {
                scored.add(new String[] {r.uri, String.valueOf(d)});
            }
        }
        scored.sort((a, b) -> Integer.parseInt(a[1]) - Integer.parseInt(b[1]));
        List<String> out = new ArrayList<>();
        for (String[] s : scored) {
            if (out.size() < max) {
                out.add("/" + s[0]);
            }
        }
        return out;
    }

    static int distance(String a, String b) {
        if (Math.abs(a.length() - b.length()) > 12) {
            return 99;
        }
        int[] prev = new int[b.length() + 1];
        int[] cur = new int[b.length() + 1];
        for (int j = 0; j <= b.length(); j++) {
            prev[j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            cur[0] = i;
            for (int j = 1; j <= b.length(); j++) {
                int c = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                cur[j] = Math.min(Math.min(cur[j - 1] + 1, prev[j] + 1), prev[j - 1] + c);
            }
            int[] x = prev;
            prev = cur;
            cur = x;
        }
        return prev[b.length()];
    }

    /** Inflector access for resource parameters. */
    static final class Inflector {
        private Inflector() {
        }

        static String singularSnake(String word) {
            String s = net.microrepair.jrnetbeanspilot.laravel.expert.Inflector.singular(word.replace('-', '_'));
            return s.isEmpty() ? word : s;
        }
    }
}
