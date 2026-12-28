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
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.15.0: a data grid for a model, made by rules (no AI): a server-side DataTables page with search, column
 * filters, sorting, paging, footer totals and formatted values; add / edit / view in a window; inline edit (double
 * click a cell); delete and bulk delete; export to Excel, CSV, PDF and print; import from CSV, Excel and JSON with
 * column matching, validation of every row and add / update by a key. The rules of the model's columns are the
 * CRUD generator's. Per grid: a controller, a view, a route group and a feature test; shared once by every grid:
 * app/Support/JrGrid (query, Excel writer, file reader, importer), public/vendor/jrgrid (script and styles) and the
 * print view. Shared files are never overwritten.
 */
public final class GridGenerator {

    /** One column of the grid. */
    public static final class Column {
        public String name = "";
        public String label = "";
        /** The field's type (EntitySpec), or "key" for the primary key. */
        public String type = "string";
        public boolean show = true;
        public boolean search;
        public boolean sort = true;
        public boolean inline;
        public boolean form = true;
        public boolean total;
        /** text, money, number, date, datetime, boolean, badge */
        public String format = "text";
        public boolean required;
        public final List<String> options = new ArrayList<>();
        /** For a foreign key: the relation method of the model ("" = none) and the related model. */
        public String relation = "";
        public String related = "";
        /** 0.16.0: the related table's column shown and searched (name, title ...); "" = its key. */
        public String labelColumn = "";
        /** 0.16.0: a foreign key whose choices depend on another field of the form (states of the country chosen). */
        public String dependsOn = "";
        public String dependsBy = "";
        /** 0.16.0: columns of this form filled from the chosen related record: this column -> the related column. */
        public final java.util.Map<String, String> fill = new java.util.LinkedHashMap<>();
        /** 0.16.0: shown only when another field has one of these values: "status=shipped,lost" ("" = always). */
        public String showIf = "";
        /** 0.16.0: the step of the add / edit window (1 = the first; one step = no steps). */
        public int step = 1;
        EntitySpec.Field field;
    }

    /** What to make. */
    public static final class Spec {
        public EntitySpec entity;
        public final List<Column> columns = new ArrayList<>();
        public boolean modal = true;
        public boolean inline = true;
        public boolean delete = true;
        public boolean bulk = true;
        public boolean importOn = true;
        public final List<String> export = new ArrayList<>(List.of("xlsx", "csv", "pdf", "print"));
        public String title = "";
        /** The URL of the page: /orders/grid */
        public String url = "";
        public String middleware = "";
        public String importKey = "";
        public String controller = "";
        public boolean tests = true;
        /** 0.16.0: a page for each record with its related records (grids of the models that point to it). */
        public boolean page = true;
        /** The models that point to this one (model -> their foreign key), found by defaults(). */
        public final java.util.Map<String, String> children = new java.util.LinkedHashMap<>();
        /** 0.18.0: the controller calls a hooks class of its own (app/Hooks/{Model}GridHooks.php, written once). */
        public boolean hooks = true;
        /** 0.18.0: make the files again even when they were changed outside their keep blocks. */
        public boolean force;
    }

    private final LaravelProfile p;
    private final Spec g;
    private final EntitySpec s;
    private final List<Change> changes = new ArrayList<>();
    public final List<String> notes = new ArrayList<>();

    public GridGenerator(LaravelProfile p, Spec g) {
        this.p = p;
        this.g = g;
        this.s = g.entity;
    }

    // ---------------------------------------------------------------- defaults

    private static final Pattern MONEY = Pattern.compile("(?i).*(price|amount|total|cost|balance|monto|importe|precio|salary|"
            + "salario|fee|tax|impuesto|subtotal|pago|payment|valor|value)$");

    /** A grid with every column of the model and the usual choices. {@code model}: its relations (or null). */
    public static Spec defaults(LaravelProfile p, EntitySpec s, LaravelIndex.Model model) {
        Spec g = new Spec();
        g.entity = s;
        g.title = Inflector.studly(Inflector.plural(Inflector.snake(s.model))).replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ");
        String base = s.routeBase.isEmpty() ? Inflector.table(s.model) : s.routeBase;
        g.url = "/" + Inflector.kebab(base).replace('_', '-') + "/grid";
        g.middleware = p.auth ? "auth" : "";
        g.controller = s.model + "GridController";
        Column key = new Column();
        key.name = s.primaryKey;
        key.label = s.primaryKey.equals("id") ? "ID" : label(s.primaryKey);
        key.type = "key";
        key.format = "number";
        key.form = false;
        key.sort = true;
        key.show = true;
        g.columns.add(key);
        String unique = "";
        for (EntitySpec.Field f : s.fields) {
            Column c = new Column();
            c.field = f;
            c.name = f.name;
            c.label = label(f.isForeign() ? f.name.replaceFirst("_id$", "") : f.name);
            c.type = f.type;
            c.required = !f.nullable && f.defaultValue == null && !f.type.equals("boolean");
            c.options.addAll(f.options);
            switch (f.type) {
                case "decimal":
                case "float":
                    c.format = MONEY.matcher(f.name).matches() ? "money" : "number";
                    c.total = MONEY.matcher(f.name).matches() || f.name.matches("(?i).*(qty|quantity|cantidad)$");
                    break;
                case "integer":
                case "bigInteger":
                    c.format = "number";
                    c.total = f.name.matches("(?i).*(qty|quantity|cantidad|count|units)$");
                    break;
                case "boolean":
                    c.format = "boolean";
                    break;
                case "date":
                    c.format = "date";
                    break;
                case "datetime":
                case "timestamp":
                    c.format = "datetime";
                    break;
                case "enum":
                    c.format = "badge";
                    break;
                default:
                    c.format = "text";
            }
            if (f.type.equals("string") && IMAGE.matcher(f.name).matches()) {
                c.format = "image";
            } else if (f.type.equals("string") && FILE.matcher(f.name).matches()) {
                c.format = "file";
            }
            c.search = f.type.matches("string|email|url|enum|uuid") || f.type.equals("text");
            c.sort = !f.type.matches("text|json");
            c.show = !f.type.matches("text|json");
            c.form = !f.type.matches("json|uuid");
            c.inline = c.form && !f.type.equals("text");
            if (c.format.equals("image") || c.format.equals("file")) {
                c.inline = false;
                c.search = false;
                c.sort = false;
            }
            if (f.isForeign()) {
                c.related = f.relatedModel();
                c.labelColumn = labelColumn(p.tables.get(f.references));
                String rel = f.relationName();
                if (model != null && model.relations.containsKey(rel)) {
                    c.relation = rel;
                }
            }
            if (f.unique && unique.isEmpty()) {
                unique = f.name;
            }
            g.columns.add(c);
        }
        g.importKey = unique.isEmpty() ? s.primaryKey : unique;
        // linked choices and auto-fill, from the related tables' columns
        for (Column b : g.columns) {
            if (!b.type.equals("foreign") || b.field == null) {
                continue;
            }
            java.util.Map<String, String> ref = p.tables.get(b.field.references);
            if (ref == null) {
                continue;
            }
            for (Column a : g.columns) {
                if (a != b && a.type.equals("foreign") && ref.containsKey(a.name)) {
                    b.dependsOn = a.name;
                    b.dependsBy = a.name;
                }
            }
            for (Column x : g.columns) {
                if (x != b && x.form && !x.type.matches("foreign|key") && !x.format.matches("image|file") && ref.containsKey(x.name)
                        && !x.name.equals(b.labelColumn) && !x.name.matches("id|created_at|updated_at|deleted_at|name|title|code|number|status")) {
                    b.fill.put(x.name, x.name);
                }
            }
        }
        // the models that point to this one: their grids on the record's page
        String fk = Inflector.snake(s.model) + "_id";
        LaravelIndex idx = LaravelIndex.of(p);
        for (java.util.Map.Entry<String, java.util.Map<String, String>> t : p.tables.entrySet()) {
            if (t.getValue().containsKey(fk) && !t.getKey().equals(s.table)) {
                LaravelIndex.Model child = idx.modelOfTable(t.getKey());
                if (child != null) {
                    g.children.put(child.name, fk);
                }
            }
        }
        g.page = !g.children.isEmpty();
        return g;
    }

    private static final Pattern IMAGE = Pattern.compile("(?i)(?:.*_)?(?:photo|image|picture|avatar|logo|thumbnail|foto|imagen|picture)(?:_path|_url)?");
    private static final Pattern FILE = Pattern.compile("(?i)(?:.*_)?(?:file|attachment|document|archivo|adjunto|documento|pdf)(?:_path)?");

    /** The column of a table that names a record: name, title, label ... else its first text column; "" = none known. */
    static String labelColumn(java.util.Map<String, String> cols) {
        if (cols == null) {
            return "";
        }
        for (String n : new String[] {"name", "title", "label", "full_name", "nombre", "titulo", "description", "code", "number", "email"}) {
            if (cols.containsKey(n)) {
                return n;
            }
        }
        for (java.util.Map.Entry<String, String> c : cols.entrySet()) {
            if (c.getValue().equals("string") && !c.getKey().endsWith("_id") && !c.getKey().matches("password|remember_token")) {
                return c.getKey();
            }
        }
        return "";
    }

    /** The models of the project, for the dialog. */
    public static List<String> models(LaravelProfile p) {
        List<String> out = new ArrayList<>(LaravelIndex.of(p).models.keySet());
        out.sort(String::compareToIgnoreCase);
        return out;
    }

    /**
     * The grid of a model with the usual choices: its columns from the database when its structure is known (types,
     * sizes, keys), else from the migrations. Null when the model's table is not found.
     */
    public static Spec forModel(LaravelProfile p, String model, DbSchema db) {
        EntitySpec s = entity(p, model, db);
        return s == null ? null : defaults(p, s, LaravelIndex.of(p).models.get(model));
    }

    /** 0.16.0: the description of a model's table (database, else migrations with their modifiers), or null. */
    public static EntitySpec entity(LaravelProfile p, String model, DbSchema db) {
        LaravelIndex idx = LaravelIndex.of(p);
        LaravelIndex.Model m = idx.models.get(model);
        EntitySpec s = null;
        if (db != null && m != null && !m.table.isEmpty()) {
            DbSchema.Table t = db.tableOrView(m.table);
            if (t != null) {
                s = new TableImporter(p, db).spec(t, model, false);
                s.routeBase = Inflector.table(model);
            }
        }
        if (s == null) {
            s = new Generators(p).specOf(model);
            if (s != null) {
                fromMigrations(p, s);
            }
        }
        return s;
    }

    private static final Pattern MIGRATION_COLUMN = Pattern.compile("\\$table\\s*->\\s*(\\w+)\\(\\s*['\"](\\w+)['\"]\\s*(?:,\\s*(\\[[^\\]]*\\]|\\d+(?:\\s*,\\s*\\d+)?))?\\s*\\)([^;]*);");

    /** What the migrations say beyond the type: nullable, unique, default, size, enum choices (when no database is read). */
    static void fromMigrations(LaravelProfile p, EntitySpec s) {
        java.nio.file.Path dir = p.root.resolve("database/migrations");
        if (!java.nio.file.Files.isDirectory(dir)) {
            return;
        }
        String table = s.table.replaceFirst("^.*\\.", "");
        List<java.nio.file.Path> files = new ArrayList<>();
        try (java.util.stream.Stream<java.nio.file.Path> st = java.nio.file.Files.list(dir)) {
            st.filter(f -> f.toString().endsWith(".php")).sorted().forEach(files::add);
        } catch (IOException ex) {
            return;
        }
        Pattern block = Pattern.compile("Schema::(?:create|table)\\(\\s*['\"]" + Pattern.quote(table) + "['\"]");
        for (java.nio.file.Path f : files) {
            String text;
            try {
                text = java.nio.file.Files.readString(f, StandardCharsets.UTF_8);
            } catch (IOException ex) {
                continue;
            }
            Matcher b = block.matcher(text);
            while (b.find()) {
                int open = text.indexOf('{', b.end());
                int close = open < 0 ? -1 : net.microrepair.jrnetbeanspilot.laravel.rad.PhpSource.matching(text, open);
                if (close < 0) {
                    continue;
                }
                Matcher c = MIGRATION_COLUMN.matcher(text.substring(open, close));
                while (c.find()) {
                    for (EntitySpec.Field fld : s.fields) {
                        if (!fld.name.equals(c.group(2))) {
                            continue;
                        }
                        String mods = c.group(4) == null ? "" : c.group(4);
                        fld.nullable = mods.contains("->nullable(");
                        fld.unique = mods.contains("->unique(");
                        fld.index = mods.contains("->index(");
                        fld.onDelete = mods.contains("cascadeOnDelete") || mods.contains("onDelete('cascade')") ? "cascade"
                                : mods.contains("nullOnDelete") || mods.contains("onDelete('set null')") ? "set null"
                                : mods.contains("restrictOnDelete") || mods.contains("onDelete('restrict')") ? "restrict" : "";
                        Matcher con = Pattern.compile("->constrained\\(\\s*['\"](\\w+)['\"]").matcher(mods);
                        if (con.find()) {
                            fld.references = con.group(1);
                        }
                        Matcher d = Pattern.compile("->default\\(\\s*([^)]*)\\)").matcher(mods);
                        if (d.find()) {
                            fld.defaultValue = d.group(1).replaceAll("^['\"]|['\"]$", "");
                        }
                        String arg = c.group(3) == null ? "" : c.group(3);
                        if (c.group(1).equals("enum") && arg.startsWith("[")) {
                            fld.type = "enum";
                            fld.options.clear();
                            Matcher o = Pattern.compile("['\"]([^'\"]*)['\"]").matcher(arg);
                            while (o.find()) {
                                fld.options.add(o.group(1));
                            }
                        } else if (c.group(1).equals("string") && arg.matches("\\d+")) {
                            fld.length = Integer.parseInt(arg);
                        }
                    }
                }
            }
        }
    }

    static String label(String name) {
        String t = name.replace('_', ' ').replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ").strip();
        return t.isEmpty() ? name : Character.toUpperCase(t.charAt(0)) + t.substring(1).toLowerCase(Locale.ROOT);
    }

    // ---------------------------------------------------------------- generate

    public String slug() {
        return Inflector.kebab(s.routeBase.isEmpty() ? Inflector.table(s.model) : s.routeBase).replace('_', '-');
    }

    /** The route names: orders-grid.index */
    public String routeName() {
        return slug() + "-grid";
    }

    public String view() {
        return slug().replace('-', '_') + ".grid";
    }

    /** The changes to review. */
    public List<Change> generate() {
        if (!g.controller.matches("(?:[A-Z]\\w*/)*[A-Z]\\w*")) {
            throw new IllegalArgumentException("The controller must be a class name such as OrderGridController");
        }
        if (!g.url.matches("/[A-Za-z0-9_\\-/{}]*")) {
            throw new IllegalArgumentException("The grid's URL must start with / (for example /orders/grid)");
        }
        boolean any = false;
        for (Column c : g.columns) {
            any |= c.show;
        }
        if (!any) {
            throw new IllegalArgumentException("Show at least one column");
        }
        shared("app/Support/JrGrid/GridQuery.php", "GridQuery.php");
        if (g.export.contains("xlsx")) {
            shared("app/Support/JrGrid/XlsxWriter.php", "XlsxWriter.php");
        }
        if (g.importOn) {
            shared("app/Support/JrGrid/SheetReader.php", "SheetReader.php");
            shared("app/Support/JrGrid/GridImporter.php", "GridImporter.php");
        }
        shared("public/vendor/jrgrid/jrgrid.js", "jrgrid.js");
        shared("public/vendor/jrgrid/jrgrid.css", "jrgrid.css");
        if (g.export.contains("pdf") || g.export.contains("print")) {
            shared("resources/views/vendor/jrgrid/print.blade.php", "print.blade.php");
        }
        if (g.hooks && !p.exists(hooksFile())) {
            changes.add(Change.create(hooksFile(), hooks(), "Your code for this grid: rows, saving, deleting (written once; never made again)"));
        }
        put("app/Http/Controllers/" + g.controller + ".php", controller(), "The grid's controller: data, add / edit / inline edit, delete, export, import");
        put("resources/views/" + view().replace('.', '/') + ".blade.php", page(), "The grid's page");
        if (g.page && !g.children.isEmpty()) {
            put("resources/views/" + slug().replace('-', '_') + "/page.blade.php", recordPage(), "A record's page with its related records");
        }
        routes();
        if (g.page && !g.children.isEmpty()) {
            children();
        }
        if (g.tests) {
            put("tests/Feature/" + s.model + "GridTest.php", tests(), "Feature tests of the grid (page, data, export, import preview)");
        }
        if (g.export.contains("pdf") && !p.read("composer.json").contains("barryvdh/laravel-dompdf")) {
            notes.add("PDF: without barryvdh/laravel-dompdf the PDF button opens the print page (the browser saves it as PDF). "
                    + "For a real PDF file: composer require barryvdh/laravel-dompdf");
        }
        if (g.columns.stream().anyMatch(c -> c.form && (c.format.equals("image") || c.format.equals("file")))
                && !java.nio.file.Files.exists(p.root.resolve("public/storage"))) {
            notes.add("Uploads are kept on the public disk: run php artisan storage:link once so their links work.");
        }
        if (g.importOn) {
            notes.add("Import keeps the uploaded file in storage/app/jrgrid-imports until the import runs (old files are removed after a day).");
        }
        return changes;
    }

    private String raw(String rel) {
        java.nio.file.Path f = p.root.resolve(rel);
        try {
            return java.nio.file.Files.isRegularFile(f) ? java.nio.file.Files.readString(f, StandardCharsets.UTF_8) : "";
        } catch (IOException | RuntimeException ex) {
            return p.read(rel);
        }
    }

    private void put(String path, String made, String why) {
        String before = raw(path);
        Regen.Result r = Regen.apply(path, p.exists(path) ? before : "", made, g.force);
        if (r.text == null) {
            notes.add(r.note);
            return;
        }
        made = r.text;
        String text = before.contains("\r\n") ? made.replace("\r\n", "\n").replace("\n", "\r\n") : made;
        if (p.exists(path)) {
            if (!before.equals(text)) {
                changes.add(Change.edit(path, before, text, why + " (made again: the review shows what changes)"));
            }
        } else {
            changes.add(Change.create(path, text, why));
        }
    }

    /** The shared files as 0.15.0 wrote them (sha-256 of the LF text): updated when they were not changed by hand. */
    private static final java.util.Map<String, String> OLD = java.util.Map.of(
            "GridImporter.php", "eeb5c6ed91a7def94e1ab35a23c7be06d73384a85c7c2ef81d8169a32e38ee66",
            "GridQuery.php", "4cb2f0a30990ca48412d0fea0190a40d8f29adf395fefbf4f7baf8ae3854122e",
            "SheetReader.php", "541686ccfe6c80cc8834f31ec0c9e25cb4c7586daa1cc2400f9c54d00379bc15",
            "XlsxWriter.php", "3a785a1e2edb9efcfcfad498c11db117d4423b6aeb3529b370482963a0671d89",
            "jrgrid.css", "40af3d42c745281da08f3cd931408ee3ef774a6d0fe63738eb058ff6c9edcf62",
            "jrgrid.js", "64d1f1292f13432244cc7a92ec8b095851b583546099324bc5a5da93feffcc3b",
            "print.blade.php", "9c62b73fdcd66b75f4600a11cf4e9294ce46c36f2ce7317a43211307a6276b20");

    /** The shared files 0.16.0 and 0.17.0 wrote that this version changes (sha-256 of the LF text). */
    private static final java.util.Map<String, String> OLD16 = java.util.Map.of(
            "jrgrid.js", "c905bdf6973d71ab4fcfcfb988f907a2350dfa1a99c40bf22b749e3f64caa031");

    /**
     * A file every grid uses: written once and not replaced when it was changed by hand. A copy an older version of
     * the plugin wrote, never changed, is updated to this version's.
     */
    private void shared(String path, String resource) {
        String now = resource(resource);
        if (!p.exists(path)) {
            changes.add(Change.create(path, now, "Shared by every data grid (written once; change it freely)"));
            return;
        }
        String before = raw(path);
        String lf = before.replace("\r\n", "\n");
        if (lf.equals(now)) {
            return;
        }
        if (sha256(lf).equals(OLD.get(resource)) || sha256(lf).equals(OLD16.get(resource))) {
            String text = before.contains("\r\n") ? now.replace("\n", "\r\n") : now;
            changes.add(Change.edit(path, before, text, "Shared by every data grid: updated to this version (it was not changed by hand)"));
        } else {
            notes.add(path + " was changed by hand, so it was kept. The new features of this version need its new copy: "
                    + "compare it with a new grid's (move yours aside and make the grid again).");
        }
    }

    static String sha256(String text) {
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder b = new StringBuilder();
            for (byte x : d) {
                b.append(String.format("%02x", x));
            }
            return b.toString();
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    static String resource(String name) {
        try (InputStream in = GridGenerator.class.getResourceAsStream("/net/microrepair/jrnetbeanspilot/laravel/grid/" + name + ".tpl")) {
            if (in == null) {
                throw new IllegalStateException("Missing template " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** 0.18.0: every word jrgrid.js shows (key -&gt; English); the controller passes them through __(). */
    static final java.util.Map<String, String> TEXTS = new java.util.LinkedHashMap<>();

    static {
        String[] t = {"add", "Add", "edit", "Edit", "view", "View", "save", "Save", "close", "Close", "back", "Back", "next", "Next",
            "bulk", "Delete selected", "confirm", "Delete this record?", "confirmBulk", "Delete the selected records?", "deleted", "Deleted.",
            "deletedMany", "deleted.", "saved", "Saved.", "added", "Added.", "import", "Import", "importRun", "Import", "search", "Search...",
            "chooseFirst", "Choose the field it depends on first", "none", "Nothing found", "more", "More: type to narrow it",
            "drop", "Drop a file here or choose one", "excel", "Excel", "csv", "CSV", "pdf", "PDF", "print", "Print",
            "importHelp", "Choose a CSV, Excel (.xlsx) or JSON file. Its first row names the columns.", "skip", "(not imported)",
            "rowsInFile", "rows in the file.", "heading", "In the file", "column", "Column", "example", "First value", "mode", "Rows:",
            "modeInsert", "Add new rows", "modeUpsert", "Add new rows, update the ones found", "modeUpdate", "Only update the rows found",
            "key", "found by", "allOrNothing", "All or nothing: when a row has an error, nothing is imported", "inserted", "added",
            "updated", "updated", "skipped", "skipped", "rolledBack", "nothing was imported because some rows have errors", "line", "Line",
            "problem", "Problem", "refused", "not deleted (refused)",
            "dtSearch", "Search:", "dtInfo", "Showing _START_ to _END_ of _TOTAL_ rows", "dtEmpty", "No rows", "dtInfoEmpty", "No rows",
            "dtFiltered", "(filtered from _MAX_ rows)", "dtLength", "Show _MENU_ rows", "dtLoading", "Loading...", "dtNotFound", "Nothing found",
            "dtFirst", "First", "dtLast", "Last", "dtNext", "Next", "dtPrevious", "Previous"};
        for (int i = 0; i < t.length; i += 2) {
            TEXTS.put(t[i], t[i + 1]);
        }
    }

    // ---------------------------------------------------------------- the controller

    private static String q(String s) {
        return "'" + s.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }

    private String var() {
        return "$" + Inflector.camel(Inflector.snake(s.model));
    }

    private String param() {
        return Inflector.snake(s.model);
    }

    private List<Column> fields() {
        List<Column> out = new ArrayList<>();
        for (Column c : g.columns) {
            if (!c.type.equals("key")) {
                out.add(c);
            }
        }
        return out;
    }

    private List<String> with() {
        List<String> w = new ArrayList<>();
        for (Column c : g.columns) {
            if (!c.relation.isEmpty() && !w.contains(c.relation)) {
                w.add(c.relation);
            }
        }
        return w;
    }

    /** The rules of a column as PHP items; unique rules ignore the record being changed. */
    private List<String> rules(Column c) {
        if (c.field == null) {
            return List.of();
        }
        List<String> r = new ArrayList<>(new CrudGenerator(p, s).rules(c.field, false));
        if (c.format.equals("image") || c.format.equals("file")) {
            r = new ArrayList<>(List.of("'nullable'", c.format.equals("image") ? "'image'" : "'file'", "'max:10240'"));
        }
        String[] cond = showIf(c);
        if (cond != null) {
            r.add(0, q("exclude_unless:" + cond[0] + "," + cond[1]));
        }
        for (int k = 0; k < r.size(); k++) {
            Matcher m = Pattern.compile("^'unique:([^,']+),([^']+)'$").matcher(r.get(k));
            if (m.matches()) {
                r.set(k, "Rule::unique(" + q(m.group(1)) + ", " + q(m.group(2)) + ")->ignore($record?->getKey(), " + q(s.primaryKey) + ")");
            }
        }
        return r;
    }

    /** "status=shipped,lost" -> {"status", "shipped,lost"}; null when there is no condition. */
    static String[] showIf(Column c) {
        Matcher m = Pattern.compile("^\\s*(\\w+)\\s*=\\s*(.+?)\\s*$").matcher(c.showIf == null ? "" : c.showIf);
        return m.matches() ? new String[] {m.group(1), m.group(2).replaceAll("\\s*,\\s*", ",")} : null;
    }

    private String value(Column c, String v) {
        switch (c.format) {
            case "money":
            case "number":
                return c.type.matches("integer|bigInteger|key|foreign") ? v + " === null ? null : (int) " + v : v + " === null ? null : (float) " + v;
            case "boolean":
                return v + " === null ? null : (bool) " + v;
            case "date":
                return v + " instanceof \\DateTimeInterface ? " + v + "->format('Y-m-d') : " + v;
            case "datetime":
                return v + " instanceof \\DateTimeInterface ? " + v + "->format('Y-m-d H:i:s') : " + v;
            default:
                return v;
        }
    }

    private String labelExpr(Column c, String r) {
        String rel = r + "->" + c.relation;
        if (!c.labelColumn.isEmpty()) {
            return rel + "?->" + c.labelColumn;
        }
        return rel + " ? (" + rel + "->name ?? " + rel + "->title ?? " + rel + "->label ?? " + rel + "->description ?? " + r + "->" + c.name + ") : null";
    }

    String controller() {
        String model = s.model;
        String ns = "App\\Http\\Controllers" + (g.controller.contains("/") ? "\\" + g.controller.substring(0, g.controller.lastIndexOf('/')).replace('/', '\\') : "");
        String cls = g.controller.substring(g.controller.lastIndexOf('/') + 1);
        Set<String> uses = new LinkedHashSet<>();
        uses.add("App\\Models\\" + model);
        uses.add("App\\Support\\JrGrid\\GridQuery");
        if (g.importOn) {
            uses.add("App\\Support\\JrGrid\\GridImporter");
        }
        if (g.export.contains("xlsx")) {
            uses.add("App\\Support\\JrGrid\\XlsxWriter");
        }
        uses.add("Illuminate\\Http\\Request");
        if (g.columns.stream().anyMatch(c -> c.format.equals("image") || c.format.equals("file"))) {
            uses.add("Illuminate\\Support\\Facades\\Storage");
            uses.add("Illuminate\\Support\\Str");
        }
        if (!ns.equals("App\\Http\\Controllers")) {
            uses.add("App\\Http\\Controllers\\Controller");
        }
        if (g.hooks) {
            uses.add("App\\Hooks\\" + model + "GridHooks");
        }
        boolean hk = g.hooks;
        StringBuilder rulesBody = new StringBuilder();
        boolean ruleClass = false;
        for (Column c : fields()) {
            if (!c.form) {
                continue;
            }
            List<String> r = rules(c);
            if (r.isEmpty()) {
                continue;
            }
            ruleClass |= String.join(",", r).contains("Rule::");
            rulesBody.append("            ").append(q(c.name)).append(" => [").append(String.join(", ", r)).append("],\n");
        }
        if (ruleClass) {
            uses.add("Illuminate\\Validation\\Rule");
        }
        List<String> sorted = new ArrayList<>(uses);
        sorted.sort(String::compareToIgnoreCase);
        String v = var();
        StringBuilder b = new StringBuilder("<?php\n\nnamespace ").append(ns).append(";\n\n");
        for (String u : sorted) {
            b.append("use ").append(u).append(";\n");
        }
        b.append("// @jrpilot-keep uses begin\n// @jrpilot-keep uses end\n");
        b.append("\n/**\n * The data grid of ").append(g.title).append(" (made by JR NetBeans Pilot): search, filters, sorting, totals,\n")
                .append(" * add / edit / inline edit, delete").append(g.export.isEmpty() ? "" : ", export").append(g.importOn ? ", import" : "")
                .append(".\n * The columns are described once, in $columns. Made again by the plugin, this file keeps what is inside its\n")
                .append(" * @jrpilot-keep blocks").append(hk ? "; your rules for saving, deleting and the rows go in app/Hooks/" + model + "GridHooks.php" : "")
                .append(".\n */\n");
        b.append("class ").append(cls).append(" extends Controller\n{\n");
        b.append("    protected string $title = ").append(q(g.title)).append(";\n\n");
        b.append("    /** Every column of the grid: label, type, format and what the grid does with it. */\n");
        b.append("    protected array $columns = [\n");
        for (Column c : g.columns) {
            b.append("        ").append(q(c.name)).append(" => [")
                    .append("'label' => ").append(q(c.label))
                    .append(", 'type' => ").append(q(c.type))
                    .append(", 'format' => ").append(q(c.format))
                    .append(", 'show' => ").append(c.show)
                    .append(", 'search' => ").append(c.search)
                    .append(", 'sort' => ").append(c.sort)
                    .append(", 'inline' => ").append(g.inline && c.inline)
                    .append(", 'form' => ").append(c.form)
                    .append(", 'total' => ").append(c.total)
                    .append(", 'required' => ").append(c.required);
            if (!c.related.isEmpty()) {
                b.append(", 'related' => ").append(q(c.related)).append(", 'labelColumn' => ").append(q(c.labelColumn));
            }
            if (!c.dependsOn.isEmpty()) {
                b.append(", 'depends' => ['on' => ").append(q(c.dependsOn)).append(", 'by' => ").append(q(c.dependsBy)).append("]");
            }
            if (!c.fill.isEmpty()) {
                List<String> f = new ArrayList<>();
                c.fill.forEach((k, x) -> f.add(q(k) + " => " + q(x)));
                b.append(", 'fill' => [").append(String.join(", ", f)).append("]");
            }
            String[] cond = showIf(c);
            if (cond != null) {
                List<String> vals = new ArrayList<>();
                for (String x : cond[1].split(",")) {
                    vals.add(q(x));
                }
                b.append(", 'showIf' => ['field' => ").append(q(cond[0])).append(", 'values' => [").append(String.join(", ", vals)).append("]]");
            }
            if (c.step > 1) {
                b.append(", 'step' => ").append(c.step);
            }
            if (!c.options.isEmpty()) {
                List<String> o = new ArrayList<>();
                c.options.forEach(x -> o.add(q(x)));
                b.append(", 'options' => [").append(String.join(", ", o)).append("]");
            }
            b.append("],\n");
        }
        b.append("    ];\n\n");
        b.append("    public function index()\n    {\n        return view(").append(q(view())).append(", ['grid' => $this->config(), 'title' => $this->title]);\n    }\n\n");
        b.append("    /** The rows of the grid (server-side DataTables). */\n");
        b.append("    public function data(Request $request)\n    {\n");
        b.append("        return response()->json(GridQuery::data($this->query(), $request, $this->columns, ").append(q(s.primaryKey))
                .append(",\n            fn (").append(model).append(" $record) => $this->row($record), $this->totals()));\n    }\n\n");
        b.append("    public function show(").append(model).append(" ").append(v).append(")\n    {\n        return response()->json($this->row(").append(v).append("));\n    }\n\n");
        b.append("    public function store(Request $request)\n    {\n        $data = ").append(hk ? "$this->hooks()->saving(" : "")
                .append("$this->files($request, $request->validate($this->rules()))").append(hk ? ", null, $request)" : "").append(";\n");
        b.append("        $record = new ").append(model).append("();\n        $record->forceFill($data)->save();\n");
        b.append(hk ? "        $this->hooks()->saved($record, true, $request);\n\n" : "\n");
        b.append("        return response()->json($this->row($record->refresh()), 201);\n    }\n\n");
        b.append("    public function update(Request $request, ").append(model).append(" ").append(v).append(")\n    {\n");
        b.append("        $data = ").append(hk ? "$this->hooks()->saving(" : "").append("$this->files($request, $request->validate($this->rules(").append(v).append(")))")
                .append(hk ? ", " + v + ", $request)" : "").append(";\n        ").append(v).append("->forceFill($data)->save();\n");
        b.append(hk ? "        $this->hooks()->saved(" + v + ", false, $request);\n\n" : "\n");
        b.append("        return response()->json($this->row(").append(v).append("->refresh()));\n    }\n\n");
        b.append("    /** Inline edit: one column of one row. */\n");
        b.append("    public function field(Request $request, ").append(model).append(" ").append(v).append(")\n    {\n");
        b.append("        $field = (string) $request->input('field');\n");
        b.append("        abort_unless(! empty($this->columns[$field]['inline']), 422, 'This column cannot be changed in the grid.');\n");
        b.append("        $data = $request->validate(['value' => $this->rules(").append(v).append(")[$field] ?? []]);\n");
        if (hk) {
            b.append("        ").append(v).append("->forceFill($this->hooks()->saving([$field => $data['value']], ").append(v).append(", $request))->save();\n");
            b.append("        $this->hooks()->saved(").append(v).append(", false, $request);\n\n");
        } else {
            b.append("        ").append(v).append("->forceFill([$field => $data['value']])->save();\n\n");
        }
        b.append("        return response()->json($this->row(").append(v).append("->refresh()));\n    }\n\n");
        b.append("    public function destroy(").append(model).append(" ").append(v).append(")\n    {\n");
        if (hk) {
            b.append("        if (is_string($refused = $this->hooks()->deleting(").append(v).append("))) {\n")
                    .append("            return response()->json(['message' => $refused], 422);\n        }\n");
        }
        b.append("        ").append(v).append("->delete();\n\n        return response()->json(['deleted' => 1]);\n    }\n\n");
        b.append("    public function bulkDestroy(Request $request)\n    {\n");
        b.append("        $ids = $request->validate(['ids' => ['required', 'array', 'max:1000'], 'ids.*' => ['required']])['ids'];\n");
        b.append("        $deleted = 0;\n").append(hk ? "        $refused = 0;\n" : "").append("        foreach ($this->query()->whereKey($ids)->get() as $record) {\n");
        if (hk) {
            b.append("            if (is_string($this->hooks()->deleting($record))) {\n                $refused++;\n                continue;\n            }\n");
        }
        b.append("            $record->delete();\n            $deleted++;\n        }\n\n");
        b.append("        return response()->json(['deleted' => $deleted").append(hk ? ", 'refused' => $refused" : "").append("]);\n    }\n\n");
        // options of foreign keys
        b.append("    /** The choices of a foreign key column: searched (q), of the parent chosen (parent), or one (id). */\n");
        b.append("    public function options(Request $request, string $field)\n    {\n");
        b.append("        $c = $this->columns[$field] ?? null;\n        abort_unless($c && $c['type'] === 'foreign' && ! empty($c['related']), 404);\n");
        b.append("        $model = '\\\\App\\\\Models\\\\'.$c['related'];\n        $label = $c['labelColumn'] ?: null;\n        $query = $model::query();\n");
        b.append("        $q = trim((string) $request->input('q', ''));\n");
        b.append("        if ($q !== '' && $label) {\n            $query->where($label, 'like', '%'.str_replace(['\\\\', '%', '_'], ['\\\\\\\\', '\\\\%', '\\\\_'], $q).'%');\n        }\n");
        b.append("        if (! empty($c['depends']) && $request->filled('parent')) {\n            $query->where($c['depends']['by'], $request->input('parent'));\n        }\n");
        b.append("        if ($request->filled('id')) {\n            $query->whereKey($request->input('id'));\n        }\n");
        b.append("        $rows = ($label ? $query->orderBy($label) : $query)->limit(21)->get();\n\n");
        b.append("        return response()->json([\n            'items' => $rows->take(20)->map(fn ($r) => ['id' => $r->getKey(), 'label' => (string) ($label ? $r->{$label} : $r->getKey()),\n");
        b.append("                'fill' => array_map(fn ($from) => $r->{$from}, $c['fill'] ?? [])])->values(),\n            'more' => $rows->count() > 20,\n        ]);\n    }\n\n");
        if (g.page && !g.children.isEmpty()) {
            pageMethod(b, model, v);
        }
        if (!g.export.isEmpty()) {
            exportMethod(b, model);
        }
        if (g.importOn) {
            b.append("    public function importPreview(Request $request)\n    {\n        $request->validate(['file' => ['required', 'file', 'max:20480']]);\n\n");
            b.append("        try {\n            return response()->json(GridImporter::preview($request->file('file'), $this->importable()));\n");
            b.append("        } catch (\\RuntimeException $e) {\n            return response()->json(['message' => $e->getMessage()], 422);\n        }\n    }\n\n");
            b.append("    public function importRun(Request $request)\n    {\n");
            b.append("        $in = $request->validate(['token' => ['required', 'string'], 'mapping' => ['required', 'array'],\n");
            b.append("            'mode' => ['required', 'in:insert,update,upsert'], 'key' => ['nullable', 'string'], 'allOrNothing' => ['boolean']]);\n");
            b.append("        $mapping = array_map(fn ($c) => in_array($c, $this->importable(), true) ? $c : '', $in['mapping']);\n");
            b.append("        $key = in_array($in['key'] ?? '', $this->importable(), true) ? $in['key'] : null;\n");
            b.append("        $types = array_map(fn ($c) => $c['type'], $this->columns);\n\n");
            b.append("        try {\n            return response()->json(GridImporter::run($in['token'], ").append(model).append("::class, $mapping, $in['mode'], $key,\n");
            b.append("                fn (?").append(model).append(" $record) => $this->rules($record), $types, (bool) ($in['allOrNothing'] ?? false)));\n");
            b.append("        } catch (\\RuntimeException $e) {\n            return response()->json(['message' => $e->getMessage()], 422);\n        }\n    }\n\n");
        }
        // helpers
        b.append("    /** The query of the grid (and of the exports). */\n    protected function query()\n    {\n        return ").append(hk ? "$this->hooks()->query(" : "").append(model).append("::query()");
        if (!with().isEmpty()) {
            List<String> w = new ArrayList<>();
            with().forEach(x -> w.add(q(x)));
            b.append("->with([").append(String.join(", ", w)).append("])");
        }
        b.append(hk ? ", request())" : "").append(";\n    }\n\n");
        b.append("    /** The validation rules (the record being changed, or null for a new one). */\n");
        b.append("    protected function rules(?").append(model).append(" $record = null): array\n    {\n        return ").append(hk ? "$this->hooks()->rules(" : "")
                .append("[\n").append(rulesBody).append("        ]").append(hk ? ", $record)" : "").append(";\n    }\n\n");
        b.append("    /** One row as the grid shows it. */\n    protected function row(").append(model).append(" $record): array\n    {\n        return ").append(hk ? "$this->hooks()->row(" : "").append("[\n");
        for (Column c : g.columns) {
            String val = c.type.equals("key") ? "$record->getKey()" : value(c, "$record->" + c.name);
            b.append("            ").append(q(c.name)).append(" => ").append(val).append(",\n");
            if (!c.relation.isEmpty()) {
                b.append("            ").append(q(c.name + "_label")).append(" => ").append(labelExpr(c, "$record")).append(",\n");
            }
            if (c.format.equals("image") || c.format.equals("file")) {
                b.append("            ").append(q(c.name + "_url")).append(" => $record->").append(c.name).append(" ? Storage::disk('public')->url($record->")
                        .append(c.name).append(") : null,\n");
            }
        }
        b.append("        ]").append(hk ? ", $record)" : "").append(";\n    }\n\n");
        if (hk) {
            b.append("    /** Your code for this grid (app/Hooks/").append(model).append("GridHooks.php; never made again by the plugin). */\n");
            b.append("    protected function hooks(): ").append(model).append("GridHooks\n    {\n        return app(").append(model).append("GridHooks::class);\n    }\n\n");
        }
        b.append("    /** Uploaded files are kept on the public disk (php artisan storage:link); no new file keeps the one there. */\n");
        b.append("    protected function files(Request $request, array $data): array\n    {\n");
        b.append("        foreach ($this->columns as $name => $c) {\n            if (! in_array($c['format'], ['image', 'file'], true)) {\n                continue;\n            }\n");
        b.append("            if ($request->hasFile($name)) {\n                $file = $request->file($name);\n");
        b.append("                $base = Str::slug(pathinfo($file->getClientOriginalName(), PATHINFO_FILENAME)) ?: 'file';\n");
        b.append("                $data[$name] = $file->storeAs(").append(q(s.table.replaceFirst("^.*\\.", "")))
                .append(", Str::random(6).'-'.$base.'.'.strtolower($file->getClientOriginalExtension() ?: $file->extension()), 'public');\n");
        b.append("            } else {\n                unset($data[$name]);\n            }\n        }\n\n        return $data;\n    }\n\n");
        b.append("    /** The grid inside another page (a parent record's page): only the rows of that parent ($fixed: column => value). */\n");
        b.append("    public function embedded(array $fixed): array\n    {\n        return ['fixed' => $fixed] + $this->config();\n    }\n\n");
        b.append("    protected function totals(): array\n    {\n        return array_keys(array_filter($this->columns, fn ($c) => $c['total']));\n    }\n\n");
        b.append("    protected function importable(): array\n    {\n        return array_keys(array_filter($this->columns, fn ($c) => $c['form'] || $c['type'] === 'key'));\n    }\n\n");
        // config for the page
        b.append("    /** What the page's script needs: the URLs, the columns and the features. */\n    protected function config(): array\n    {\n");
        b.append("        $columns = [];\n        foreach ($this->columns as $name => $c) {\n");
        b.append("            $columns[] = ['label' => __($c['label'])] + $c + ['name' => $name, 'importable' => $c['form'] || $c['type'] === 'key'];\n        }\n\n");
        String rn = routeName();
        String k = "'__KEY__'";
        b.append("        return [\n            'el' => '#").append(slug()).append("-grid',\n            'csrf' => csrf_token(),\n            'key' => ").append(q(s.primaryKey)).append(",\n");
        b.append("            'urls' => [\n");
        b.append("                'data' => route('").append(rn).append(".data'),\n");
        b.append("                'store' => route('").append(rn).append(".store'),\n");
        b.append("                'show' => route('").append(rn).append(".show', ").append(k).append("),\n");
        b.append("                'update' => route('").append(rn).append(".update', ").append(k).append("),\n");
        b.append("                'field' => route('").append(rn).append(".field', ").append(k).append("),\n");
        b.append("                'destroy' => route('").append(rn).append(".destroy', ").append(k).append("),\n");
        b.append("                'bulk' => route('").append(rn).append(".bulk'),\n");
        b.append("                'options' => route('").append(rn).append(".options', ").append(k).append("),\n");
        if (!g.export.isEmpty()) {
            b.append("                'export' => route('").append(rn).append(".export'),\n");
        }
        if (g.page && !g.children.isEmpty()) {
            b.append("                'page' => route('").append(rn).append(".page', ").append(k).append("),\n");
        }
        if (g.importOn) {
            b.append("                'importPreview' => route('").append(rn).append(".import.preview'),\n");
            b.append("                'importRun' => route('").append(rn).append(".import.run'),\n");
        }
        b.append("            ],\n            'columns' => $columns,\n            'importKey' => ").append(q(g.importKey)).append(",\n");
        List<String> ex = new ArrayList<>();
        g.export.forEach(x -> ex.add(q(x)));
        b.append("            'features' => ['modal' => ").append(g.modal).append(", 'inline' => ").append(g.inline).append(", 'delete' => ").append(g.delete)
                .append(", 'bulk' => ").append(g.bulk).append(", 'export' => [").append(String.join(", ", ex)).append("], 'import' => ").append(g.importOn).append("],\n");
        Ui ui = Ui.of(p.css);
        b.append("            'classes' => ['primary' => ").append(q(ui.primary)).append(", 'secondary' => ").append(q(ui.secondary))
                .append(", 'input' => ").append(q(ui.input)).append(", 'select' => ").append(q(ui.select)).append(", 'textarea' => ").append(q(ui.textarea))
                .append(", 'label' => ").append(q(ui.label)).append(", 'checkbox' => ").append(q(ui.checkbox)).append("],\n");
        b.append("            'texts' => array_map(fn ($t) => __($t), $this->texts()),\n        ];\n    }\n\n");
        b.append("    /** The words of the page's script (shown through __(), so lang/*.json translates them). */\n    protected function texts(): array\n    {\n        return [\n");
        for (java.util.Map.Entry<String, String> t : TEXTS.entrySet()) {
            b.append("            ").append(q(t.getKey())).append(" => ").append(q(t.getValue())).append(",\n");
        }
        b.append("        ];\n    }\n");
        b.append("\n    // @jrpilot-keep methods begin (your own functions: kept when the grid is made again)\n    // @jrpilot-keep methods end\n");
        b.append("}\n");
        return b.toString();
    }

    private void exportMethod(StringBuilder b, String model) {
        b.append("    /** The rows of the grid as the search, filters and sorting left them: Excel, CSV, PDF or print. */\n");
        b.append("    public function export(Request $request)\n    {\n");
        b.append("        $format = (string) $request->input('format', '").append(g.export.get(0)).append("');\n");
        List<String> allowed = new ArrayList<>();
        g.export.forEach(x -> allowed.add(q(x)));
        b.append("        abort_unless(in_array($format, [").append(String.join(", ", allowed)).append("], true), 404);\n");
        b.append("        $records = GridQuery::order(GridQuery::filter($this->query(), $request, $this->columns), $request, $this->columns, ")
                .append(q(s.primaryKey)).append(")->limit(50000)->get();\n");
        b.append("        $shown = array_filter($this->columns, fn ($c) => $c['show']);\n");
        b.append("        $headings = array_values(array_map(fn ($c) => __($c['label']), $shown));\n");
        b.append("        $rows = $records->map(function ($record) use ($shown) {\n            $row = $this->row($record);\n\n");
        b.append("            return array_map(fn ($name) => $row[$name.'_label'] ?? $row[$name], array_keys($shown));\n        })->all();\n");
        b.append("        $name = ").append(q(slug())).append(".'-'.now()->format('Ymd-His');\n");
        b.append("        $totals = [];\n        foreach (array_keys($shown) as $i => $col) {\n");
        b.append("            if ($shown[$col]['total']) {\n                $totals[$i] = number_format(array_sum(array_column($rows, $i)), 2);\n            }\n        }\n");
        b.append("        $page = ['title' => $this->title, 'headings' => $headings, 'rows' => $rows, 'totals' => $totals];\n\n");
        b.append("        switch ($format) {\n");
        if (g.export.contains("csv")) {
            b.append("            case 'csv':\n                return response()->streamDownload(function () use ($headings, $rows) {\n");
            b.append("                    $out = fopen('php://output', 'w');\n                    fwrite($out, \"\\xEF\\xBB\\xBF\");\n                    fputcsv($out, $headings);\n");
            b.append("                    foreach ($rows as $row) {\n                        fputcsv($out, array_map(fn ($v) => is_bool($v) ? ($v ? 'Yes' : 'No') : $v, $row));\n                    }\n");
            b.append("                    fclose($out);\n                }, $name.'.csv', ['Content-Type' => 'text/csv; charset=UTF-8']);\n");
        }
        if (g.export.contains("pdf")) {
            b.append("            case 'pdf':\n                if (class_exists(\\Barryvdh\\DomPDF\\Facade\\Pdf::class)) {\n");
            b.append("                    return \\Barryvdh\\DomPDF\\Facade\\Pdf::loadView('vendor.jrgrid.print', $page)->setPaper('a4', 'landscape')->download($name.'.pdf');\n");
            b.append("                }\n\n                // without laravel-dompdf: the print page (the browser saves it as PDF)\n");
            b.append("                return view('vendor.jrgrid.print', $page + ['autoPrint' => true]);\n");
        }
        if (g.export.contains("print")) {
            b.append("            case 'print':\n                return view('vendor.jrgrid.print', $page + ['autoPrint' => true]);\n");
        }
        if (g.export.contains("xlsx")) {
            b.append("            default:\n                try {\n                    $file = XlsxWriter::write($headings, $rows, $this->title);\n");
            b.append("                } catch (\\RuntimeException $e) {\n                    abort(500, $e->getMessage());\n                }\n\n");
            b.append("                return response()->download($file, $name.'.xlsx', ['Content-Type' => 'application/vnd.openxmlformats-officedocument.spreadsheetml.sheet'])\n");
            b.append("                    ->deleteFileAfterSend(true);\n");
        } else {
            b.append("            default:\n                abort(404);\n");
        }
        b.append("        }\n    }\n\n");
    }

    // ---------------------------------------------------------------- the record's page (0.16.0)

    /** The grid controller of a model ("" when none is there). */
    private String gridOf(String model) {
        return "app/Http/Controllers/" + model + "GridController.php";
    }

    private void pageMethod(StringBuilder b, String model, String v) {
        b.append("    /** A record's page: its fields, then the grids of its related records. */\n");
        b.append("    public function page(").append(model).append(" ").append(v).append(")\n    {\n        $children = [];\n");
        for (java.util.Map.Entry<String, String> ch : g.children.entrySet()) {
            String title = Inflector.studly(Inflector.plural(Inflector.snake(ch.getKey()))).replaceAll("(?<=[a-z0-9])(?=[A-Z])", " ");
            b.append("        $children[] = ['title' => __(").append(q(title)).append("), 'grid' => app(\\App\\Http\\Controllers\\").append(ch.getKey())
                    .append("GridController::class)->embedded([").append(q(ch.getValue())).append(" => ").append(v).append("->getKey()])];\n");
        }
        b.append("\n        return view(").append(q(slug().replace('-', '_') + ".page")).append(", ['title' => $this->title, 'record' => $this->row(").append(v)
                .append("),\n            'columns' => array_filter($this->columns, fn ($c) => $c['show'] || $c['form']), 'children' => $children, 'back' => route('")
                .append(routeName()).append(".index')]);\n    }\n\n");
    }

    String recordPage() {
        Ui ui = Ui.of(p.css);
        String body = "<div class=\"" + ui.page + "\">\n"
                + "    <div class=\"" + ui.header + "\">\n        <h1 class=\"" + ui.h1 + "\">{{ __($title) }} #{{ $record['" + s.primaryKey + "'] }}</h1>\n"
                + "        <a href=\"{{ $back }}\" class=\"" + ui.secondary + "\">{{ __('Back to the list') }}</a>\n    </div>\n\n"
                + "    <dl class=\"jrg-view jrg-record\">\n"
                + "        @foreach ($columns as $name => $c)\n"
                + "            <dt>{{ __($c['label']) }}</dt>\n"
                + "            <dd>\n"
                + "                @php($v = $record[$name.'_label'] ?? $record[$name] ?? null)\n"
                + "                @if (in_array($c['format'], ['image', 'file'], true) && ! empty($record[$name.'_url']))\n"
                + "                    @if ($c['format'] === 'image')<img src=\"{{ $record[$name.'_url'] }}\" alt=\"\" class=\"jrg-thumb-lg\">@else<a href=\"{{ $record[$name.'_url'] }}\">{{ __('Download') }}</a>@endif\n"
                + "                @elseif (is_bool($v))\n                    {{ $v ? __('Yes') : __('No') }}\n"
                + "                @else\n                    {{ $v ?? '—' }}\n                @endif\n"
                + "            </dd>\n        @endforeach\n    </dl>\n\n"
                + "    @foreach ($children as $child)\n"
                + "        <section class=\"jrg-grid jrg-child\" id=\"{{ ltrim($child['grid']['el'], '#') }}\">\n"
                + "            <h2 class=\"" + ui.h1 + "\" style=\"font-size: 1.25rem\">{{ $child['title'] }}</h2>\n"
                + "            <div class=\"jrg-toolbar\"></div>\n"
                + "            <div class=\"" + ui.tableWrap + "\">\n                <table class=\"display " + ui.table + "\" style=\"width: 100%\"></table>\n            </div>\n"
                + "        </section>\n    @endforeach\n</div>\n\n"
                + "<link rel=\"stylesheet\" href=\"{{ asset('vendor/jrgrid/jrgrid.css') }}\">\n"
                + "<script src=\"{{ asset('vendor/jrgrid/jrgrid.js') }}\"></script>\n"
                + "<script>\n    @foreach ($children as $child)\n        JrGrid.init(@json($child['grid']));\n    @endforeach\n</script>\n" + "{{-- @jrpilot-keep page begin (your own Blade: kept when the page is made again) --}}\n{{-- @jrpilot-keep page end --}}\n";
        return CrudGenerator.wrapPage(p, g.title, body);
    }

    /** The grids of the related models: made when they are not there; one of an older version is said in a note. */
    private void children() {
        for (String child : g.children.keySet()) {
            String file = gridOf(child);
            if (p.exists(file)) {
                if (!raw(file).contains("function embedded(")) {
                    notes.add(file + " was made by an older version: make the " + child + " grid again so it can show inside the "
                            + s.model + " page.");
                }
                continue;
            }
            Spec cs = forModel(p, child, null);
            if (cs == null) {
                notes.add("The table of " + child + " was not found: its grid is not on the " + s.model + " page.");
                continue;
            }
            cs.page = false;
            cs.middleware = g.middleware;
            cs.tests = g.tests;
            GridGenerator cg = new GridGenerator(p, cs);
            for (Change c : cg.generate()) {
                if (changes.stream().noneMatch(x -> x.path.equals(c.path))) {
                    changes.add(c);
                } else if (c.path.equals("routes/web.php")) {
                    // both route blocks in the same file: the child's block goes after the parent's
                    for (int k = 0; k < changes.size(); k++) {
                        Change x = changes.get(k);
                        if (x.path.equals(c.path)) {
                            String merged = x.after.replace("\r\n", "\n");
                            String block = c.after.replace("\r\n", "\n");
                            int at = block.indexOf("// @jrpilot-grid " + child + " begin");
                            if (at >= 0 && !merged.contains("// @jrpilot-grid " + child + " begin")) {
                                merged = merged + "\n" + block.substring(at);
                            }
                            String nl = x.after.contains("\r\n") ? "\r\n" : "\n";
                            changes.set(k, x.create ? Change.create(x.path, merged.replace("\n", nl), x.why)
                                    : Change.edit(x.path, x.before, merged.replace("\n", nl), x.why));
                        }
                    }
                }
            }
            for (String n : cg.notes) {
                if (!notes.contains(n)) {
                    notes.add(n);
                }
            }
            notes.add("A grid for " + child + " was made too: it shows inside each " + s.model + "'s page (and alone at " + cs.url + ").");
        }
    }

    // ---------------------------------------------------------------- the page and the routes

    String page() {
        Ui ui = Ui.of(p.css);
        String body = "<div class=\"jrg-grid " + ui.page + "\" id=\"" + slug() + "-grid\">\n"
                + "    <div class=\"" + ui.header + "\">\n        <h1 class=\"" + ui.h1 + "\">{{ __($title) }}</h1>\n    </div>\n\n"
                + "    <div class=\"jrg-toolbar\"></div>\n\n"
                + "    <div class=\"" + ui.tableWrap + "\">\n        <table class=\"display " + ui.table + "\" style=\"width: 100%\"></table>\n    </div>\n</div>\n\n"
                + "<link rel=\"stylesheet\" href=\"{{ asset('vendor/jrgrid/jrgrid.css') }}\">\n"
                + "<script src=\"{{ asset('vendor/jrgrid/jrgrid.js') }}\"></script>\n"
                + "<script>\n    JrGrid.init(@json($grid));\n</script>\n" + "{{-- @jrpilot-keep page begin (your own Blade: kept when the page is made again) --}}\n{{-- @jrpilot-keep page end --}}\n";
        return CrudGenerator.wrapPage(p, g.title, body);
    }

    private void routes() {
        String file = "routes/web.php";
        String before = raw(file);
        String text = before.isEmpty() ? "<?php\n\nuse Illuminate\\Support\\Facades\\Route;\n" : before;
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        text = text.replace("\r\n", "\n");
        String ctl = "\\App\\Http\\Controllers\\" + g.controller.replace('/', '\\');
        String u = g.url.replaceAll("/+$", "");
        String pr = "{" + param() + "}";
        StringBuilder r = new StringBuilder();
        r.append("// @jrpilot-grid ").append(s.model).append(" begin (made by JR NetBeans Pilot; made again, this block is replaced)\n");
        String mw = g.middleware == null ? "" : g.middleware.strip();
        List<String> m = new ArrayList<>();
        for (String x : mw.split("\\s*,\\s*")) {
            if (!x.isEmpty()) {
                m.add(q(x));
            }
        }
        r.append("Route::").append(m.isEmpty() ? "" : "middleware(" + (m.size() == 1 ? m.get(0) : "[" + String.join(", ", m) + "]") + ")->")
                .append(m.isEmpty() ? "prefix(" : "prefix(").append(q(u)).append(")->name(").append(q(routeName() + ".")).append(")->group(function () {\n");
        String[][] lines = {
            {"get", "/", "index", "index"},
            {"get", "/data", "data", "data"},
            {"get", "/options/{field}", "options", "options"},
            {"post", "/bulk-delete", "bulkDestroy", "bulk"},
        };
        for (String[] l : lines) {
            r.append("    Route::").append(l[0]).append("(").append(q(l[1])).append(", [").append(ctl).append("::class, ").append(q(l[2])).append("])->name(").append(q(l[3])).append(");\n");
        }
        if (!g.export.isEmpty()) {
            r.append("    Route::get('/export', [").append(ctl).append("::class, 'export'])->name('export');\n");
        }
        if (g.importOn) {
            r.append("    Route::post('/import/preview', [").append(ctl).append("::class, 'importPreview'])->name('import.preview');\n");
            r.append("    Route::post('/import/run', [").append(ctl).append("::class, 'importRun'])->name('import.run');\n");
        }
        if (g.page && !g.children.isEmpty()) {
            r.append("    Route::get(").append(q("/" + pr + "/page")).append(", [").append(ctl).append("::class, 'page'])->name('page');\n");
        }
        r.append("    Route::post('/', [").append(ctl).append("::class, 'store'])->name('store');\n");
        r.append("    Route::get(").append(q("/" + pr)).append(", [").append(ctl).append("::class, 'show'])->name('show');\n");
        r.append("    Route::put(").append(q("/" + pr)).append(", [").append(ctl).append("::class, 'update'])->name('update');\n");
        r.append("    Route::patch(").append(q("/" + pr + "/field")).append(", [").append(ctl).append("::class, 'field'])->name('field');\n");
        r.append("    Route::delete(").append(q("/" + pr)).append(", [").append(ctl).append("::class, 'destroy'])->name('destroy');\n");
        r.append("});\n// @jrpilot-grid ").append(s.model).append(" end\n");
        Matcher old = Pattern.compile("(?s)// @jrpilot-grid " + Pattern.quote(s.model) + " begin[^\\n]*\\n.*?// @jrpilot-grid " + Pattern.quote(s.model) + " end\\n?").matcher(text);
        if (old.find()) {
            text = text.substring(0, old.start()) + r + text.substring(old.end());
        } else {
            text = (text.endsWith("\n") ? text : text + "\n") + "\n" + r;
        }
        if (nl.equals("\r\n")) {
            text = text.replace("\n", "\r\n");
        }
        if (before.isEmpty()) {
            changes.add(Change.create(file, text, "The grid's routes"));
        } else if (!before.equals(text)) {
            changes.add(Change.edit(file, before, text, "The grid's routes (one block, marked @jrpilot-grid)"));
        }
    }

    String tests() {
        boolean auth = g.middleware != null && g.middleware.matches("(?:.*,\\s*)?auth(?::\\w+)?(?:\\s*,.*)?") && p.userFactory;
        String rn = routeName();
        StringBuilder b = new StringBuilder("<?php\n\nnamespace Tests\\Feature;\n\n");
        if (auth) {
            b.append("use App\\Models\\User;\n");
        }
        b.append("use Illuminate\\Foundation\\Testing\\RefreshDatabase;\n");
        if (g.importOn) {
            b.append("use Illuminate\\Http\\UploadedFile;\n");
        }
        b.append("use Tests\\TestCase;\n\n/**\n * The data grid of ").append(g.title).append(" (made by JR NetBeans Pilot).\n */\n");
        b.append("class ").append(s.model).append("GridTest extends TestCase\n{\n    use RefreshDatabase;\n\n");
        b.append("    private function user(): static\n    {\n").append(AccessGenerator.TEST_LIFT).append("        return ").append(auth ? "$this->actingAs(User::factory()->create())" : "$this").append(";\n    }\n\n");
        b.append("    public function test_the_page_and_its_data_answer(): void\n    {\n");
        b.append("        $this->user()->get(route('").append(rn).append(".index'))->assertOk();\n");
        b.append("        $this->user()->getJson(route('").append(rn).append(".data', ['draw' => 1, 'start' => 0, 'length' => 10]))\n");
        b.append("            ->assertOk()->assertJsonStructure(['draw', 'recordsTotal', 'recordsFiltered', 'data', 'totals']);\n    }\n");
        if (g.export.contains("csv")) {
            b.append("\n    public function test_the_csv_export_is_a_file(): void\n    {\n");
            b.append("        $response = $this->user()->get(route('").append(rn).append(".export', ['format' => 'csv']));\n");
            b.append("        $response->assertOk();\n        $this->assertStringContainsString('text/csv', (string) $response->headers->get('Content-Type'));\n    }\n");
        }
        if (g.export.contains("xlsx")) {
            b.append("\n    public function test_the_excel_export_is_a_file(): void\n    {\n");
            b.append("        if (! class_exists(\\ZipArchive::class)) {\n            $this->markTestSkipped('The zip extension is needed for Excel files.');\n        }\n");
            b.append("        $this->user()->get(route('").append(rn).append(".export', ['format' => 'xlsx']))->assertOk()->assertDownload();\n    }\n");
        }
        if (g.importOn) {
            List<String> cols = new ArrayList<>();
            for (Column c : fields()) {
                if (c.form && cols.size() < 2) {
                    cols.add(c.name);
                }
            }
            if (!cols.isEmpty()) {
                b.append("\n    public function test_an_import_file_is_read_and_matched(): void\n    {\n");
                b.append("        $file = UploadedFile::fake()->createWithContent('rows.csv', \"").append(String.join(",", cols)).append("\\n")
                        .append(String.join(",", java.util.Collections.nCopies(cols.size(), "x"))).append("\\n\");\n");
                b.append("        $this->user()->post(route('").append(rn).append(".import.preview'), ['file' => $file])\n");
                b.append("            ->assertOk()->assertJsonPath('count', 1)->assertJsonPath('mapping.").append(cols.get(0)).append("', '").append(cols.get(0)).append("');\n    }\n");
            }
        }
        b.append("\n    // @jrpilot-keep tests begin (your own tests: kept when the grid is made again)\n    // @jrpilot-keep tests end\n}\n");
        return b.toString();
    }

    // ---------------------------------------------------------------- 0.18.0: the hooks class

    public String hooksFile() {
        return "app/Hooks/" + s.model + "GridHooks.php";
    }

    /** The grid's hooks class: written once, never made again; the controller calls it. */
    String hooks() {
        String m = s.model;
        return "<?php\n\nnamespace App\\Hooks;\n\nuse App\\Models\\" + m + ";\nuse Illuminate\\Database\\Eloquent\\Builder;\nuse Illuminate\\Http\\Request;\n\n"
                + "/**\n * Your code for the " + g.title + " grid (" + g.controller.replace('/', '\\') + " calls it). JR NetBeans Pilot writes this file\n"
                + " * once and never makes it again: the grid can be made again without losing what is here.\n"
                + " * Note: an import (the grid's Import window) saves rows with its own checks and does not call saving() or saved().\n */\n"
                + "class " + m + "GridHooks\n{\n"
                + "    /** The rows the grid shows and exports: add where(), joins or orders here. */\n"
                + "    public function query(Builder $query, Request $request): Builder\n    {\n        return $query;\n    }\n\n"
                + "    /** The validation rules of the add / edit window and of inline edits (the record, or null for a new one). */\n"
                + "    public function rules(array $rules, ?" + m + " $record): array\n    {\n        return $rules;\n    }\n\n"
                + "    /** The values about to be saved (checked already): change them or add others ($record is null for a new one). */\n"
                + "    public function saving(array $data, ?" + m + " $record, Request $request): array\n    {\n        return $data;\n    }\n\n"
                + "    /** After a record was added ($created) or changed. */\n"
                + "    public function saved(" + m + " $record, bool $created, Request $request): void\n    {\n    }\n\n"
                + "    /** Before a record is deleted: return a message to refuse (null lets it go). */\n"
                + "    public function deleting(" + m + " $record): ?string\n    {\n        return null;\n    }\n\n"
                + "    /** One row as the grid shows it: add values or change them. */\n"
                + "    public function row(array $row, " + m + " $record): array\n    {\n        return $row;\n    }\n}\n";
    }
}
