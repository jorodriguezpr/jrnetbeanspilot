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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.microrepair.jrnetbeanspilot.laravel.expert.AccessConfig;
import net.microrepair.jrnetbeanspilot.laravel.expert.AppKit;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelIndex;

/**
 * 0.17.0: the App map: every route grouped by the first part of its URL, with its controller method, the views it
 * shows, the models it uses, its middleware and who may open it (Routes &amp; Access); the models and who uses them;
 * the views no route or view opens. Warnings: a route that changes data that guests can send, a controller or
 * method that is not there. Made by reading the files (no AI).
 */
public final class AppMap {

    /**
     * 0.18.0: the files the plugin makes again (they carry its stamp): fine, or changed by hand outside their keep
     * blocks (then the plugin keeps them as they are instead of making them again).
     */
    static void generated(AppMap m, java.nio.file.Path root) {
        List<String> ok = new ArrayList<>();
        List<String> changed = new ArrayList<>();
        for (String dir : List.of("app", "resources/views", "tests")) {
            java.nio.file.Path d = root.resolve(dir);
            if (!java.nio.file.Files.isDirectory(d)) {
                continue;
            }
            try (java.util.stream.Stream<java.nio.file.Path> files = java.nio.file.Files.walk(d)) {
                for (java.nio.file.Path f : (Iterable<java.nio.file.Path>) files.sorted()::iterator) {
                    if (!f.toString().endsWith(".php")) {
                        continue;
                    }
                    String text = java.nio.file.Files.readString(f, java.nio.charset.StandardCharsets.UTF_8);
                    if (net.microrepair.jrnetbeanspilot.laravel.expert.Regen.stampOf(text).isEmpty()) {
                        continue;
                    }
                    String rel = root.relativize(f).toString().replace('\\', '/');
                    (net.microrepair.jrnetbeanspilot.laravel.expert.Regen.changedByHand(text) ? changed : ok).add(rel);
                }
            } catch (java.io.IOException | RuntimeException ex) {
                // what was read
            }
        }
        if (ok.isEmpty() && changed.isEmpty()) {
            return;
        }
        m.add("section", "Generated files (" + (ok.size() + changed.size()) + "): made again by the plugin, your code kept in their keep blocks", 0, "", 0);
        for (String f : changed) {
            m.add("warning", f + "  (changed outside its @jrpilot-keep blocks: the plugin will not make it again)", 1, f, 1);
        }
        for (String f : ok) {
            m.add("info", f, 1, f, 1);
        }
    }

    /** One line of the map. kind: section, route, model, view, info, warning, error. */
    public static final class Entry {
        public final String kind;
        public final String text;
        public final int depth;
        public final String file;
        public final int line;

        Entry(String kind, String text, int depth, String file, int line) {
            this.kind = kind;
            this.text = text;
            this.depth = depth;
            this.file = file;
            this.line = line;
        }
    }

    /** A page rule the access matrix offers: a route name, a pattern (orders.*) or a URL pattern. */
    public static final class Page {
        public final String pattern;
        public final String url;
        public final int routes;

        Page(String pattern, String url, int routes) {
            this.pattern = pattern;
            this.url = url;
            this.routes = routes;
        }
    }

    public final List<Entry> entries = new ArrayList<>();
    public String summary = "";
    public int warnings;
    public int errors;

    private AppMap() {
    }

    private static final Pattern VIEW = Pattern.compile("(?:\\bview|View::make|->view|Inertia::render|inertia)\\(\\s*['\"]([\\w./:-]+)['\"]");
    private static final Pattern VIEW_ROUTE = Pattern.compile("Route\\s*::\\s*view\\s*\\(\\s*['\"][^'\"]*['\"]\\s*,\\s*['\"]([\\w./-]+)['\"]");
    private static final Pattern GUARD = Pattern.compile("^(?:auth(?::.*)?|can:.*|verified|signed|password\\.confirm|role:.*|permission:.*"
            + "|role_or_permission:.*|abilities:.*|ability:.*|guest)$");
    private static final Pattern NOT_A_PAGE = Pattern.compile("(?i)(?:^|[./-])(?:data|options|export|print|json|preview|run|bulk|bulk-delete"
            + "|search|field|download|upload|callback|webhook)(?:$|[./-])");

    /** True when the route is a page a person opens (GET, no value needed in the URL, not data for a script). */
    public static boolean isPage(RouteMap.Route r) {
        if (!(r.verbs.contains("GET") || r.verbs.contains("ANY")) || r.uri.matches(".*\\{[^}?]+}.*")) {
            return false;
        }
        if (r.uri.startsWith("api/") || r.uri.equals("api") || r.uri.equals("up") || r.uri.startsWith("sanctum/")
                || r.uri.startsWith("_") || r.uri.startsWith("storage/") || r.uri.startsWith("livewire")) {
            return false;
        }
        String last = r.uri.contains("/") ? r.uri.substring(r.uri.lastIndexOf('/') + 1) : r.uri;
        return !NOT_A_PAGE.matcher(last).find() && !NOT_A_PAGE.matcher(r.name == null ? "" : r.name.replaceAll("^.*\\.", ".")).find();
    }

    /** The pages a menu can link to: named pages, in route order. */
    public static List<RouteMap.Route> menuPages(RouteMap routes) {
        List<RouteMap.Route> out = new ArrayList<>();
        Set<String> seen = new LinkedHashSet<>();
        for (RouteMap.Route r : routes.routes) {
            if (isPage(r) && r.name != null && !r.name.isEmpty() && seen.add(r.name) && !AccessConfig.OPEN.stream()
                    .anyMatch(o -> AppKit.strIs(o, r.name))) {
                out.add(r);
            }
        }
        return out;
    }

    /**
     * The rows of the access matrix: routes whose names share a prefix as one row (orders.*), other named routes by
     * name, routes without a name by URL (/reports/*). The rules the config already has come first.
     */
    public static List<Page> accessPages(RouteMap routes, AccessConfig c) {
        Map<String, List<RouteMap.Route>> byPrefix = new LinkedHashMap<>();
        for (RouteMap.Route r : routes.routes) {
            if (r.uri.startsWith("api/") || r.uri.equals("up") || r.name != null && c != null && c.isOpen(r.name)) {
                continue;
            }
            String key;
            if (r.name != null && !r.name.isEmpty()) {
                key = r.name.contains(".") ? r.name.substring(0, r.name.lastIndexOf('.')) + ".*" : r.name;
            } else {
                key = "/" + r.uri.replaceAll("\\{[^}]*}", "*");
            }
            byPrefix.computeIfAbsent(key, k -> new ArrayList<>()).add(r);
        }
        List<Page> out = new ArrayList<>();
        Set<String> done = new LinkedHashSet<>();
        if (c != null) {
            for (String pattern : c.pages.keySet()) {
                List<RouteMap.Route> rs = new ArrayList<>();
                for (RouteMap.Route r : routes.routes) {
                    if (pattern.startsWith("/") ? AppKit.strIs(pattern, "/" + r.uri)
                            : AppKit.strIs(pattern, r.name)) {
                        rs.add(r);
                    }
                }
                out.add(new Page(pattern, rs.isEmpty() ? "(no route matches now)" : url(rs), rs.size()));
                done.add(pattern);
            }
        }
        for (Map.Entry<String, List<RouteMap.Route>> e : byPrefix.entrySet()) {
            String key = e.getKey();
            List<RouteMap.Route> rs = e.getValue();
            if (key.endsWith(".*") && rs.size() == 1) {
                key = rs.get(0).name;
            }
            if (done.add(key)) {
                out.add(new Page(key, url(rs), rs.size()));
            }
        }
        return out;
    }

    private static String url(List<RouteMap.Route> rs) {
        for (RouteMap.Route r : rs) {
            if (r.verbs.contains("GET") && !r.uri.contains("{")) {
                return "/" + r.uri + (rs.size() > 1 ? "  (+" + (rs.size() - 1) + ")" : "");
            }
        }
        return "/" + rs.get(0).uri + (rs.size() > 1 ? "  (+" + (rs.size() - 1) + ")" : "");
    }

    /** The map of the project. {@code access}: config/jraccess.php when there (else null); {@code menu}: the route names of the menu (null: no menu). */
    public static AppMap of(RadProject rp, AccessConfig access, Set<String> menu) {
        AppMap m = new AppMap();
        RouteMap routes = rp.routes();
        Map<String, QueryScanner.ModelInfo> models = rp.models();
        Map<String, Set<String>> modelUsers = new TreeMap<>();
        Set<String> viewsUsed = new LinkedHashSet<>();
        Map<String, String> classText = new HashMap<>();

        // routes, grouped by the first part of the URL
        Map<String, List<RouteMap.Route>> groups = new TreeMap<>();
        for (RouteMap.Route r : routes.routes) {
            String first = r.uri.isEmpty() ? "/" : "/" + r.uri.split("/")[0];
            groups.computeIfAbsent(first, k -> new ArrayList<>()).add(r);
        }
        int pages = 0;
        m.add("section", "Pages and routes (" + routes.routes.size() + ")", 0, "", 0);
        for (Map.Entry<String, List<RouteMap.Route>> g : groups.entrySet()) {
            m.add("section", g.getKey() + "  (" + g.getValue().size() + (g.getValue().size() == 1 ? " route)" : " routes)"), 1,
                    g.getValue().get(0).file, g.getValue().get(0).line);
            for (RouteMap.Route r : g.getValue()) {
                if (isPage(r)) {
                    pages++;
                }
                StringBuilder t = new StringBuilder();
                t.append(r.label()).append("  ->  ").append(r.action());
                if (r.name != null && !r.name.isEmpty()) {
                    t.append("  [").append(r.name).append("]");
                }
                String file = r.file;
                int line = r.line;
                List<String> views = new ArrayList<>();
                List<String> used = new ArrayList<>();
                Matcher vr = VIEW_ROUTE.matcher(r.statement == null ? "" : r.statement);
                if (vr.find()) {
                    views.add(vr.group(1));
                }
                String problem = "";
                if (!r.controller.isEmpty()) {
                    String cf = rp.classFile(r.controllerClass, r.controller);
                    if (cf.isEmpty()) {
                        problem = "error:the controller " + r.controller + " is not in app/";
                    } else {
                        String php = classText.computeIfAbsent(cf, rp::text);
                        MethodText.Part part = MethodText.find(php, r.method);
                        if (part == null) {
                            problem = "warning:" + r.controller + " has no method " + r.method + " (inherited, or missing)";
                            file = cf;
                            line = 1;
                        } else {
                            file = cf;
                            line = part.line;
                            Matcher v = VIEW.matcher(part.text);
                            while (v.find()) {
                                if (!views.contains(v.group(1))) {
                                    views.add(v.group(1));
                                }
                            }
                            for (String model : models.keySet()) {
                                if (Pattern.compile("\\b" + Pattern.quote(model) + "\\s*(?:::|\\$)").matcher(part.text).find()) {
                                    used.add(model);
                                    modelUsers.computeIfAbsent(model, k -> new LinkedHashSet<>()).add(r.controller);
                                }
                            }
                        }
                    }
                }
                viewsUsed.addAll(views);
                if (!views.isEmpty()) {
                    t.append("  ·  view ").append(String.join(", ", views));
                }
                if (!used.isEmpty()) {
                    t.append("  ·  ").append(String.join(", ", used));
                }
                List<String> mw = new ArrayList<>(r.middleware);
                mw.remove("web");
                if (!mw.isEmpty()) {
                    t.append("  ·  ").append(String.join(", ", mw));
                }
                if (access != null) {
                    t.append("  ·  opens: ").append(access.who(r.name, r.uri));
                }
                if (menu != null && r.name != null && menu.contains(r.name)) {
                    t.append("  ·  in the menu");
                }
                m.add("route", t.toString(), 2, file, line);
                if (!problem.isEmpty()) {
                    m.add(problem.substring(0, problem.indexOf(':')), problem.substring(problem.indexOf(':') + 1), 3, file, line);
                }
                boolean writes = r.verbs.stream().anyMatch(v -> v.matches("POST|PUT|PATCH|DELETE|ANY"));
                boolean guarded = r.middleware.stream().anyMatch(x -> GUARD.matcher(x.strip()).matches());
                if (writes && !guarded && (access == null || access.guestOpens(r.name, r.uri))
                        && !(r.name != null && r.name.matches("(?:login|logout|register|password\\..*|verification\\..*)"))) {
                    m.add("warning", "guests (no login) can send this " + String.join("|", r.verbs) + ": add the auth middleware"
                            + (access == null ? " or limit it with Routes & Access" : " or a rule in Routes & Access"), 3, r.file, r.line);
                }
            }
        }

        // models
        m.add("section", "Models (" + models.size() + ")", 0, "", 0);
        for (Map.Entry<String, QueryScanner.ModelInfo> e : new TreeMap<>(models).entrySet()) {
            String model = e.getKey();
            LaravelIndex.Model im = rp.index.models.get(model);
            String file = im == null ? "" : im.file;
            String php = file.isEmpty() ? "" : rp.text(file);
            List<String> flags = new ArrayList<>();
            if (Pattern.compile("(?m)^\\s*use\\s+[\\w\\\\, ]*\\bAudited\\b").matcher(php).find()) {
                flags.add("audited");
            }
            if (Pattern.compile("(?m)^\\s*use\\s+[\\w\\\\, ]*\\bOwnedByUser\\b").matcher(php).find()) {
                flags.add("kept per user");
            }
            if (Pattern.compile("(?m)^\\s*use\\s+[\\w\\\\, ]*\\bSoftDeletes\\b").matcher(php).find()) {
                flags.add("soft deletes");
            }
            Set<String> users = modelUsers.getOrDefault(model, Set.of());
            m.add("model", model + "  ·  table " + e.getValue().table + (flags.isEmpty() ? "" : "  ·  " + String.join(", ", flags))
                    + "  ·  " + (users.isEmpty() ? "no route's controller uses it" : "used by " + String.join(", ", users)), 1, file, 1);
        }

        // views no route or view opens
        List<String> allViews = rp.files("resources/views", ".blade.php", 5000);
        StringBuilder refs = new StringBuilder();
        for (String f : rp.files("app", ".php", 5000)) {
            refs.append(classText.computeIfAbsent(f, rp::text)).append('\n');
        }
        for (String f : rp.files("routes", ".php", 200)) {
            refs.append(rp.text(f)).append('\n');
        }
        Map<String, String> bladeText = new HashMap<>();
        for (String f : allViews) {
            bladeText.put(f, rp.text(f));
        }
        List<String> unused = new ArrayList<>();
        for (String f : allViews) {
            String v = RadProject.viewName(f);
            if (v.isEmpty() || v.matches("(?:layouts|components|vendor|errors|mail|emails|notifications|pagination|livewire|flux|partials?)(?:\\..*)?")
                    || viewsUsed.contains(v)) {
                continue;
            }
            Pattern ref = Pattern.compile("['\"]" + Pattern.quote(v) + "['\"]|['\"]" + Pattern.quote(v.replace('.', '/')) + "['\"]");
            boolean found = ref.matcher(refs).find();
            for (Map.Entry<String, String> b : bladeText.entrySet()) {
                if (found) {
                    break;
                }
                found = !b.getKey().equals(f) && ref.matcher(b.getValue()).find();
            }
            if (!found) {
                unused.add(f);
            }
        }
        m.add("section", "Views (" + allViews.size() + "): " + (unused.isEmpty() ? "every view is opened by a route or another view"
                : unused.size() + " not opened by any route or view"), 0, "", 0);
        for (String f : unused) {
            m.add("info", RadProject.viewName(f) + "  (not opened by any route, controller or view)", 1, f, 1);
        }

        // the menu
        if (menu != null) {
            List<String> missing = new ArrayList<>();
            for (RouteMap.Route r : menuPages(routes)) {
                if (!menu.contains(r.name)) {
                    missing.add(r.name);
                }
            }
            m.add("section", "Menu: " + menu.size() + " links" + (missing.isEmpty() ? "" : "; pages not in it: " + String.join(", ", missing)), 0,
                    "config/jrmenu.php", 1);
            for (String name : menu) {
                if (routes.named(name) == null) {
                    m.add("warning", "the menu links to " + name + ", which is not a route now (it is left out)", 1, "config/jrmenu.php", 1);
                }
            }
        }
        generated(m, rp.root);
        if (access == null) {
            m.add("info", "Routes & Access is not set up: every page is open to whoever reaches it (except what the auth middleware guards).", 0, "", 0);
        }

        for (Entry e : m.entries) {
            if (e.kind.equals("warning")) {
                m.warnings++;
            } else if (e.kind.equals("error")) {
                m.errors++;
            }
        }
        m.summary = pages + " pages, " + routes.routes.size() + " routes, " + models.size() + " models, " + allViews.size() + " views"
                + (m.errors > 0 ? "; " + m.errors + (m.errors == 1 ? " error" : " errors") : "")
                + (m.warnings > 0 ? "; " + m.warnings + (m.warnings == 1 ? " warning" : " warnings") : "");
        return m;
    }

    private void add(String kind, String text, int depth, String file, int line) {
        entries.add(new Entry(kind, text, depth, file == null ? "" : file, line));
    }

    /** The map as Markdown (for Copy and for a file). */
    public String markdown(String app) {
        StringBuilder b = new StringBuilder("# App map: ").append(app).append("\n\n").append(summary).append("\n\n");
        for (Entry e : entries) {
            if (e.kind.equals("section") && e.depth == 0) {
                b.append("\n## ").append(e.text).append("\n\n");
            } else if (e.kind.equals("section")) {
                b.append("\n### ").append(e.text).append("\n\n");
            } else {
                b.append("  ".repeat(Math.max(0, e.depth - (e.kind.equals("route") ? 2 : 1)))).append("- ")
                        .append(e.kind.equals("warning") ? "WARNING: " : e.kind.equals("error") ? "ERROR: " : "")
                        .append(e.text.replace("|", "\\|"))
                        .append(e.file.isEmpty() ? "" : "  (" + e.file + (e.line > 0 ? ":" + e.line : "") + ")").append('\n');
            }
        }
        return b.toString();
    }
}
