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
import java.util.Map;

/**
 * 0.18.0: the Dashboard builder: numbers (with the change from the period before), charts by month, day or by a
 * column, the latest records and saved queries, kept in config/jrdashboard.php and shown by one page. The widgets read
 * through their models, so record ownership applies.
 */
public final class DashboardGenerator extends AppKit {

    public static final String FILE = "config/jrdashboard.php";
    public static final List<String> TYPES = List.of("stat", "chart", "list", "query");
    public static final List<String> MEASURES = List.of("count", "sum", "avg", "min", "max");
    public static final List<String> PERIODS = List.of("all", "today", "week", "month", "year", "7d", "30d", "90d");
    public static final List<String> CHARTS = List.of("bar", "line", "pie", "doughnut");
    public static final List<String> FORMATS = List.of("number", "money", "decimal", "percent");

    /** One widget. */
    public static final class Widget {
        public String type = "stat";
        public String label = "";
        public String model = "";
        public String measure = "count";
        public String column = "";
        public String date = "created_at";
        public String period = "all";
        public boolean compare;
        public String format = "number";
        /** chart: month, day, or a column. */
        public String by = "month";
        public String chart = "bar";
        public int months = 12;
        public int limit = 10;
        public final List<String> columns = new ArrayList<>();
        public String order = "";
        public String link = "";
        public int width = 1;
        /** [column, operator, value]. */
        public final List<String[]> where = new ArrayList<>();
        public String query = "";
        public String labelColumn = "";
        public String valueColumn = "";
        public final List<String> roles = new ArrayList<>();

        public Widget() {
        }

        public Widget(String type, String label) {
            this.type = type;
            this.label = label;
            this.width = type.equals("stat") ? 1 : 2;
            this.chart = type.equals("query") ? "table" : "bar";
            this.limit = type.equals("list") ? 5 : 10;
        }

        public Widget copy() {
            Widget w = new Widget();
            w.type = type;
            w.label = label;
            w.model = model;
            w.measure = measure;
            w.column = column;
            w.date = date;
            w.period = period;
            w.compare = compare;
            w.format = format;
            w.by = by;
            w.chart = chart;
            w.months = months;
            w.limit = limit;
            w.columns.addAll(columns);
            w.order = order;
            w.link = link;
            w.width = width;
            for (String[] f : where) {
                w.where.add(f.clone());
            }
            w.query = query;
            w.labelColumn = labelColumn;
            w.valueColumn = valueColumn;
            w.roles.addAll(roles);
            return w;
        }

        @Override
        public String toString() {
            return describe();
        }

        /** A line for the list of the dialog. */
        public String describe() {
            switch (type) {
                case "stat":
                    return label + "  -  " + measure + (column.isEmpty() || measure.equals("count") ? "" : " of " + column) + " of " + model
                            + (period.equals("all") ? "" : ", " + period) + (compare ? ", vs. before" : "");
                case "chart":
                    return label + "  -  " + chart + " chart: " + measure + (column.isEmpty() || measure.equals("count") ? "" : " of " + column)
                            + " of " + model + " by " + by;
                case "list":
                    return label + "  -  latest " + limit + " " + model + ": " + String.join(", ", columns);
                default:
                    return label + "  -  query " + query + " as " + chart;
            }
        }
    }

    public static final class Spec {
        public String title = "Dashboard";
        public String url = "/dashboard";
        /** Only for logged-in users (the auth middleware). */
        public boolean auth = true;
        public final List<Widget> widgets = new ArrayList<>();
        /** Put a link in the menu (config/jrmenu.php) when the app has one. */
        public boolean menu = true;
        public boolean tests = true;
    }

    private final Spec s;
    private final AppData data;
    /** URLs already taken by other routes (without the leading /). */
    private final List<String> taken;

    public DashboardGenerator(LaravelProfile p, AppData data, Spec s, List<String> taken) {
        super(p);
        this.s = s;
        this.data = data;
        this.taken = taken == null ? List.of() : taken;
    }

    // ---------------------------------------------------------------- reading the current dashboard

    public static Spec current(LaravelProfile p, String routes) {
        Spec s = new Spec();
        String text = p.read(FILE);
        Map<String, Object> m = map(phpReturn(text));
        s.title = str(m.get("title"), "Dashboard");
        for (Object o : list(m.get("widgets"))) {
            Map<String, Object> x = map(o);
            Widget w = new Widget();
            w.type = str(x.get("type"), "stat");
            w.label = str(x.get("label"), "");
            w.model = str(x.get("model"), "");
            w.measure = str(x.get("measure"), "count");
            w.column = str(x.get("column"), "");
            w.date = str(x.get("date"), "created_at");
            w.period = str(x.get("period"), "all");
            w.compare = Boolean.TRUE.equals(x.get("compare"));
            w.format = str(x.get("format"), "number");
            w.by = str(x.get("by"), "month");
            w.chart = str(x.get("chart"), w.type.equals("query") ? "table" : "bar");
            w.months = num(x.get(w.by.equals("day") ? "days" : "months"), 12);
            w.limit = num(x.get("limit"), w.type.equals("list") ? 5 : 10);
            for (Object c : list(x.get("columns"))) {
                w.columns.add(String.valueOf(c));
            }
            w.order = str(x.get("order"), "");
            w.link = str(x.get("link"), "");
            w.width = num(x.get("width"), 1);
            for (Object f : list(x.get("where"))) {
                List<Object> l = list(f);
                if (l.size() >= 2) {
                    w.where.add(new String[]{str(l.get(0), ""), str(l.get(1), "="), l.size() > 2 ? str(l.get(2), "") : ""});
                }
            }
            w.query = str(x.get("query"), "");
            w.labelColumn = str(x.get("labelColumn"), "");
            w.valueColumn = str(x.get("valueColumn"), "");
            for (Object r : list(x.get("roles"))) {
                w.roles.add(String.valueOf(r));
            }
            s.widgets.add(w);
        }
        java.util.regex.Matcher u = java.util.regex.Pattern.compile("Route::(?:middleware\\(([^)]*)\\)->)?get\\('([^']*)',\\s*\\[\\\\App\\\\Http\\\\Controllers\\\\JrDashboardController::class, 'index'\\]")
                .matcher(routes == null ? "" : routes);
        if (u.find()) {
            s.url = u.group(2);
            s.auth = u.group(1) != null && u.group(1).contains("auth");
        } else {
            s.auth = p.auth;
        }
        return s;
    }

    private static int num(Object o, int dflt) {
        try {
            return o == null ? dflt : Integer.parseInt(String.valueOf(o).strip());
        } catch (NumberFormatException ex) {
            return dflt;
        }
    }

    /** The URL a new dashboard gets: /dashboard, or /overview when /dashboard is another page (Breeze's). */
    public static String freeUrl(List<String> taken) {
        for (String u : List.of("dashboard", "overview", "board", "home/dashboard")) {
            if (!taken.contains(u)) {
                return "/" + u;
            }
        }
        return "/jr-dashboard";
    }

    // ---------------------------------------------------------------- suggestions

    /** A first dashboard from the app's models: a count per model, a chart by month, the latest records of the first one. */
    public static List<Widget> suggest(AppData data) {
        List<Widget> out = new ArrayList<>();
        List<AppData.Source> models = data.withModels();
        models.removeIf(x -> x.model.equals("User"));
        for (AppData.Source m : models) {
            if (out.size() >= 4) {
                break;
            }
            Widget w = new Widget("stat", MenuBuilder.labelOf(m.table));
            w.model = m.model;
            if (m.col("created_at") != null) {
                w.period = "month";
                w.compare = true;
                w.label = MenuBuilder.labelOf(m.table) + " this month";
            }
            out.add(w);
        }
        List<AppData.Source> byMoney = new ArrayList<>(models);
        byMoney.sort(java.util.Comparator.comparing(m -> money(m) == null));
        for (AppData.Source m : byMoney) {
            AppData.Col money = money(m);
            if (m.col("created_at") != null) {
                Widget c = new Widget("chart", (money != null ? "Total " + money.name.replace('_', ' ') + " of " : "")
                        + MenuBuilder.labelOf(m.table).toLowerCase(Locale.ROOT) + " per month");
                c.label = c.label.substring(0, 1).toUpperCase(Locale.ROOT) + c.label.substring(1);
                c.model = m.model;
                if (money != null) {
                    c.measure = "sum";
                    c.column = money.name;
                    c.format = "money";
                }
                out.add(c);
                break;
            }
        }
        for (AppData.Source m : models) {
            AppData.Col group = m.cols.stream().filter(c -> c.type.equals("enum") || c.name.matches("(?i)status|state|type|category|estado|tipo"))
                    .findFirst().orElse(null);
            if (group != null) {
                Widget c = new Widget("chart", MenuBuilder.labelOf(m.table) + " by " + group.name.replace('_', ' '));
                c.model = m.model;
                c.by = group.name;
                c.chart = "doughnut";
                c.limit = 8;
                out.add(c);
                break;
            }
        }
        if (!models.isEmpty()) {
            AppData.Source m = byMoney.get(0);
            Widget l = new Widget("list", "Latest " + MenuBuilder.labelOf(m.table).toLowerCase(Locale.ROOT));
            l.model = m.model;
            for (AppData.Col c : m.cols) {
                if (l.columns.size() < 4 && !c.name.equals(m.key) && !c.name.matches("(?i).*(password|token|_at|secret).*") && !c.type.matches("text|json")) {
                    l.columns.add(c.name);
                }
            }
            if (m.col("created_at") != null) {
                l.order = "created_at";
            }
            out.add(l);
        }
        return out;
    }

    private static AppData.Col money(AppData.Source m) {
        return m.cols.stream().filter(c -> c.numeric() && c.name.matches("(?i).*(total|amount|price|cost|balance|monto|importe|precio).*"))
                .findFirst().orElse(null);
    }

    // ---------------------------------------------------------------- checks

    public String problem() {
        if (s.title.isBlank()) {
            return "The dashboard needs a title.";
        }
        String u = s.url.strip();
        if (!u.matches("/[A-Za-z0-9_\\-/]+")) {
            return "The dashboard's URL must start with / (for example /dashboard).";
        }
        String bare = u.replaceAll("^/+|/+$", "");
        if (taken.contains(bare)) {
            return "/" + bare + " is already another page of the app: choose another URL (such as " + freeUrl(taken) + ").";
        }
        for (Widget w : s.widgets) {
            String name = "\"" + (w.label.isBlank() ? w.type : w.label) + "\": ";
            if (w.label.isBlank()) {
                return "Every widget needs a title.";
            }
            if (!TYPES.contains(w.type)) {
                return name + "unknown kind " + w.type;
            }
            if (w.type.equals("query")) {
                if (!w.query.matches("[A-Z]\\w*")) {
                    return name + "choose a saved query (app/Queries).";
                }
                if (!w.chart.equals("table") && !CHARTS.contains(w.chart)) {
                    return name + "show it as a table or as a chart.";
                }
                continue;
            }
            AppData.Source src = source(w.model);
            if (src == null) {
                return name + "choose a model.";
            }
            if (!w.measure.equals("count") && (w.column.isBlank() || src.col(w.column) == null)) {
                return name + w.measure + " needs a column of " + w.model + ".";
            }
            if (w.type.equals("stat") && !w.period.equals("all") && src.col(w.date) == null) {
                return name + w.model + " has no date column " + w.date + " (choose another, or the period All).";
            }
            if (w.type.equals("chart")) {
                if (w.by.equals("month") || w.by.equals("day")) {
                    if (src.col(w.date) == null) {
                        return name + w.model + " has no date column " + w.date + ".";
                    }
                } else if (src.col(w.by) == null) {
                    return name + w.model + " has no column " + w.by + ".";
                }
            }
            if (w.type.equals("list")) {
                if (w.columns.isEmpty()) {
                    return name + "choose the columns to show.";
                }
                for (String c : w.columns) {
                    if (src.col(c) == null) {
                        return name + w.model + " has no column " + c + ".";
                    }
                }
            }
            for (String[] f : w.where) {
                if (src.col(f[0]) == null) {
                    return name + "the filter's column " + f[0] + " is not a column of " + w.model + ".";
                }
            }
        }
        return "";
    }

    private AppData.Source source(String model) {
        for (AppData.Source x : data.sources.values()) {
            if (x.model.equals(model)) {
                return x;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- generate

    public List<Change> generate() {
        String problem = problem();
        if (!problem.isEmpty()) {
            throw new IllegalArgumentException(problem);
        }
        once("app/Support/JrDashboard/Dashboard.php", "Dashboard.php", "Computes the dashboard's numbers, charts and lists");
        once("app/Http/Controllers/JrDashboardController.php", "JrDashboardController.php", "The dashboard page and its JSON");
        once("public/vendor/jrpilot/jrdashboard.css", "jrdashboard.css", "The look of the dashboard");
        once("public/vendor/jrpilot/jrdashboard.js", "jrdashboard.js", "Draws the dashboard's charts");
        put(FILE, php(), "The dashboard's widgets");
        made("resources/views/jrdashboard/index.blade.php", view(), "The dashboard page", false);
        String url = s.url.strip().replaceAll("/+$", "");
        String mw = s.auth ? "middleware('auth')->" : "";
        routeBlock("dashboard", "Route::" + mw + "get(" + q(url) + ", [\\App\\Http\\Controllers\\JrDashboardController::class, 'index'])->name('jrdashboard.index');\n"
                + "Route::" + mw + "get(" + q(url + "/data") + ", [\\App\\Http\\Controllers\\JrDashboardController::class, 'data'])->name('jrdashboard.data');\n",
                "The dashboard page");
        if (s.menu && p.exists(MenuBuilder.FILE)) {
            menuLink();
        }
        if (s.tests) {
            made("tests/Feature/JrDashboardTest.php", tests(), "Feature tests of the dashboard", false);
        }
        if (s.widgets.stream().anyMatch(w -> !w.roles.isEmpty()) && !p.exists(AccessConfig.FILE)) {
            notes.add("Widgets with roles are shown only once Routes & Access is in the app (until then, nobody sees them).");
        }
        notes.add("The charts use Chart.js from the jsDelivr CDN; without it (offline) they are shown as simple bars.");
        return changes;
    }

    /** config/jrdashboard.php. */
    String php() {
        StringBuilder b = new StringBuilder("<?php\n\n");
        b.append("// The dashboard (made by JR NetBeans Pilot's Dashboard builder; change it here or with the plugin).\n");
        b.append("// type: stat (one number), chart (by month, day or a column), list (the latest records), query (a class of app/Queries).\n");
        b.append("// width: 1 to 4 columns. roles: only those roles see it (Routes & Access). where: [column, operator, value].\n");
        b.append("return [\n    'title' => ").append(q(s.title.strip())).append(",\n    'widgets' => [\n");
        for (Widget w : s.widgets) {
            b.append("        [");
            List<String> kv = new ArrayList<>();
            kv.add("'type' => " + q(w.type));
            kv.add("'label' => " + q(w.label.strip()));
            kv.add("'width' => " + Math.max(1, Math.min(4, w.width)));
            if (w.type.equals("query")) {
                kv.add("'query' => " + q(w.query));
                kv.add("'chart' => " + q(w.chart));
                if (!w.chart.equals("table")) {
                    kv.add("'labelColumn' => " + q(w.labelColumn));
                    kv.add("'valueColumn' => " + q(w.valueColumn));
                    kv.add("'format' => " + q(w.format));
                }
                kv.add("'limit' => " + w.limit);
            } else {
                kv.add("'model' => " + q(w.model));
                AppData.Source src = source(w.model);
                if (!w.type.equals("list")) {
                    kv.add("'measure' => " + q(w.measure));
                    if (!w.measure.equals("count")) {
                        kv.add("'column' => " + q(w.column));
                    }
                    kv.add("'format' => " + q(w.format));
                }
                if (w.type.equals("stat")) {
                    kv.add("'period' => " + q(w.period));
                    if (!w.period.equals("all")) {
                        kv.add("'date' => " + q(w.date));
                        kv.add("'compare' => " + w.compare);
                    }
                }
                if (w.type.equals("chart")) {
                    kv.add("'chart' => " + q(w.chart));
                    kv.add("'by' => " + q(w.by));
                    if (w.by.equals("month") || w.by.equals("day")) {
                        kv.add("'date' => " + q(w.date));
                        kv.add((w.by.equals("day") ? "'days' => " : "'months' => ") + w.months);
                    } else {
                        kv.add("'limit' => " + w.limit);
                        String l = labels(src, w.by);
                        if (!l.isEmpty()) {
                            kv.add("'labels' => [" + q(w.by) + " => " + l + "]");
                        }
                    }
                }
                if (w.type.equals("list")) {
                    List<String> cs = new ArrayList<>();
                    List<String> ls = new ArrayList<>();
                    for (String c : w.columns) {
                        cs.add(q(c));
                        String l = labels(src, c);
                        if (!l.isEmpty()) {
                            ls.add(q(c) + " => " + l);
                        }
                    }
                    kv.add("'columns' => [" + String.join(", ", cs) + "]");
                    if (!ls.isEmpty()) {
                        kv.add("'labels' => [" + String.join(", ", ls) + "]");
                    }
                    if (!w.order.isBlank()) {
                        kv.add("'order' => " + q(w.order));
                    }
                    kv.add("'limit' => " + w.limit);
                }
                if (!w.where.isEmpty()) {
                    List<String> fs = new ArrayList<>();
                    for (String[] f : w.where) {
                        fs.add("[" + q(f[0]) + ", " + q(f[1]) + ", " + value(f[2]) + "]");
                    }
                    kv.add("'where' => [" + String.join(", ", fs) + "]");
                }
            }
            if (!w.link.isBlank()) {
                kv.add("'link' => " + q(w.link.strip()));
            }
            if (!w.roles.isEmpty()) {
                List<String> rs = new ArrayList<>();
                w.roles.forEach(r -> rs.add(q(r)));
                kv.add("'roles' => [" + String.join(", ", rs) + "]");
            }
            b.append(String.join(", ", kv)).append("],\n");
        }
        b.append("    ],\n];\n");
        return b.toString();
    }

    private static String value(String v) {
        String t = v == null ? "" : v.strip();
        if (t.matches("-?\\d{1,15}(\\.\\d+)?") || t.equals("true") || t.equals("false")) {
            return t;
        }
        return q(t);
    }

    /** [table, key, name column] of a foreign key column ("" when the column is no foreign key). */
    private String labels(AppData.Source src, String column) {
        AppData.Col c = src == null ? null : src.col(column);
        if (c == null || !c.foreign() || c.references.isEmpty()) {
            return "";
        }
        AppData.Source ref = data.sources.get(c.references);
        if (ref == null) {
            return "";
        }
        return "[" + q(ref.table) + ", " + q(c.refColumn) + ", " + q(ref.labelColumn()) + "]";
    }

    String view() {
        String body = "<link rel=\"stylesheet\" href=\"{{ asset('vendor/jrpilot/jrdashboard.css') }}\">\n"
                + "<div class=\"jrdash\">\n"
                + "    <div class=\"jrdash-head\"><h1>{{ __($title) }}</h1></div>\n"
                + "    {{-- @jrpilot-keep top begin (your own Blade above the widgets: kept when the page is made again) --}}\n"
                + "    {{-- @jrpilot-keep top end --}}\n"
                + "    <div class=\"jrdash-grid\">\n"
                + "        @forelse ($widgets as $w)\n"
                + "            <section class=\"jrdash-card jrdash-w{{ $w['width'] }} jrdash-is-{{ $w['type'] }}\" id=\"jrdash-{{ $w['id'] }}\">\n"
                + "                <header>\n                    <h2>{{ $w['label'] }}</h2>\n"
                + "                    @if ($w['link'])\n                        <a href=\"{{ $w['link'] }}\">{{ __('Open') }}</a>\n                    @endif\n"
                + "                </header>\n"
                + "                @if (isset($w['error']))\n                    <p class=\"jrdash-error\">{{ $w['error'] }}</p>\n"
                + "                @elseif ($w['type'] === 'stat')\n"
                + "                    <div class=\"jrdash-value\">{{ $w['text'] }}</div>\n"
                + "                    @if (array_key_exists('change', $w))\n"
                + "                        @if ($w['change'] === null)\n"
                + "                            <div class=\"jrdash-change\">{{ __('Nothing in the period before') }}</div>\n"
                + "                        @else\n"
                + "                            <div class=\"jrdash-change {{ $w['change'] >= 0 ? 'is-up' : 'is-down' }}\"><b>{{ $w['change'] >= 0 ? '▲' : '▼' }} {{ abs($w['change']) }}%</b> {{ __('vs. the period before') }}</div>\n"
                + "                        @endif\n"
                + "                    @endif\n"
                + "                @elseif (isset($w['rows']))\n"
                + "                    <table>\n                        <thead><tr>@foreach ($w['headings'] as $h)<th>{{ $h }}</th>@endforeach</tr></thead>\n"
                + "                        <tbody>\n                            @forelse ($w['rows'] as $r)\n"
                + "                                <tr>@foreach ($r as $v)<td>{{ $v }}</td>@endforeach</tr>\n"
                + "                            @empty\n                                <tr><td colspan=\"{{ max(1, count($w['headings'])) }}\">{{ __('Nothing yet') }}</td></tr>\n"
                + "                            @endforelse\n                        </tbody>\n                    </table>\n"
                + "                @else\n"
                + "                    <div class=\"jrdash-chart\"><canvas data-widget=\"{{ $w['id'] }}\" role=\"img\" aria-label=\"{{ $w['label'] }}\"></canvas></div>\n"
                + "                    <details>\n                        <summary>{{ __('Show as a table') }}</summary>\n"
                + "                        <table>\n                            @foreach ($w['labels'] as $i => $l)\n"
                + "                                <tr><td>{{ $l }}</td><td>{{ \\App\\Support\\JrDashboard\\Dashboard::format($w['values'][$i], $w['format']) }}</td></tr>\n"
                + "                            @endforeach\n                        </table>\n                    </details>\n"
                + "                @endif\n"
                + "            </section>\n"
                + "        @empty\n            <p>{{ __('No widgets yet: add them with the Dashboard builder.') }}</p>\n        @endforelse\n"
                + "    </div>\n"
                + "    {{-- @jrpilot-keep bottom begin (your own Blade under the widgets: kept when the page is made again) --}}\n"
                + "    {{-- @jrpilot-keep bottom end --}}\n"
                + "</div>\n"
                + "<script>\n    window.JrDashboardData = @json($widgets);\n</script>\n"
                + "<script defer src=\"https://cdn.jsdelivr.net/npm/chart.js@4.4.7/dist/chart.umd.min.js\"></script>\n"
                + "<script defer src=\"{{ asset('vendor/jrpilot/jrdashboard.js') }}\"></script>\n";
        return page(s.title.strip(), body);
    }

    private void menuLink() {
        String text = current(MenuBuilder.FILE);
        if (text.contains("'jrdashboard.index'")) {
            return;
        }
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("'items'\\s*=>\\s*\\[\\s*\\n").matcher(text);
        if (!m.find()) {
            notes.add("Add the dashboard to the menu with the Menu Editor (route jrdashboard.index).");
            return;
        }
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        String line = "        ['label' => " + q(s.title.strip()) + ", 'route' => 'jrdashboard.index']," + nl;
        edit(MenuBuilder.FILE, text.substring(0, m.end()) + line + text.substring(m.end()), "The dashboard first in the menu");
    }

    String tests() {
        boolean login = s.auth && p.userFactory;
        return "<?php\n\nnamespace Tests\\Feature;\n\n" + (login ? "use App\\Models\\User;\n" : "")
                + "use Illuminate\\Foundation\\Testing\\RefreshDatabase;\nuse Tests\\TestCase;\n\n"
                + "/** The dashboard (made by JR NetBeans Pilot). */\nclass JrDashboardTest extends TestCase\n{\n    use RefreshDatabase;\n\n"
                + "    public function test_every_widget_is_shown(): void\n    {\n"
                + AccessGenerator.TEST_LIFT.replace("the grid", "the dashboard")
                + "        config(['app.debug' => true]);\n"
                + "        $response = $this" + (login ? "->actingAs(User::factory()->create())" : "") + "->getJson(route('jrdashboard.data'))->assertOk();\n"
                + "        foreach ($response->json('widgets') as $w) {\n            $this->assertArrayNotHasKey('error', $w, $w['label'].': '.($w['error'] ?? ''));\n        }\n"
                + "        $this" + (login ? "->actingAs(User::factory()->create())" : "") + "->get(route('jrdashboard.index'))->assertOk()->assertSee('jrdash-grid', false);\n"
                + "    }\n\n    // @jrpilot-keep tests begin (your own tests: kept when the dashboard is made again)\n    // @jrpilot-keep tests end\n}\n";
    }
}
