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
package net.microrepair.jrnetbeanspilot.laravel.builder;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.microrepair.jrnetbeanspilot.laravel.Json;
import net.microrepair.jrnetbeanspilot.laravel.expert.EntitySpec;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;

/**
 * The page the visual builder edits ("jrbuilder/1"), saved in resources/builder/NAME.json:
 *
 * <pre>
 * { "schema": "jrbuilder/1", "name": "customer-intake", "title": "Customer intake",
 *   "view": "customers.intake", "route": "/customers/intake", "controller": "CustomerIntakeController",
 *   "save": "none | model | new", "model": "Customer", "table": "customers",
 *   "items": [ { "id": "n1", "type": "form", "children": [
 *       { "id": "n2", "type": "row", "children": [
 *           { "id": "n3", "type": "col", "span": 6, "children": [
 *               { "id": "n4", "type": "text", "name": "first_name", "label": "First name", "required": true } ] } ] },
 *       { "id": "n5", "type": "select", "name": "status", "options": [{"value": "active", "label": "Active"}] },
 *       { "id": "n6", "type": "select", "name": "category_id", "source": {"model": "Category", "label": "name"} },
 *       { "id": "n7", "type": "submit", "text": "Save" } ] } ] }
 * </pre>
 *
 * Containers: form, card (title), row (children are col with span 1-12), tabs (children are tab with title).
 * Fields: see {@link #FIELDS}. Others: heading, paragraph, divider, alert, button, submit, table.
 */
public final class Design {

    public static final String VERSION = "jrbuilder/1";

    /** Inputs that send a value with the form. */
    public static final Set<String> FIELDS = Set.of("text", "email", "password", "number", "tel", "url", "date", "time",
            "datetime", "textarea", "notes", "select", "multiselect", "checkbox", "checkboxes", "radio", "toggle", "file",
            "hidden", "color");
    /** Fields with a list of options. */
    public static final Set<String> CHOICE = Set.of("select", "multiselect", "checkboxes", "radio");
    /** Fields that send a list. */
    public static final Set<String> MANY = Set.of("multiselect", "checkboxes");
    /** box = an element of a page read from a file, kept as written (its tag and attributes) around its parts. */
    public static final Set<String> CONTAINERS = union(Set.of("form", "card", "row", "col", "tabs", "tab", "box"),
            Widgets.CONTAINERS);
    public static final Set<String> OTHERS = union(Set.of("heading", "paragraph", "divider", "alert", "button", "submit",
            "table", "html", "tabnav", "include", "stat", "progress", "image", "calendar", "files", "datasource",
            "navigator", "datagrid", "dbtext", "dbimage", "chart"), Widgets.ALL.keySet());
    /**
     * A model's class name as the design keeps it. A valid PHP class name is kept as it is written: Order_item and
     * tbl_customer are real classes (StudlyCase would make OrderItem and TblCustomer, classes that do not exist, so
     * their data sources could not save). Only a name typed with spaces or dashes ("customer order") becomes StudlyCase.
     */
    public static String modelName(String raw) {
        String t = raw == null ? "" : raw.strip();
        if (t.matches("[A-Za-z_][A-Za-z0-9_]*")) {
            // kept as written; only a plain lowercase word typed for a new model ("customer") gets its capital
            return t.contains("_") || !Character.isLowerCase(t.charAt(0)) ? t : Inflector.studly(t);
        }
        return Inflector.studly(t.replaceAll("[^A-Za-z0-9_\\s\\-]", "")).replaceAll("[^A-Za-z0-9_]", "");
    }

    private static Set<String> union(Set<String> a, Set<String> b) {
        Set<String> out = new java.util.LinkedHashSet<>(a);
        out.addAll(b);
        return java.util.Collections.unmodifiableSet(out);
    }

    /** The kinds of the chart part. */
    public static final List<String> CHART_KINDS = List.of("bar", "line", "area", "pie", "donut", "funnel", "polar",
            "bullet", "sparkline", "treemap", "gauge", "bargauge", "lineargauge", "sankey");
    /** Chart kinds that show one number (with min, max and a target). */
    public static final Set<String> ONE_VALUE = Set.of("gauge", "bullet", "lineargauge");
    /** Field types a data grid's cell can change (one value, typed in a box). */
    public static final Set<String> GRID_EDIT = Set.of("text", "email", "number", "tel", "url", "date", "time", "color",
            "textarea", "notes", "select", "radio");
    /** Parts that show a data source's records (and need its source). */
    public static final Set<String> DATA_PARTS = Set.of("navigator", "datagrid", "dbtext", "dbimage");
    /** The buttons a navigator can have, in their order. */
    public static final List<String> NAV_BUTTONS = List.of("first", "prior", "next", "last", "new", "save", "delete",
            "refresh");
    /** Controller methods a server event or a data source cannot be named (the page's own). */
    public static final Set<String> RESERVED = Set.of("show", "store", "files", "uploadfiles", "downloadfile", "deletefile",
            "filefolder", "filepath", "filename", "middleware", "callaction", "authorize", "validate", "dispatch",
            "index", "create", "edit", "update", "destroy");
    /**
     * Components of the jrui library (public/vendor/jrpilot/jrui.js) a field can use ("ui"), with the field
     * types each sits on: the field keeps its type, so saving, rules and columns stay those of that type.
     */
    public static final Map<String, Set<String>> UI = Map.ofEntries(
            Map.entry("rating", Set.of("number")), Map.entry("slider", Set.of("number")),
            Map.entry("money", Set.of("number")), Map.entry("tags", Set.of("text")),
            Map.entry("mask", Set.of("text", "tel")), Map.entry("search", Set.of("select", "multiselect")),
            Map.entry("strength", Set.of("password")), Map.entry("dropzone", Set.of("file")),
            Map.entry("markdown", Set.of("textarea", "notes")), Map.entry("signature", Set.of("textarea")),
            // 0.26.0
            Map.entry("wysiwyg", Set.of("textarea", "notes")), Map.entry("daterange", Set.of("text")),
            Map.entry("range", Set.of("text")), Map.entry("autocomplete", Set.of("text")),
            Map.entry("speech", Set.of("text", "textarea", "notes")), Map.entry("dropdownbox", Set.of("select", "multiselect")),
            // 0.29.0: a place picked on a map ("lat, lng" here, or the latitude here and the longitude in the pair field)
            Map.entry("location", Set.of("text", "number")));
    /** The looks of a tabs part: tabs, an accordion, or steps with Next and Back. */
    public static final Set<String> LOOKS = Set.of("tabs", "accordion", "steps");
    /** What a stat card shows of its model. */
    public static final Set<String> MEASURES = Set.of("count", "sum", "avg", "min", "max");
    /** Line items: a list of rows, each with the fields in its children. */
    public static final String REPEATER = "repeater";
    /** The fields a line of a repeater can have. */
    public static final Set<String> ROW_FIELDS = Set.of("text", "email", "number", "tel", "url", "date", "time",
            "datetime", "select", "checkbox", "toggle", "hidden", "color", "textarea");
    /** page = one page; module = list, create, edit, show and delete; modal = a Blade component with a dialog. */
    public static final Set<String> KINDS = Set.of("page", "module", "modal", "api");
    public static final Set<String> SAVE = Set.of("none", "model", "new");

    private Design() {
    }

    // ---------------------------------------------------------------- reading

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> children(Map<String, Object> node) {
        Object c = node.get(node.containsKey("items") && !node.containsKey("type") ? "items" : "children");
        if (c instanceof List) {
            List<Map<String, Object>> out = new ArrayList<>();
            for (Object o : (List<Object>) c) {
                if (o instanceof Map) {
                    out.add((Map<String, Object>) o);
                }
            }
            return out;
        }
        return List.of();
    }

    public static String type(Map<String, Object> n) {
        return Json.str(n, "type", "");
    }

    /** Every node under {@code root} in page order (depth first). */
    public static List<Map<String, Object>> all(Map<String, Object> root) {
        List<Map<String, Object>> out = new ArrayList<>();
        walk(root, out);
        return out;
    }

    private static void walk(Map<String, Object> n, List<Map<String, Object>> out) {
        for (Map<String, Object> c : children(n)) {
            out.add(c);
            walk(c, out);
        }
    }

    /** The fields under a node (a form, or the whole page); a repeater counts as one field (its lines not). */
    public static List<Map<String, Object>> fields(Map<String, Object> node) {
        List<Map<String, Object>> out = new ArrayList<>();
        collectFields(node, out);
        return out;
    }

    private static void collectFields(Map<String, Object> node, List<Map<String, Object>> out) {
        for (Map<String, Object> c : children(node)) {
            String t = type(c);
            if (FIELDS.contains(t) || t.equals(REPEATER)) {
                out.add(c);
            } else if (!t.equals("include")) {
                collectFields(c, out); // an include opened here is another file's parts
            }
        }
    }

    /** Every node of this file (not inside includes opened here), in page order. */
    public static List<Map<String, Object>> own(Map<String, Object> root) {
        List<Map<String, Object>> out = new ArrayList<>();
        ownWalk(root, out);
        return out;
    }

    private static void ownWalk(Map<String, Object> n, List<Map<String, Object>> out) {
        for (Map<String, Object> c : children(n)) {
            out.add(c);
            if (!type(c).equals("include")) {
                ownWalk(c, out);
            }
        }
    }

    /** The included files opened for editing in this page (an include with its parts): each as its own design. */
    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> openIncludes(Map<String, Object> d) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> n : own(d)) {
            if (type(n).equals("include") && Json.bool(n, "open", false) && n.get("include_design") instanceof Map) {
                Map<String, Object> inc = copy((Map<String, Object>) n.get("include_design"));
                inc.put("items", n.get("children") instanceof List ? n.get("children") : new ArrayList<>());
                out.add(inc);
            }
        }
        return out;
    }

    public static String kind(Map<String, Object> d) {
        String k = Json.str(d, "kind", "page");
        return KINDS.contains(k) ? k : "page";
    }

    /** A module's list page: {"columns": [names], "search": [names], "filters": [names], "per_page", "sort", "dir"}. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> list(Map<String, Object> d) {
        Object l = d.get("list");
        if (!(l instanceof Map)) {
            l = new java.util.LinkedHashMap<String, Object>();
            d.put("list", l);
        }
        return (Map<String, Object>) l;
    }

    @SuppressWarnings("unchecked")
    public static List<String> names(Object o) {
        List<String> out = new ArrayList<>();
        if (o instanceof List) {
            for (Object x : (List<Object>) o) {
                if (x != null && !x.toString().isBlank()) {
                    out.add(x.toString().strip());
                }
            }
        }
        return out;
    }

    /** The forms of the page. */
    public static List<Map<String, Object>> forms(Map<String, Object> design) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> n : own(design)) {
            if (type(n).equals("form")) {
                out.add(n);
            }
        }
        return out;
    }

    /** The controller method of a form: "store" for the first, then "store2", "store3" ... */
    public static String handler(Map<String, Object> design, Map<String, Object> form) {
        int k = forms(design).indexOf(form);
        return k <= 0 ? "store" : "store" + (k + 1);
    }

    @SuppressWarnings("unchecked")
    public static List<Map<String, Object>> options(Map<String, Object> field) {
        List<Map<String, Object>> out = new ArrayList<>();
        Object o = field.get("options");
        if (o instanceof List) {
            for (Object x : (List<Object>) o) {
                if (x instanceof Map) {
                    out.add((Map<String, Object>) x);
                } else if (x != null) {
                    String v = x.toString();
                    String value = slug(v, "_");
                    out.add(Json.obj("value", value.isEmpty() ? v : value, "label", v));
                }
            }
        }
        return out;
    }

    /** A field's options come from a model ({"model": "Category", "label": "name", "value": "id"}), or null. */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> source(Map<String, Object> field) {
        Object s = field.get("source");
        if (s instanceof Map && !Json.str((Map<String, Object>) s, "model", "").isBlank()) {
            return (Map<String, Object>) s;
        }
        return null;
    }

    // ---------------------------------------------------------------- normalizing

    /**
     * Fixes what the page cannot use, in place: missing ids, names and labels, unknown types (removed), duplicate
     * names, columns outside a row, tabs outside tabs, the page's view, route and controller. Returns the warnings.
     */
    public static List<String> normalize(Map<String, Object> d) {
        List<String> warn = new ArrayList<>();
        d.put("schema", VERSION);
        fixTheme(d);
        String title = Json.str(d, "title", "").strip();
        String name = slug(Json.str(d, "name", ""), "-");
        if (name.isEmpty()) {
            name = slug(title, "-");
        }
        if (name.isEmpty()) {
            name = "new-page";
        }
        d.put("name", name);
        if (title.isEmpty()) {
            title = Inflector.label(name.replace('-', '_'));
        }
        d.put("title", title);
        String view = Json.str(d, "view", "").strip().replace('/', '.').replaceAll("\\.blade\\.php$", "");
        view = view.replaceAll("[^A-Za-z0-9_.\\-]", "").replaceAll("\\.+", ".").replaceAll("^\\.|\\.$", "");
        if (view.isEmpty()) {
            view = "pages." + name;
        }
        d.put("view", view);
        String route = Json.str(d, "route", "").strip();
        route = "/" + route.replaceAll("[^A-Za-z0-9_\\-/{}]", "").replaceAll("/+", "/").replaceAll("^/|/$", "");
        if (route.equals("/")) {
            route = "/" + view.replace('.', '/');
        }
        d.put("route", route);
        String ctl = Inflector.studly(Json.str(d, "controller", "").replaceAll("[^A-Za-z0-9_]", ""));
        if (ctl.isEmpty()) {
            ctl = Inflector.studly(name.replace('-', '_'));
        }
        if (!ctl.endsWith("Controller")) {
            ctl += "Controller";
        }
        if (Character.isDigit(ctl.charAt(0))) {
            ctl = "Page" + ctl;
        }
        d.put("controller", ctl);
        String save = Json.str(d, "save", "none");
        if (!SAVE.contains(save)) {
            save = "none";
        }
        String model = modelName(Json.str(d, "model", ""));
        if (!save.equals("none") && model.isEmpty()) {
            warn.add("Saving needs a model name: the form will not save until one is chosen.");
            save = "none";
        }
        d.put("save", save);
        d.put("model", model);
        String table = slug(Json.str(d, "table", ""), "_");
        if (save.equals("new") && table.isEmpty()) {
            table = Inflector.table(model);
        }
        d.put("table", table);
        Set<String> ids = new HashSet<>();
        int[] next = {1};
        for (Map<String, Object> n : all(d)) {
            String id = Json.str(n, "id", "");
            if (!id.isEmpty()) {
                ids.add(id);
            }
        }
        d.put("items", fix(d, "page", false, ids, next, warn, new HashSet<>()));
        String kind = kind(d);
        d.put("kind", kind);
        String stack = Json.str(d, "stack", "blade");
        if (kind.equals("api") || Json.bool(d, "only_view", false)) {
            d.remove("stack");
        } else {
            d.put("stack", stack.equals("livewire") ? "livewire" : "blade");
        }
        if (!kind.equals("module")) {
            d.remove("api");
        }
        Set<String> told = new HashSet<>();
        if (!kind.equals("page") || Json.str(d, "stack", "blade").equals("livewire") || Json.bool(d, "only_view", false)) {
            dropParts(d, Set.of("files"), "@@ needs a page made with Blade and its own controller (not Livewire, a module, a "
                    + "modal or only the view): it was left out.", warn, told);
        }
        if (kind.equals("modal")) {
            dropParts(d, Set.of("calendar"), "@@ needs its page's controller: a modal has none, so it was left out.", warn,
                    told);
        }
        widgetNames(d, kind.equals("page") && !Json.str(d, "stack", "blade").equals("livewire")
                && !Json.bool(d, "only_view", false), kind.equals("modal") || Json.bool(d, "only_view", false), warn);
        if (kind.equals("modal") || Json.bool(d, "only_view", false)) {
            for (Map<String, Object> n : all(d)) {
                if (type(n).equals("chart") && Json.str(n, "data", "").equals("model")) {
                    n.put("data", "fixed");
                    warn.add("A chart's numbers from a model need the page's controller: it shows its typed values instead.");
                }
            }
        }
        fixServerAndData(d, kind.equals("page") && !Json.str(d, "stack", "blade").equals("livewire")
                && !Json.bool(d, "only_view", false), warn, told);
        Set<String> folders = new HashSet<>();
        for (Map<String, Object> fm : fileManagers(d)) {
            String f = Json.str(fm, "folder", "files");
            String base = f;
            for (int k = 2; !folders.add(f); k++) {
                f = base + "_" + k;
            }
            if (!f.equals(base)) {
                warn.add("Two file managers used the folder '" + base + "': the second now uses '" + f + "'.");
                fm.put("folder", f);
            }
        }
        if (kind.equals("module") || kind.equals("api")) {
            if (kind.equals("module")) {
                fixList(d);
            }
            if (save.equals("none")) {
                warn.add("A " + kind + " works with records: choose \"Saves with an existing model\" or \"Saves in a new table\" in the "
                        + "Page tab.");
            }
        } else {
            d.remove("list");
        }
        if (kind.equals("modal")) {
            String trigger = Json.str(d, "trigger", "Open").strip();
            d.put("trigger", trigger.isEmpty() ? "Open" : trigger);
            String v = Json.str(d, "view", "");
            if (!v.startsWith("components.")) {
                d.put("view", "components." + (v.startsWith("pages.") ? v.substring(6) : v));
            }
        }
        return warn;
    }

    private static List<Object> fix(Map<String, Object> parent, String parentType, boolean inForm, Set<String> ids,
            int[] next, List<String> warn, Set<String> names) {
        List<Object> out = new ArrayList<>();
        Map<String, Object> pendingRow = null;
        for (Map<String, Object> n : children(parent)) {
            String t = type(n).toLowerCase(Locale.ROOT);
            n.put("type", t);
            if (!FIELDS.contains(t) && !CONTAINERS.contains(t) && !OTHERS.contains(t) && !t.equals(REPEATER)) {
                warn.add("A part of type '" + t + "' is not known and was left out.");
                continue;
            }
            String id = Json.str(n, "id", "");
            if (id.isEmpty() || !id.matches("[A-Za-z0-9_\\-]+")) {
                do {
                    id = "n" + next[0]++;
                } while (ids.contains(id));
                ids.add(id);
                n.put("id", id);
            }
            // structure: col only in row, tab only in tabs, row/tabs hold only col/tab, no form in a form
            if (t.equals("col") && !parentType.equals("row")) {
                if (pendingRow == null) {
                    pendingRow = Json.obj("id", newId(ids, next), "type", "row", "children", new ArrayList<>());
                    out.add(pendingRow);
                }
                @SuppressWarnings("unchecked")
                List<Object> cols = (List<Object>) pendingRow.get("children");
                cols.add(n);
                n.put("span", Math.max(1, Math.min(12, Json.num(n, "span", 6))));
                n.put("children", fix(n, t, inForm, ids, next, warn, names));
                continue;
            }
            pendingRow = null;
            if (t.equals("tab") && !parentType.equals("tabs")) {
                t = "card";
                n.put("type", t);
            }
            boolean wrapIt = parentType.equals("row") && !t.equals("col") || parentType.equals("tabs")
                    && !t.equals("tab");
            if (t.equals("form") && inForm) {
                n.put("type", "card");
                t = "card";
                warn.add("A form inside another form became a card.");
            }
            if (t.equals("col")) {
                int span = Json.num(n, "span", 6);
                n.put("span", Math.max(1, Math.min(12, span)));
            }
            if (t.equals("heading")) {
                n.put("level", Math.max(1, Math.min(4, Json.num(n, "level", 2))));
                n.putIfAbsent("text", "Heading");
            }
            if (FIELDS.contains(t) || t.equals(REPEATER)) {
                fixField(n, t, names, warn);
            }
            if (t.equals(REPEATER)) {
                n.put("children", fixRows(n, ids, next, warn));
                n.put("min_rows", Math.max(0, Math.min(100, Json.num(n, "min_rows", 1))));
                n.put("max_rows", Math.max(1, Math.min(500, Json.num(n, "max_rows", 50))));
                n.put("model", modelName(Json.str(n, "model", "")));
            }
            if (t.equals("html")) {
                n.put("html", Json.str(n, "html", ""));
            }
            if (t.equals("box")) {
                String tag = Json.str(n, "tag", "div").toLowerCase(Locale.ROOT);
                n.put("tag", tag.matches("[a-z][a-z0-9\\-:.]*") ? tag : "div");
            }
            if (t.equals("include")) {
                String view = Json.str(n, "view", "").strip();
                n.put("view", view.replaceAll("[^A-Za-z0-9_.\\-:/]", ""));
                if (Json.str(n, "directive", "").isBlank()) {
                    n.put("directive", "@include('" + n.get("view") + "')");
                }
            }
            if (t.equals("table")) {
                fixTable(n);
            }
            fixComponent(n, t);
            fixLayout(n, t, parentType);
            if (Widgets.is(t)) {
                Widgets.normalize(n, Widgets.ALL.get(t));
            }
            if (t.equals("button") || t.equals("submit")) {
                String text = Json.str(n, "text", "").strip();
                n.put("text", text.isEmpty() ? (t.equals("submit") ? "Save" : "Button") : text);
                String style = Json.str(n, "style", "");
                n.put("style", Set.of("primary", "secondary", "danger", "link").contains(style) ? style
                        : t.equals("submit") ? "primary" : "secondary");
            }
            if (t.equals("alert")) {
                String style = Json.str(n, "style", "info");
                n.put("style", Set.of("info", "success", "warning", "danger").contains(style) ? style : "info");
            }
            if (CONTAINERS.contains(t)) {
                // field names are the keys of one form's request: unique within a form
                n.put("children", fix(n, t, inForm || t.equals("form"), ids, next, warn, t.equals("form") ? new HashSet<>()
                        : names));
            } else if (t.equals("include") && Json.bool(n, "open", false)) {
                // an included file opened here: its own parts, with names of their own
                n.put("children", fix(n, "page", false, ids, next, warn, new HashSet<>()));
            } else if (!t.equals(REPEATER)) {
                n.remove("children");
            }
            if (wrapIt) {
                boolean row = parentType.equals("row");
                out.add(Json.obj("id", newId(ids, next), "type", row ? "col" : "tab", row ? "span" : "title",
                        row ? 6 : "Tab", "children", new ArrayList<>(List.of(n))));
            } else {
                out.add(n);
            }
        }
        return out;
    }

    /** The fields of a repeater's line: only simple inputs, names unique within the line. */
    private static List<Object> fixRows(Map<String, Object> rep, Set<String> ids, int[] next, List<String> warn) {
        List<Object> out = new ArrayList<>();
        Set<String> names = new HashSet<>();
        for (Map<String, Object> c : children(rep)) {
            String t = type(c).toLowerCase(Locale.ROOT);
            c.put("type", t);
            if (!ROW_FIELDS.contains(t)) {
                warn.add("Line items can hold simple fields only: a " + t + " was left out of '" + Json.str(rep, "name", "")
                        + "'.");
                continue;
            }
            String id = Json.str(c, "id", "");
            if (id.isEmpty() || !id.matches("[A-Za-z0-9_\\-]+")) {
                c.put("id", newId(ids, next));
            }
            fixField(c, t, names, warn);
            c.remove("ui"); // the line of a table keeps plain inputs
            c.remove("children");
            out.add(c);
        }
        if (out.isEmpty()) {
            warn.add("The line items '" + Json.str(rep, "name", "") + "' have no fields yet: drop fields into them.");
        }
        return out;
    }

    /** Fills a module's list settings: columns, search, filters from the fields when not chosen. */
    private static void fixList(Map<String, Object> d) {
        Map<String, Object> l = list(d);
        List<Map<String, Object>> forms = forms(d);
        List<Map<String, Object>> fs = fields(forms.isEmpty() ? d : forms.get(0));
        Set<String> known = new HashSet<>();
        for (Map<String, Object> f : fs) {
            known.add(Json.str(f, "name", ""));
        }
        List<String> cols = keep(names(l.get("columns")), known);
        if (cols.isEmpty()) {
            for (Map<String, Object> f : fs) {
                String t = type(f);
                if (cols.size() < 5 && !t.matches("textarea|notes|password|file|hidden|repeater|multiselect|checkboxes")) {
                    cols.add(Json.str(f, "name", ""));
                }
            }
        }
        List<String> search = keep(names(l.get("search")), known);
        if (!l.containsKey("search")) {
            for (Map<String, Object> f : fs) {
                if (type(f).matches("text|email|tel|url") && search.size() < 4) {
                    search.add(Json.str(f, "name", ""));
                }
            }
        }
        List<String> filters = keep(names(l.get("filters")), known);
        if (!l.containsKey("filters")) {
            for (Map<String, Object> f : fs) {
                String t = type(f);
                if ((t.equals("select") || t.equals("radio") || t.equals("checkbox") || t.equals("toggle"))
                        && filters.size() < 3) {
                    filters.add(Json.str(f, "name", ""));
                }
            }
        }
        l.put("columns", cols);
        l.put("search", search);
        l.put("filters", filters);
        l.put("per_page", Math.max(5, Math.min(200, Json.num(l, "per_page", 15))));
        String sort = slug(Json.str(l, "sort", ""), "_");
        l.put("sort", known.contains(sort) ? sort : "");
        l.put("dir", Json.str(l, "dir", "desc").equals("asc") ? "asc" : "desc");
    }

    private static List<String> keep(List<String> names, Set<String> known) {
        List<String> out = new ArrayList<>();
        for (String n : names) {
            if (known.contains(n) && !out.contains(n)) {
                out.add(n);
            }
        }
        return out;
    }

    private static String newId(Set<String> ids, int[] next) {
        String id;
        do {
            id = "n" + next[0]++;
        } while (ids.contains(id));
        ids.add(id);
        return id;
    }

    private static void fixField(Map<String, Object> n, String t, Set<String> names, List<String> warn) {
        String label = Json.str(n, "label", "").strip();
        String name = slug(Json.str(n, "name", ""), "_");
        if (name.isEmpty()) {
            name = slug(label, "_");
        }
        if (name.isEmpty()) {
            name = t.equals("notes") ? "notes" : "field";
        }
        if (Character.isDigit(name.charAt(0))) {
            name = "f_" + name;
        }
        String base = name;
        for (int k = 2; names.contains(name); k++) {
            name = base + "_" + k;
        }
        if (!name.equals(base)) {
            warn.add("Two fields were named '" + base + "': the second is now '" + name + "'.");
        }
        names.add(name);
        n.put("name", name);
        n.put("label", label.isEmpty() ? Inflector.label(name) : label);
        n.put("required", Json.bool(n, "required", false));
        if (CHOICE.contains(t)) {
            List<Map<String, Object>> opts = new ArrayList<>();
            for (Map<String, Object> o : options(n)) {
                String v = Json.str(o, "value", "").strip();
                String l = Json.str(o, "label", "").strip();
                if (v.isEmpty() && l.isEmpty()) {
                    continue;
                }
                opts.add(Json.obj("value", v.isEmpty() ? slug(l, "_") : v, "label", l.isEmpty() ? v : l));
            }
            n.put("options", opts);
            Map<String, Object> src = source(n);
            if (src != null) {
                src.put("model", modelName(Json.str(src, "model", "")));
                src.put("label", slug(Json.str(src, "label", "name"), "_"));
                src.put("value", slug(Json.str(src, "value", "id"), "_"));
            } else {
                n.remove("source");
                if (opts.isEmpty() && Json.str(n, "options_expr", "").isBlank()) {
                    warn.add("'" + name + "' has no options yet.");
                }
            }
        } else {
            n.remove("options");
            n.remove("source");
        }
        if (t.equals("textarea") || t.equals("notes")) {
            n.put("rows", Math.max(2, Math.min(30, Json.num(n, "rows", t.equals("notes") ? 6 : 3))));
        }
        fixUi(n, t, warn);
    }

    /** A field's jrui component: kept only on the field types it fits, with its settings filled in. */
    private static void fixUi(Map<String, Object> n, String t, List<String> warn) {
        String ui = Json.str(n, "ui", "").strip().toLowerCase(Locale.ROOT);
        if (ui.isEmpty() || ui.equals("none")) {
            n.remove("ui");
            return;
        }
        if (!UI.containsKey(ui) || !UI.get(ui).contains(t)) {
            warn.add("'" + Json.str(n, "name", "") + "' cannot show as " + ui + " (a " + t + " field): it shows as usual.");
            n.remove("ui");
            return;
        }
        n.put("ui", ui);
        switch (ui) {
            case "rating": {
                int max = Math.max(1, Math.min(10, (int) number(Json.str(n, "max", ""), 5)));
                int min = Math.max(0, Math.min(max, (int) number(Json.str(n, "min", ""), 1)));
                n.put("max", String.valueOf(max));
                n.put("min", String.valueOf(min));
                n.remove("step");
                break;
            }
            case "slider": {
                double min = number(Json.str(n, "min", ""), 0);
                double max = number(Json.str(n, "max", ""), 100);
                if (max <= min) {
                    max = min + 100;
                }
                n.put("min", plainNumber(min));
                n.put("max", plainNumber(max));
                double step = number(Json.str(n, "step", ""), 1);
                n.put("step", plainNumber(step > 0 ? step : 1));
                String suffix = Json.str(n, "suffix", "").strip().replaceAll("[<>\"'{}@]", "");
                n.put("suffix", suffix.substring(0, Math.min(6, suffix.length())));
                break;
            }
            case "money": {
                n.put("step", "0.01");
                if (Json.str(n, "min", "").isBlank()) {
                    n.put("min", "0");
                }
                String cur = Json.str(n, "currency", "$").strip().replaceAll("[<>\"'{}@]", "");
                n.put("currency", cur.isEmpty() ? "$" : cur.substring(0, Math.min(4, cur.length())));
                break;
            }
            case "mask": {
                String mask = Json.str(n, "mask", "").strip().replaceAll("[^0-9A*()\\-+./: #]", "");
                n.put("mask", mask.isEmpty() ? "(999) 999-9999" : mask.substring(0, Math.min(40, mask.length())));
                break;
            }
            case "signature":
                n.remove("maxlength");
                n.remove("placeholder");
                break;
            case "location": {
                String pair = slug(Json.str(n, "pair", ""), "_");
                if (pair.equals(Json.str(n, "name", ""))) {
                    pair = "";
                }
                if (t.equals("number") && pair.isEmpty()) {
                    warn.add("'" + Json.str(n, "name", "") + "' (a number field) needs the longitude field's name to show as a "
                            + "map: it holds \"latitude, longitude\" only as a text field.");
                }
                n.put("pair", pair);
                n.put("zoom", String.valueOf(Math.max(1, Math.min(19, (int) number(Json.str(n, "zoom", ""), 15)))));
                n.put("height", String.valueOf(Math.max(120, Math.min(1200, (int) number(Json.str(n, "height", ""), 280)))));
                n.put("center", Widgets.center(Json.str(n, "center", "")));
                String tiles = Json.str(n, "tiles", "osm");
                n.put("tile_url", Widgets.tileUrl(Json.str(n, "tile_url", "")));
                n.put("tiles", tiles.equals("topo") || tiles.equals("custom") && !Json.str(n, "tile_url", "").isEmpty() ? tiles
                        : "osm");
                n.put("attribution", Json.str(n, "attribution", "").replaceAll("[<>{}@]", "").strip());
                n.put("search", Json.bool(n, "search", false));
                n.put("locate", Json.bool(n, "locate", true));
                if (t.equals("number")) {
                    n.put("step", "any");
                    n.put("min", "-90");
                    n.put("max", "90");
                }
                n.remove("placeholder");
                break;
            }
            default:
        }
    }

    private static double number(String s, double def) {
        try {
            return s == null || s.isBlank() ? def : Double.parseDouble(s.strip());
        } catch (NumberFormatException e) {
            return def;
        }
    }

    private static String plainNumber(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v);
    }

    /** The settings of the new display parts, the looks of tabs and cards, and an interactive table. */
    private static void fixComponent(Map<String, Object> n, String t) {
        switch (t) {
            case "tabs": {
                String look = Json.str(n, "look", "tabs");
                if (LOOKS.contains(look) && !look.equals("tabs")) {
                    n.put("look", look);
                } else {
                    n.remove("look");
                }
                break;
            }
            case "card":
                if (Json.bool(n, "collapsible", false)) {
                    n.put("collapsible", true);
                    n.put("open", Json.bool(n, "open", true));
                } else {
                    n.remove("collapsible");
                    n.remove("open");
                }
                break;
            case "table":
                if (Json.bool(n, "interactive", false)) {
                    n.put("interactive", true);
                    n.put("page_size", Math.max(0, Math.min(200, Json.num(n, "page_size", 10))));
                } else {
                    n.remove("interactive");
                    n.remove("page_size");
                }
                break;
            case "stat": {
                n.put("label", Json.str(n, "label", "").isBlank() ? "Total" : Json.str(n, "label", "").strip());
                n.put("model", modelName(Json.str(n, "model", "")));
                String m = Json.str(n, "measure", "count");
                n.put("measure", MEASURES.contains(m) ? m : "count");
                n.put("column", slug(Json.str(n, "column", ""), "_"));
                if (!Json.str(n, "measure", "").equals("count") && Json.str(n, "column", "").isEmpty()) {
                    n.put("measure", "count");
                }
                for (String k : new String[] {"value", "prefix", "suffix", "icon", "note"}) {
                    n.put(k, Json.str(n, k, "").strip());
                }
                n.put("decimals", Math.max(0, Math.min(4, Json.num(n, "decimals", 0))));
                String link = Json.str(n, "link", "").strip();
                n.put("link", link.matches("[A-Za-z0-9_.\\-]+|/[A-Za-z0-9_.\\-/]*|https?://\\S+") ? link : "");
                break;
            }
            case "progress": {
                n.put("label", Json.str(n, "label", "").strip());
                n.put("value", Math.max(0, Math.min(100, Json.num(n, "value", 50))));
                String style = Json.str(n, "style", "primary");
                n.put("style", Set.of("primary", "success", "warning", "danger").contains(style) ? style : "primary");
                break;
            }
            case "image": {
                String src = Json.str(n, "src", "").strip();
                boolean ok = src.matches("https?://[^\\s\"'<>]+") || src.matches("/?[A-Za-z0-9_\\-./]+")
                        && !src.contains("..");
                n.put("src", ok ? src : "");
                n.put("alt", Json.str(n, "alt", "").strip());
                n.put("caption", Json.str(n, "caption", "").strip());
                n.put("width", Math.max(0, Math.min(2000, Json.num(n, "width", 0))));
                n.put("rounded", Json.bool(n, "rounded", true));
                break;
            }
            case "calendar": {
                n.put("title", Json.str(n, "title", "").strip());
                n.put("model", modelName(Json.str(n, "model", "")));
                n.put("date", slug(Json.str(n, "date", ""), "_"));
                n.put("label", slug(Json.str(n, "label", ""), "_"));
                String route = Json.str(n, "route", "").strip();
                n.put("route", route.matches("[A-Za-z0-9_.\\-]+") ? route : "");
                n.put("monday", Json.bool(n, "monday", false));
                n.put("months", Math.max(1, Math.min(36, Json.num(n, "months", 12))));
                break;
            }
            case "datasource": {
                String model = modelName(Json.str(n, "model", ""));
                n.put("model", model);
                String name = Inflector.camel(slug(Json.str(n, "name", ""), "_"));
                if (name.isEmpty()) {
                    name = model.isEmpty() ? "records" : Inflector.camel(Inflector.table(model));
                }
                n.put("name", name);
                n.put("order", slug(Json.str(n, "order", ""), "_"));
                n.put("dir", Json.str(n, "dir", "asc").equals("desc") ? "desc" : "asc");
                String master = Inflector.camel(slug(Json.str(n, "master", ""), "_"));
                if (master.isEmpty()) {
                    n.remove("master");
                    n.remove("master_key");
                } else {
                    n.put("master", master);
                    n.put("master_key", slug(Json.str(n, "master_key", ""), "_"));
                }
                break;
            }
            case "chart": {
                String kind = Json.str(n, "kind", "bar");
                n.put("kind", CHART_KINDS.contains(kind) ? kind : "bar");
                n.put("title", Json.str(n, "title", "").strip());
                n.put("height", Math.max(0, Math.min(1200, Json.num(n, "height", 0))));
                n.put("data", Json.str(n, "data", "fixed").equals("model") ? "model" : "fixed");
                n.put("model", modelName(Json.str(n, "model", "")));
                String m = Json.str(n, "measure", "count");
                n.put("measure", MEASURES.contains(m) ? m : "count");
                n.put("column", slug(Json.str(n, "column", ""), "_"));
                if (!Json.str(n, "measure", "").equals("count") && Json.str(n, "column", "").isEmpty()) {
                    n.put("measure", "count");
                }
                n.put("group", slug(Json.str(n, "group", ""), "_"));
                String period = Json.str(n, "period", "");
                n.put("period", period.equals("month") || period.equals("day") ? period : "");
                n.put("date", slug(Json.str(n, "date", ""), "_"));
                n.put("periods", Math.max(1, Math.min(366, Json.num(n, "periods", 12))));
                n.put("limit", Math.max(1, Math.min(100, Json.num(n, "limit", 12))));
                n.put("from", slug(Json.str(n, "from", ""), "_"));
                n.put("to", slug(Json.str(n, "to", ""), "_"));
                for (String k : new String[] {"min", "max", "target", "value"}) {
                    String v = Json.str(n, k, "").strip();
                    if (v.matches("-?[0-9]+(\\.[0-9]+)?")) {
                        n.put(k, v);
                    } else {
                        n.remove(k);
                    }
                }
                // typed rows: "Label = 12" lines, or [[label, value], ...]
                List<Object> rows = new ArrayList<>();
                Object r = n.get("rows");
                if (r instanceof List) {
                    for (Object o : (List<?>) r) {
                        if (o instanceof List && ((List<?>) o).size() >= 2) {
                            List<?> pair = (List<?>) o;
                            String label = String.valueOf(pair.get(0)).strip();
                            String v = String.valueOf(pair.get(1)).strip();
                            if (pair.size() >= 3) { // a sankey link: from, to, value
                                String v3 = String.valueOf(pair.get(2)).strip();
                                if (v3.matches("-?[0-9]+(\\.[0-9]+)?")) {
                                    rows.add(new ArrayList<>(List.of(label, v, v3)));
                                }
                            } else if (v.matches("-?[0-9]+(\\.[0-9]+)?")) {
                                rows.add(new ArrayList<>(List.of(label, v)));
                            }
                        }
                    }
                }
                n.put("rows", rows);
                break;
            }
            case "datagrid": {
                n.put("source", Inflector.camel(slug(Json.str(n, "source", ""), "_")));
                n.put("title", Json.str(n, "title", "").strip());
                List<Object> cols = new ArrayList<>();
                Object c = n.get("columns");
                if (c instanceof List) {
                    for (Object o : (List<?>) c) {
                        @SuppressWarnings("unchecked")
                        Map<String, Object> m = o instanceof Map ? (Map<String, Object>) o : Json.obj("field", String.valueOf(o));
                        String f = dotted(Json.str(m, "field", ""));
                        if (!f.isEmpty()) {
                            String l = Json.str(m, "label", "").strip();
                            cols.add(Json.obj("field", f, "label", l.isEmpty() ? Inflector.label(f.replace('.', '_')) : l));
                        }
                    }
                }
                n.put("columns", cols);
                n.put("page_size", Math.max(1, Math.min(200, Json.num(n, "page_size", 10))));
                n.put("search", Json.bool(n, "search", true));
                n.put("filter", Json.bool(n, "filter", false));
                n.put("edit", Json.bool(n, "edit", false));
                break;
            }
            case "dbtext": {
                n.put("source", Inflector.camel(slug(Json.str(n, "source", ""), "_")));
                n.put("column", dotted(Json.str(n, "column", "")));
                n.put("label", Json.str(n, "label", "").strip());
                for (String k : new String[] {"prefix", "suffix"}) {
                    n.put(k, Json.str(n, k, "")); // "$ " keeps its space
                }
                String f = Json.str(n, "format", "text");
                n.put("format", Set.of("text", "number", "money", "date").contains(f) ? f : "text");
                n.put("decimals", Math.max(0, Math.min(6, Json.num(n, "decimals", 2))));
                break;
            }
            case "dbimage": {
                n.put("source", Inflector.camel(slug(Json.str(n, "source", ""), "_")));
                n.put("column", slug(Json.str(n, "column", ""), "_"));
                n.put("label", Json.str(n, "label", "").strip());
                n.put("upload", Json.bool(n, "upload", true));
                n.put("width", Math.max(0, Math.min(2000, Json.num(n, "width", 240))));
                break;
            }
            case "navigator": {
                n.put("source", Inflector.camel(slug(Json.str(n, "source", ""), "_")));
                List<String> want = new ArrayList<>();
                Object b = n.get("buttons");
                List<String> given = b instanceof List ? names(b) : List.of(Json.str(n, "buttons", String.join(",", NAV_BUTTONS))
                        .split("[,\\s]+"));
                for (String k : NAV_BUTTONS) {
                    if (given.contains(k)) {
                        want.add(k);
                    }
                }
                n.put("buttons", want.isEmpty() ? new ArrayList<>(NAV_BUTTONS) : want);
                break;
            }
            case "files": {
                String folder = slug(Json.str(n, "folder", ""), "_");
                n.put("folder", folder.isEmpty() ? "files" : folder);
                n.put("title", Json.str(n, "title", "").strip());
                n.put("upload", Json.bool(n, "upload", true));
                n.put("delete", Json.bool(n, "delete", true));
                StringBuilder acc = new StringBuilder();
                for (String x : Json.str(n, "accept", "").split("[,\\s]+")) {
                    String e = x.strip().toLowerCase(Locale.ROOT).replaceAll("^\\.", "");
                    if (e.matches("[a-z0-9]{1,10}")) {
                        acc.append(acc.length() == 0 ? "" : ",").append(e);
                    }
                }
                n.put("accept", acc.toString());
                n.put("max_kb", Math.max(1, Math.min(102400, Json.num(n, "max_kb", 10240))));
                break;
            }
            default:
        }
    }

    /** The server events a part can have (click for buttons, change for fields). */
    public static List<String> serverEventsOf(String t) {
        if (t.equals("button") || t.equals("submit")) {
            return List.of("click");
        }
        if (FIELDS.contains(t) && !t.equals("file") && !t.equals("hidden")) {
            return List.of("change");
        }
        return List.of();
    }

    /** The server event handlers of a part: event -> method name. */
    @SuppressWarnings("unchecked")
    public static Map<String, String> serverOf(Map<String, Object> n) {
        Map<String, String> out = new LinkedHashMap<>();
        if (n.get("server") instanceof Map) {
            for (Map.Entry<String, Object> e : ((Map<String, Object>) n.get("server")).entrySet()) {
                String m = String.valueOf(e.getValue());
                if (!m.isBlank()) {
                    out.put(e.getKey(), m);
                }
            }
        }
        return out;
    }

    /** Every server event of the page: [part, event, method]. */
    public static List<Object[]> serverEvents(Map<String, Object> d) {
        List<Object[]> out = new ArrayList<>();
        for (Map<String, Object> n : all(d)) {
            for (Map.Entry<String, String> e : serverOf(n).entrySet()) {
                out.add(new Object[] {n, e.getKey(), e.getValue()});
            }
        }
        return out;
    }

    /** The data sources of a page. */
    public static List<Map<String, Object>> dataSources(Map<String, Object> d) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> n : all(d)) {
            if (type(n).equals("datasource")) {
                out.add(n);
            }
        }
        return out;
    }

    /** Fields that cannot be bound to a data source. */
    public static boolean bindable(String t) {
        return FIELDS.contains(t) && !t.equals("file") && !t.equals("password");
    }

    /**
     * The fields bound to data sources: field -> [source, column]. A field takes its own "datasource", or else the
     * one of its form ("none" keeps it out); its column is its "datafield", or else its name.
     */
    public static Map<Map<String, Object>, String[]> bindings(Map<String, Object> d) {
        Map<Map<String, Object>, String[]> out = new java.util.IdentityHashMap<>();
        Set<String> known = new HashSet<>();
        for (Map<String, Object> s : dataSources(d)) {
            known.add(Json.str(s, "name", ""));
        }
        bind(d, "", known, out);
        return out;
    }

    private static void bind(Map<String, Object> parent, String inherited, Set<String> known,
            Map<Map<String, Object>, String[]> out) {
        for (Map<String, Object> n : children(parent)) {
            String t = type(n);
            String here = t.equals("form") && !Json.str(n, "datasource", "").isEmpty() ? Json.str(n, "datasource", "") : inherited;
            if (bindable(t)) {
                String own = Json.str(n, "datasource", "");
                String src = own.isEmpty() ? here : own.equals("none") ? "" : own;
                if (!src.isEmpty() && known.contains(src)) {
                    String col = Json.str(n, "datafield", "");
                    out.put(n, new String[] {src, col.isEmpty() ? Json.str(n, "name", "") : col});
                }
            }
            if (!t.equals(REPEATER)) {
                bind(n, here, known, out);
            }
        }
    }

    /**
     * 0.24.0: each widget with a model gets a name unique in the page (its controller variable and its route). Rows of a
     * model need the page's controller (not a modal, not only the view); saving needs its routes (a Blade page).
     */
    private static void widgetNames(Map<String, Object> d, boolean routes, boolean noController, List<String> warn) {
        Set<String> taken = new HashSet<>();
        for (Map<String, Object> n : all(d)) {
            Widgets.Spec s = Widgets.of(n);
            if (s == null) {
                continue;
            }
            if (noController && Json.str(n, "data", "").equals("model")) {
                n.put("data", "fixed");
                warn.add("The " + s.title.toLowerCase(Locale.ROOT) + "'s rows from a model need the page's controller: it "
                        + "shows its typed rows instead.");
            }
            if (!routes && Json.bool(n, "edit", false) && Widgets.fromModel(n)) {
                n.put("edit", false);
                warn.add("The " + s.title.toLowerCase(Locale.ROOT) + " saves its changes through the page's routes: only "
                        + "a Blade page has them, so it does not save.");
            }
            if (!Widgets.fromModel(n)) {
                continue;
            }
            String base = Inflector.camel(slug(Json.str(n, "wname", "").isEmpty() ? s.type : Json.str(n, "wname", ""), "_"));
            if (base.isEmpty() || RESERVED.contains(base)) {
                base = s.type + "Widget";
            }
            String name = base;
            for (int k = 2; taken.contains(name); k++) {
                name = base + k;
            }
            taken.add(name);
            n.put("wname", name);
        }
    }

    /**
     * 0.27.0: where a part sits in its row of 12 columns: width (1-12; 12 = the whole row, not kept), offset (empty
     * columns before it) and space (the space below it, 0-5 as Bootstrap's mb-0..mb-5; empty = as the part has it).
     */
    private static void fixLayout(Map<String, Object> n, String t, String parentType) {
        if (t.equals("col") || t.equals("tab") || parentType.equals(REPEATER)) {
            n.remove("cols");
            n.remove("skip");
            n.remove("below");
            return;
        }
        int w = n.get("cols") == null || String.valueOf(n.get("cols")).isBlank() ? 12 : Json.num(n, "cols", 12);
        w = Math.max(1, Math.min(12, w));
        if (w == 12) {
            n.remove("cols");
        } else {
            n.put("cols", w);
        }
        int o = n.get("skip") == null || String.valueOf(n.get("skip")).isBlank() ? 0 : Json.num(n, "skip", 0);
        o = Math.max(0, Math.min(12 - w, o));
        if (o == 0) {
            n.remove("skip");
        } else {
            n.put("skip", o);
        }
        String sp = n.get("below") == null ? "" : String.valueOf(n.get("below")).strip();
        if (sp.matches("[0-5](\\.0)?")) {
            n.put("below", Integer.parseInt(sp.substring(0, 1)));
        } else {
            n.remove("below");
        }
    }

    /** True when a list of parts is laid out in a grid of 12 columns (one of them has a width, offset or space). */
    public static boolean gridded(List<Map<String, Object>> list) {
        for (Map<String, Object> n : list) {
            if (n.containsKey("cols") || n.containsKey("skip") || n.containsKey("below")) {
                return true;
            }
        }
        return false;
    }

    /** 0.28.0: the page themes (jrtheme.css); none = the app's own look. */
    public static final List<String> THEMES = List.of("modern", "soft", "corporate", "dark", "minimal");

    /** The page's theme, or "" for none. */
    public static String theme(Map<String, Object> d) {
        String t = Json.str(d, "theme", "");
        return THEMES.contains(t) ? t : "";
    }

    private static void fixTheme(Map<String, Object> d) {
        String t = Json.str(d, "theme", "");
        if (!THEMES.contains(t)) {
            d.remove("theme");
            d.remove("accent");
            d.remove("radius");
            d.remove("density");
            d.remove("cards");
            return;
        }
        String accent = Json.str(d, "accent", "").strip();
        if (accent.matches("#[0-9a-fA-F]{6}|#[0-9a-fA-F]{3}")) {
            d.put("accent", accent.toLowerCase(Locale.ROOT));
        } else {
            d.remove("accent");
        }
        String r = Json.str(d, "radius", "");
        if (!Set.of("none", "small", "medium", "large").contains(r)) {
            d.remove("radius");
        }
        if (!Json.str(d, "density", "").equals("compact")) {
            d.remove("density");
        }
        d.put("cards", Json.bool(d, "cards", true));
    }

    /** Does the page use the jrui library (its script and its look)? */
    public static boolean usesJrui(Map<String, Object> d) {
        for (Map<String, Object> n : all(d)) {
            String t = type(n);
            if (!Json.str(n, "ui", "").isEmpty() || Set.of("stat", "progress", "image", "calendar", "files", "datasource", "chart")
                    .contains(t) || DATA_PARTS.contains(t) || Widgets.is(t) || !serverOf(n).isEmpty()
                    || !Json.str(n, "look", "").isEmpty() || Json.bool(n, "collapsible", false)
                    || Json.bool(n, "interactive", false)) {
                return true;
            }
        }
        return false;
    }

    /** The file manager parts of a page. */
    public static List<Map<String, Object>> fileManagers(Map<String, Object> d) {
        List<Map<String, Object>> out = new ArrayList<>();
        for (Map<String, Object> n : all(d)) {
            if (type(n).equals("files")) {
                out.add(n);
            }
        }
        return out;
    }

    /**
     * Server events, data sources, navigators and bound fields: on a page made with Blade and its own controller only.
     * Method names are PHP names, unique in the page and not one of the controller's own.
     */
    @SuppressWarnings("unchecked")
    private static void fixServerAndData(Map<String, Object> d, boolean allowed, List<String> warn, Set<String> told) {
        if (!allowed) {
            boolean had = false;
            for (Map<String, Object> n : all(d)) {
                had |= n.remove("server") != null | n.remove("server_code") != null | n.remove("datasource") != null;
                n.remove("datafield");
            }
            dropParts(d, Set.of("datasource", "navigator", "datagrid", "dbtext", "dbimage"), "@@ needs a page made with Blade and its own controller (not "
                    + "Livewire, a module, a modal or only the view): it was left out.", warn, told);
            if (had) {
                warn.add("Server events and fields bound to a data source need a page made with Blade and its own controller: "
                        + "they were left out.");
            }
            return;
        }
        Set<String> used = new HashSet<>();
        Set<String> sources = new HashSet<>();
        for (Map<String, Object> s : dataSources(d)) {
            String name = Json.str(s, "name", "records");
            String base = name;
            for (int k = 2; !sources.add(name) || RESERVED.contains((name + "record").toLowerCase(Locale.ROOT)); k++) {
                name = base + k;
            }
            if (!name.equals(base)) {
                warn.add("Two data sources were named '" + base + "': the second is now '" + name + "'.");
                s.put("name", name);
            }
            for (String suffix : new String[] {"Record", "Save", "Delete", "Query", "Data", "List", "Cell", "Image"}) {
                used.add((name + suffix).toLowerCase(Locale.ROOT));
            }
            if (Json.str(s, "model", "").isEmpty()) {
                warn.add("The data source '" + name + "' has no model yet: choose one in its properties.");
            }
        }
        for (Map<String, Object> n : all(d)) {
            String t = type(n);
            if (DATA_PARTS.contains(t) && !sources.contains(Json.str(n, "source", ""))) {
                if (sources.size() == 1) {
                    n.put("source", sources.iterator().next());
                } else {
                    warn.add("A " + (t.equals("datagrid") ? "data grid" : t.equals("dbtext") ? "bound text" : t.equals("dbimage")
                            ? "bound image" : "navigator") + " has no data source" + (sources.isEmpty()
                            ? " (add a Data source to the page)." : ": choose one in its properties."));
                }
            }
            if ((t.equals("dbtext") || t.equals("dbimage")) && Json.str(n, "column", "").isEmpty()) {
                warn.add("A " + (t.equals("dbtext") ? "bound text" : "bound image") + " has no column (DataField) yet.");
            }
            if (t.equals("datasource") && n.containsKey("master")) {
                String master = Json.str(n, "master", "");
                if (master.equals(Json.str(n, "name", "")) || !sources.contains(master)) {
                    warn.add("The data source '" + Json.str(n, "name", "") + "' follows '" + master + "', which "
                            + (master.equals(Json.str(n, "name", "")) ? "is itself" : "the page does not have") + ": it shows all its records.");
                    n.remove("master");
                    n.remove("master_key");
                } else if (Json.str(n, "master_key", "").isEmpty()) {
                    String mm = "";
                    for (Map<String, Object> o : dataSources(d)) {
                        if (Json.str(o, "name", "").equals(master)) {
                            mm = Json.str(o, "model", "");
                        }
                    }
                    n.put("master_key", mm.isEmpty() ? master + "_id" : Inflector.snake(mm) + "_id");
                }
            }
            String ds = Json.str(n, "datasource", "");
            if (!ds.isEmpty() && !ds.equals("none")) {
                ds = Inflector.camel(slug(ds, "_"));
                n.put("datasource", ds);
                if (!sources.contains(ds)) {
                    warn.add("'" + Json.str(n, "name", t) + "' is bound to the data source '" + ds + "', which the page does not have.");
                }
                if (FIELDS.contains(t) && !bindable(t)) {
                    warn.add("A " + t + " field cannot be bound to a data source: '" + Json.str(n, "name", "") + "' is not.");
                    n.remove("datasource");
                }
            }
            String df = slug(Json.str(n, "datafield", ""), "_");
            if (df.isEmpty()) {
                n.remove("datafield");
            } else {
                n.put("datafield", df);
            }
            Map<String, String> server = serverOf(n);
            if (server.isEmpty()) {
                n.remove("server");
                n.remove("server_code");
                continue;
            }
            List<String> can = serverEventsOf(t);
            Map<String, Object> fixed = new LinkedHashMap<>();
            for (Map.Entry<String, String> e : server.entrySet()) {
                if (!can.contains(e.getKey())) {
                    warn.add("A " + t + " has no server event " + e.getKey() + ": it was left out.");
                    continue;
                }
                String m = e.getValue().strip().replaceAll("[^A-Za-z0-9_]", "");
                if (m.isEmpty() || Character.isDigit(m.charAt(0))) {
                    m = "on" + Inflector.studly(e.getKey());
                }
                String base = m;
                for (int k = 2; used.contains(m.toLowerCase(Locale.ROOT)) || RESERVED.contains(m.toLowerCase(Locale.ROOT))
                        || m.startsWith("__"); k++) {
                    m = base + k;
                }
                if (!m.equals(base)) {
                    warn.add("The server event method '" + base + "' was taken: it is now '" + m + "'.");
                }
                used.add(m.toLowerCase(Locale.ROOT));
                fixed.put(e.getKey(), m);
            }
            if (fixed.isEmpty()) {
                n.remove("server");
            } else {
                n.put("server", fixed);
            }
            if (n.get("server_code") instanceof Map) {
                ((Map<String, Object>) n.get("server_code")).keySet().retainAll(fixed.keySet());
            } else {
                n.remove("server_code");
            }
        }
    }

    /** Leaves out the parts of these types (with a warning once per type). */
    private static void dropParts(Map<String, Object> parent, Set<String> types, String why, List<String> warn,
            Set<String> told) {
        Object c = parent.get(parent.containsKey("items") && !parent.containsKey("type") ? "items" : "children");
        if (!(c instanceof List)) {
            return;
        }
        @SuppressWarnings("unchecked")
        List<Object> list = (List<Object>) c;
        list.removeIf(o -> {
            if (o instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> m = (Map<String, Object>) o;
                String t = type(m);
                if (types.contains(t)) {
                    if (told.add(t)) {
                        warn.add(why.replace("@@", t.equals("files") ? "The file manager" : "The " + t + " part"));
                    }
                    return true;
                }
            }
            return false;
        });
        for (Object o : list) {
            if (o instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> m = (Map<String, Object>) o;
                dropParts(m, types, why, warn, told);
            }
        }
    }

    @SuppressWarnings("unchecked")
    private static void fixTable(Map<String, Object> n) {
        List<Map<String, Object>> cols = new ArrayList<>();
        Object c = n.get("columns");
        if (c instanceof List) {
            for (Object o : (List<Object>) c) {
                Map<String, Object> m = o instanceof Map ? (Map<String, Object>) o
                        : o == null ? null : Json.obj("field", o.toString());
                if (m == null) {
                    continue;
                }
                String f = slug(Json.str(m, "field", ""), "_");
                if (f.isEmpty()) {
                    continue;
                }
                String l = Json.str(m, "label", "").strip();
                cols.add(Json.obj("field", f, "label", l.isEmpty() ? Inflector.label(f) : l));
            }
        }
        n.put("columns", cols);
        n.put("model", modelName(Json.str(n, "model", "")));
        n.put("per_page", Math.max(0, Math.min(500, Json.num(n, "per_page", 15))));
    }

    /** A column, or relation.column (a related record's column, for showing only). */
    static String dotted(String s) {
        List<String> out = new ArrayList<>();
        for (String part : (s == null ? "" : s).split("\\.")) {
            String x = slug(part, "_");
            if (!x.isEmpty()) {
                out.add(x);
            }
        }
        return String.join(".", out);
    }

    /** The columns the data source's parts show: data grids, bound texts and images (not its bound fields). */
    public static List<String> shownColumns(Map<String, Object> d, String source) {
        List<String> out = new ArrayList<>();
        for (Map<String, Object> n : all(d)) {
            if (!Json.str(n, "source", "").equals(source)) {
                continue;
            }
            String t = type(n);
            if (t.equals("datagrid")) {
                for (Object o : n.get("columns") instanceof List ? (List<?>) n.get("columns") : List.of()) {
                    @SuppressWarnings("unchecked")
                    String f = o instanceof Map ? Json.str((Map<String, Object>) o, "field", "") : "";
                    if (!f.isEmpty() && !out.contains(f)) {
                        out.add(f);
                    }
                }
            } else if ((t.equals("dbtext") || t.equals("dbimage")) && !Json.str(n, "column", "").isEmpty()
                    && !out.contains(Json.str(n, "column", ""))) {
                out.add(Json.str(n, "column", ""));
            }
        }
        return out;
    }

    /** Lowercase words joined by {@code sep}: "First Name" -> first_name. */
    public static String slug(String s, String sep) {
        if (s == null) {
            return "";
        }
        String t = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replaceAll("([a-z0-9])([A-Z])", "$1 $2").toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ").strip();
        if (t.length() > 60) {
            t = t.substring(0, 60).strip();
        }
        return t.replace(" ", sep);
    }

    // ---------------------------------------------------------------- new pages

    /** An empty page with one form. */
    public static Map<String, Object> blank(String title) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("schema", VERSION);
        d.put("title", title == null || title.isBlank() ? "New page" : title);
        d.put("save", "none");
        List<Object> form = new ArrayList<>();
        form.add(Json.obj("type", "submit", "text", "Save"));
        d.put("items", new ArrayList<>(List.of(Json.obj("type", "form", "children", form))));
        normalize(d);
        return d;
    }

    /** The builder part for a column: email -> email, text -> textarea, enum -> select ... */
    public static Map<String, Object> fieldFor(EntitySpec.Field f) {
        String n = f.name.toLowerCase(Locale.ROOT);
        String t;
        switch (f.type) {
            case "email": t = "email"; break;
            case "url": t = "url"; break;
            case "text": t = n.matches(".*(note|comment|remark|observ).*") ? "notes" : "textarea"; break;
            case "integer": case "bigInteger": case "decimal": case "float": t = "number"; break;
            case "boolean": t = "checkbox"; break;
            case "date": t = "date"; break;
            case "datetime": case "timestamp": t = "datetime"; break;
            case "time": t = "time"; break;
            case "enum": t = f.options.size() <= 3 ? "radio" : "select"; break;
            case "foreign": t = "select"; break;
            default:
                t = n.contains("password") ? "password" : n.matches(".*(phone|tel|mobile|celular|telefono).*") ? "tel"
                        : n.matches(".*(color|colour)$") ? "color" : "text";
        }
        Map<String, Object> m = Json.obj("type", t, "name", f.name, "label", Inflector.label(f.name), "required",
                f.required || !f.optional());
        if (f.type.equals("enum")) {
            List<Object> opts = new ArrayList<>();
            for (String o : f.options) {
                opts.add(Json.obj("value", o, "label", Inflector.label(o)));
            }
            m.put("options", opts);
        }
        if (f.isForeign()) {
            m.put("source", Json.obj("model", f.relatedModel(), "label", "name", "value", f.refColumn));
        }
        if (f.type.equals("decimal") || f.type.equals("float")) {
            m.put("step", "0.01");
        }
        if (f.length > 0 && (t.equals("text") || t.equals("email") || t.equals("tel") || t.equals("url"))) {
            m.put("maxlength", f.length);
        }
        if (f.defaultValue != null && !f.defaultValue.equalsIgnoreCase("null")) {
            m.put("default", f.defaultValue);
        }
        return m;
    }

    /** A page with a form of these columns: short inputs two to a row, long ones on their own row. */
    public static Map<String, Object> fromFields(String title, List<EntitySpec.Field> columns) {
        Map<String, Object> d = new LinkedHashMap<>();
        d.put("schema", VERSION);
        d.put("title", title);
        d.put("save", "none");
        List<Object> form = new ArrayList<>();
        List<Map<String, Object>> half = new ArrayList<>();
        for (EntitySpec.Field f : columns) {
            if (f.type.equals("json") || f.type.equals("uuid") || f.name.matches("(?i)id|created_at|updated_at|deleted_at|"
                    + "remember_token|email_verified_at")) {
                continue;
            }
            Map<String, Object> m = fieldFor(f);
            String t = type(m);
            boolean wide = t.equals("textarea") || t.equals("notes") || t.equals("radio") || t.equals("checkbox");
            if (wide) {
                flush(form, half);
                form.add(m);
            } else {
                half.add(m);
                if (half.size() == 2) {
                    flush(form, half);
                }
            }
        }
        flush(form, half);
        form.add(Json.obj("type", "submit", "text", "Save"));
        d.put("items", new ArrayList<>(List.of(Json.obj("type", "form", "children", form))));
        normalize(d);
        return d;
    }

    private static void flush(List<Object> form, List<Map<String, Object>> half) {
        if (half.isEmpty()) {
            return;
        }
        if (half.size() == 1) {
            form.add(half.get(0));
        } else {
            List<Object> cols = new ArrayList<>();
            for (Map<String, Object> f : half) {
                cols.add(Json.obj("type", "col", "span", 12 / half.size(), "children", new ArrayList<>(List.of(f))));
            }
            form.add(Json.obj("type", "row", "children", cols));
        }
        half.clear();
    }

    /** Deep copy through JSON (the builder's undo and the AI's edits never touch the original). */
    @SuppressWarnings("unchecked")
    public static Map<String, Object> copy(Map<String, Object> d) {
        return (Map<String, Object>) Json.parse(Json.write(d));
    }
}
