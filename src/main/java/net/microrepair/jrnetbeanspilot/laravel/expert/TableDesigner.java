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
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 0.16.0: the table designer (no AI). A NEW table: its columns (type, size, decimals, nullable, default, unique,
 * index, enum choices, the table a foreign key points to and what happens on delete), created_at / updated_at and
 * soft delete; it writes the migration and the model (with its relations, and hasMany in the parent models), and
 * optionally CRUD pages or a data grid. An EXISTING table: the same columns as they are now, to add, change, rename
 * and remove columns, indexes and foreign keys; one migration does it in a safe order (with a down() that undoes it),
 * the model's $fillable and casts follow, new columns can also go to the forms and validation, and every place in
 * the code that still uses a renamed or removed column is listed.
 */
public final class TableDesigner {

    public static final String[] TYPES = {"string", "text", "integer", "bigInteger", "decimal", "float", "boolean", "date", "datetime",
        "timestamp", "time", "json", "email", "url", "uuid", "foreign", "enum"};

    /** One column of the design. */
    public static final class Col {
        public String name = "";
        /** The column's name in the table now ("" = a new column). */
        public String original = "";
        public String type = "string";
        /** Characters (string) or digits (decimal); 0 = the usual. */
        public int length;
        /** Decimals; -1 = the usual (2). */
        public int scale = -1;
        public boolean nullable;
        public String defaultValue;
        public boolean unique;
        public boolean index;
        public final List<String> options = new ArrayList<>();
        /** For a foreign key: the table it points to, and cascade / restrict / set null / "". */
        public String references = "";
        public String onDelete = "";
        /** An existing column to remove. */
        public boolean drop;

        Col copy() {
            Col c = new Col();
            c.name = name;
            c.original = original;
            c.type = type;
            c.length = length;
            c.scale = scale;
            c.nullable = nullable;
            c.defaultValue = defaultValue;
            c.unique = unique;
            c.index = index;
            c.options.addAll(options);
            c.references = references;
            c.onDelete = onDelete;
            c.drop = drop;
            return c;
        }

        /** Same column definition (type, size, null, default, choices). */
        boolean sameDefinition(Col o) {
            return type.equals(o.type) && length == o.length && scale == o.scale && nullable == o.nullable
                    && Objects.equals(defaultValue, o.defaultValue) && options.equals(o.options);
        }

        boolean sameForeign(Col o) {
            return type.equals("foreign") == o.type.equals("foreign") && (!type.equals("foreign")
                    || references.equals(o.references) && onDelete.equals(o.onDelete));
        }
    }

    /** What to make. */
    public static final class Design {
        public String model = "";
        public String table = "";
        public boolean existing;
        public boolean timestamps = true;
        public boolean softDeletes;
        public final List<Col> cols = new ArrayList<>();
        /** For an existing table: the columns and options as they are now. */
        final List<Col> before = new ArrayList<>();
        boolean hadTimestamps;
        boolean hadSoftDeletes;
        /** model (migration + model), crud (+ pages), grid (+ data grid). */
        public String make = "model";
        /** Existing table: new columns also go to the forms, validation, lists and factory. */
        public boolean wire = true;
    }

    private final LaravelProfile p;
    private final Design d;
    private LocalDateTime clock = LocalDateTime.now();
    public final List<String> notes = new ArrayList<>();

    public TableDesigner(LaravelProfile p, Design d) {
        this.p = p;
        this.d = d;
    }

    public TableDesigner at(LocalDateTime t) {
        this.clock = t;
        return this;
    }

    // ---------------------------------------------------------------- start

    /** A new table for a new model, with a first column to rename. */
    public static Design blank(String model) {
        Design d = new Design();
        d.model = model;
        d.table = Inflector.table(model);
        Col name = new Col();
        name.name = "name";
        d.cols.add(name);
        return d;
    }

    /** The table of a model as it is now; null when it is not found. */
    public static Design of(LaravelProfile p, String model, DbSchema db) {
        EntitySpec s = GridGenerator.entity(p, model, db);
        if (s == null) {
            return null;
        }
        Design d = new Design();
        d.existing = true;
        d.model = model;
        d.table = s.table;
        d.timestamps = d.hadTimestamps = s.timestamps;
        java.util.Map<String, String> cols = p.tables.get(s.table);
        d.softDeletes = d.hadSoftDeletes = s.softDeletes || cols != null && cols.containsKey("deleted_at");
        for (EntitySpec.Field f : s.fields) {
            Col c = new Col();
            c.name = c.original = f.name;
            c.type = f.type;
            c.length = f.type.equals("decimal") ? 0 : Math.max(0, f.length);
            c.scale = f.scale;
            c.nullable = f.nullable;
            c.defaultValue = f.defaultValue;
            c.unique = f.unique;
            c.index = f.index;
            c.options.addAll(f.options);
            c.references = f.references;
            c.onDelete = f.onDelete;
            d.cols.add(c);
            d.before.add(c.copy());
        }
        return d;
    }

    // ---------------------------------------------------------------- checks

    /** What is wrong with the design ("" when it can be made). */
    public String problem() {
        if (!d.model.matches("[A-Z][A-Za-z0-9]*")) {
            return "The model's name must be StudlyCase, such as Product.";
        }
        if (!d.table.matches("[a-z][a-z0-9_]*")) {
            return "The table's name must be snake_case, such as products.";
        }
        Set<String> names = new LinkedHashSet<>(List.of("id", "created_at", "updated_at", "deleted_at"));
        int kept = 0;
        for (Col c : d.cols) {
            if (c.drop) {
                continue;
            }
            kept++;
            if (!c.name.matches("[a-z][a-z0-9_]*")) {
                return "\"" + c.name + "\" is not a column name: use snake_case, such as unit_price.";
            }
            if (!names.add(c.name)) {
                return "Two columns are named " + c.name + ".";
            }
            if (!List.of(TYPES).contains(c.type)) {
                return c.name + ": choose its type.";
            }
            if (c.type.equals("foreign") && !c.references.matches("[a-z][a-z0-9_]*")) {
                return c.name + ": choose the table the foreign key points to.";
            }
            if (c.type.equals("enum") && c.options.isEmpty()) {
                return c.name + ": an enum needs its choices (open, closed).";
            }
            if (c.onDelete.equals("set null") && !c.nullable) {
                return c.name + ": \"set null\" on delete needs the column to be nullable.";
            }
        }
        if (kept == 0) {
            return "Keep at least one column.";
        }
        if (!d.existing && p.exists("app/Models/" + d.model + ".php")) {
            return "The model " + d.model + " already exists: choose \"Change a table\" to change its table.";
        }
        if (!d.existing && p.tables.containsKey(d.table)) {
            return "A migration already creates the table " + d.table + ".";
        }
        return "";
    }

    // ---------------------------------------------------------------- generate

    /** The changes to review. */
    public List<Change> generate() {
        String problem = problem();
        if (!problem.isEmpty()) {
            throw new IllegalArgumentException(problem);
        }
        return d.existing ? alter() : create();
    }

    private String stamp() {
        return clock.format(DateTimeFormatter.ofPattern("yyyy_MM_dd_HHmmss"));
    }

    /** The column as a migration line (without the ending ;). {@code change}: for ->change() of a column that is there. */
    static String define(Col c, boolean change) {
        String n = "'" + c.name + "'";
        String x;
        switch (c.type) {
            case "foreign":
                if (change) {
                    x = "$table->unsignedBigInteger(" + n + ")";
                    break;
                }
                x = "$table->foreignId(" + n + ")" + (c.nullable ? "->nullable()" : "") + "->constrained('" + c.references + "')" + onDelete(c);
                return x;
            case "text": x = "$table->text(" + n + ")"; break;
            case "integer": x = "$table->integer(" + n + ")"; break;
            case "bigInteger": x = "$table->bigInteger(" + n + ")"; break;
            case "decimal": x = "$table->decimal(" + n + ", " + (c.length > 0 ? c.length : 10) + ", " + (c.scale >= 0 ? c.scale : 2) + ")"; break;
            case "float": x = "$table->float(" + n + ")"; break;
            case "boolean": x = "$table->boolean(" + n + ")"; break;
            case "date": x = "$table->date(" + n + ")"; break;
            case "datetime": x = "$table->dateTime(" + n + ")"; break;
            case "timestamp": x = "$table->timestamp(" + n + ")"; break;
            case "time": x = "$table->time(" + n + ")"; break;
            case "json": x = "$table->json(" + n + ")"; break;
            case "uuid": x = "$table->uuid(" + n + ")"; break;
            case "enum": {
                List<String> o = new ArrayList<>();
                c.options.forEach(v -> o.add("'" + v.replace("\\", "\\\\").replace("'", "\\'") + "'"));
                x = "$table->enum(" + n + ", [" + String.join(", ", o) + "])";
                break;
            }
            default:
                x = "$table->string(" + n + (c.length > 0 && c.length != 255 ? ", " + c.length : "") + ")";
        }
        if (c.nullable) {
            x += "->nullable()";
        }
        if (c.defaultValue != null) {
            x += "->default(" + CrudGenerator.phpValue(field(c), c.defaultValue) + ")";
        }
        if (!change && c.unique) {
            x += "->unique()";
        }
        if (!change && c.index && !c.unique) {
            x += "->index()";
        }
        return change ? x + "->change()" : x;
    }

    private static String onDelete(Col c) {
        switch (c.onDelete) {
            case "cascade":
                return "->cascadeOnDelete()";
            case "set null":
                return "->nullOnDelete()";
            case "restrict":
                return "->restrictOnDelete()";
            default:
                return "";
        }
    }

    static EntitySpec.Field field(Col c) {
        EntitySpec.Field f = new EntitySpec.Field();
        f.name = c.name;
        f.type = c.type;
        f.nullable = c.nullable;
        f.required = !c.nullable && c.defaultValue == null;
        f.unique = c.unique;
        f.index = c.index;
        f.defaultValue = c.defaultValue;
        f.options.addAll(c.options);
        f.references = c.references;
        f.onDelete = c.onDelete;
        f.length = c.type.equals("decimal") ? 0 : c.length;
        f.scale = c.scale;
        return f;
    }

    private EntitySpec entity() {
        EntitySpec s = new EntitySpec();
        s.model = d.model;
        s.table = d.table;
        s.timestamps = d.timestamps;
        s.softDeletes = d.softDeletes;
        for (Col c : d.cols) {
            if (!c.drop) {
                EntitySpec.Field f = field(c);
                if (f.isForeign()) {
                    LaravelIndex.Model other = LaravelIndex.of(p).modelOfTable(f.references);
                    if (other != null) {
                        f.refModel = other.name;
                    }
                }
                s.fields.add(f);
            }
        }
        return s;
    }

    // ---------------------------------------------------------------- a new table

    private List<Change> create() {
        EntitySpec s = entity();
        CrudGenerator gen = new CrudGenerator(p, s).at(clock);
        List<Change> made = gen.generate();
        String migration = gen.migrationName();
        List<Change> out = new ArrayList<>();
        out.add(Change.create(migration, createMigration(), "The " + d.table + " table (run php artisan migrate)"));
        for (Change c : made) {
            if (c.path.equals(migration)) {
                continue;
            }
            boolean modelPart = c.path.startsWith("app/Models/") || c.path.startsWith("database/factories/");
            if (d.make.equals("crud") || modelPart) {
                out.add(c);
            }
        }
        notes.addAll(gen.notes);
        notes.removeIf(n -> n.contains("already exists and was not changed") && !p.exists("app/Models/" + d.model + ".php"));
        for (Col c : d.cols) {
            if (c.type.equals("foreign") && !p.tables.containsKey(c.references)) {
                notes.add(c.name + " points to the table " + c.references + ", which no migration creates yet: create it first.");
            }
        }
        if (d.make.equals("grid")) {
            LaravelIndex.Model m = new LaravelIndex.Model(d.model, "app/Models/" + d.model + ".php");
            for (EntitySpec.Field f : s.fields) {
                if (f.isForeign()) {
                    m.relations.put(f.relationName(), 0);
                }
            }
            GridGenerator gg = new GridGenerator(p, GridGenerator.defaults(p, s, m));
            out.addAll(gg.generate());
            notes.addAll(gg.notes);
        }
        notes.add("Run php artisan migrate to make the " + d.table + " table.");
        return out;
    }

    String createMigration() {
        StringBuilder cols = new StringBuilder("            $table->id();\n");
        for (Col c : d.cols) {
            if (!c.drop) {
                cols.append("            ").append(define(c, false)).append(";\n");
            }
        }
        if (d.timestamps) {
            cols.append("            $table->timestamps();\n");
        }
        if (d.softDeletes) {
            cols.append("            $table->softDeletes();\n");
        }
        return "<?php\n\nuse Illuminate\\Database\\Migrations\\Migration;\nuse Illuminate\\Database\\Schema\\Blueprint;\n"
                + "use Illuminate\\Support\\Facades\\Schema;\n\nreturn new class extends Migration\n{\n    public function up(): void\n    {\n"
                + "        Schema::create('" + d.table + "', function (Blueprint $table) {\n" + cols + "        });\n    }\n\n"
                + "    public function down(): void\n    {\n        Schema::dropIfExists('" + d.table + "');\n    }\n};\n";
    }

    // ---------------------------------------------------------------- an existing table

    /** One step of the change (up and its undo). */
    private static final class Steps {
        final List<String> dropKeys = new ArrayList<>();
        final List<String> renames = new ArrayList<>();
        final List<String> main = new ArrayList<>();
        final List<String> keys = new ArrayList<>();
        final List<String> undoKeys = new ArrayList<>();
        final List<String> undoMain = new ArrayList<>();
        final List<String> undoRenames = new ArrayList<>();
        final List<String> undoDropKeys = new ArrayList<>();

        boolean isEmpty() {
            return dropKeys.isEmpty() && renames.isEmpty() && main.isEmpty() && keys.isEmpty();
        }
    }

    private Col beforeOf(Col c) {
        for (Col b : d.before) {
            if (b.name.equals(c.original)) {
                return b;
            }
        }
        return null;
    }

    private List<Change> alter() {
        Steps st = new Steps();
        List<Col> added = new ArrayList<>();
        List<String> renamed = new ArrayList<>();
        List<String> dropped = new ArrayList<>();
        List<String> drops = new ArrayList<>();
        for (Col b : d.before) {
            Col c = null;
            for (Col x : d.cols) {
                if (x.original.equals(b.name)) {
                    c = x;
                }
            }
            if (c == null || c.drop) {
                // remove: keys first, then the column; the undo adds it back (empty: the data is not kept)
                if (b.type.equals("foreign")) {
                    st.dropKeys.add("$table->dropForeign(['" + b.name + "']);");
                }
                if (b.unique) {
                    st.dropKeys.add("$table->dropUnique(['" + b.name + "']);");
                }
                if (b.index && !b.unique) {
                    st.dropKeys.add("$table->dropIndex(['" + b.name + "']);");
                }
                drops.add("'" + b.name + "'");
                st.undoMain.add(define(nullableCopy(b), false) + ";");
                dropped.add(b.name);
                continue;
            }
            boolean rename = !c.name.equals(b.name);
            boolean fk = !c.sameForeign(b);
            boolean uniqueChange = c.unique != b.unique;
            boolean indexChange = (c.index && !c.unique) != (b.index && !b.unique);
            if (b.type.equals("foreign") && (fk || rename)) {
                st.dropKeys.add("$table->dropForeign(['" + b.name + "']);");
                st.undoKeys.add(foreign(b) + ";");
            }
            if (b.unique && (uniqueChange || rename)) {
                st.dropKeys.add("$table->dropUnique(['" + b.name + "']);");
                st.undoKeys.add("$table->unique('" + b.name + "');");
            }
            if (b.index && !b.unique && (indexChange || rename)) {
                st.dropKeys.add("$table->dropIndex(['" + b.name + "']);");
                st.undoKeys.add("$table->index('" + b.name + "');");
            }
            if (rename) {
                st.renames.add("$table->renameColumn('" + b.name + "', '" + c.name + "');");
                st.undoRenames.add(0, "$table->renameColumn('" + c.name + "', '" + b.name + "');");
                renamed.add(b.name + " -> " + c.name);
            }
            if (!c.sameDefinition(b)) {
                st.main.add(define(c, true) + ";");
                Col back = b.copy();
                back.name = c.name;
                st.undoMain.add(define(back, true) + ";");
            }
            if (c.type.equals("foreign") && (fk || rename)) {
                st.keys.add(foreign(c) + ";");
                st.undoDropKeys.add("$table->dropForeign(['" + c.name + "']);");
            }
            if (c.unique && (uniqueChange || rename)) {
                st.keys.add("$table->unique('" + c.name + "');");
                st.undoDropKeys.add("$table->dropUnique(['" + c.name + "']);");
            }
            if (c.index && !c.unique && (indexChange || rename)) {
                st.keys.add("$table->index('" + c.name + "');");
                st.undoDropKeys.add("$table->dropIndex(['" + c.name + "']);");
            }
        }
        if (!drops.isEmpty()) {
            st.main.add("$table->dropColumn([" + String.join(", ", drops) + "]);");
        }
        for (Col c : d.cols) {
            if (c.original.isEmpty() && !c.drop) {
                added.add(c);
            }
        }
        boolean wire = d.wire && !added.isEmpty();
        if (!wire) {
            List<String> undo = new ArrayList<>();
            for (Col c : added) {
                st.main.add(define(c, false) + ";");
                if (c.type.equals("foreign")) {
                    st.undoDropKeys.add("$table->dropForeign(['" + c.name + "']);");
                }
                undo.add("'" + c.name + "'");
            }
            if (!undo.isEmpty()) {
                st.undoMain.add(0, "$table->dropColumn([" + String.join(", ", undo) + "]);");
            }
        }
        if (d.timestamps != d.hadTimestamps) {
            st.main.add(d.timestamps ? "$table->timestamps();" : "$table->dropTimestamps();");
            st.undoMain.add(d.timestamps ? "$table->dropTimestamps();" : "$table->timestamps();");
        }
        if (d.softDeletes != d.hadSoftDeletes) {
            st.main.add(d.softDeletes ? "$table->softDeletes();" : "$table->dropSoftDeletes();");
            st.undoMain.add(d.softDeletes ? "$table->dropSoftDeletes();" : "$table->softDeletes();");
        }
        List<Change> out = new ArrayList<>();
        if (!st.isEmpty()) {
            out.add(Change.create("database/migrations/" + stamp() + "_update_" + d.table + "_table.php", alterMigration(st),
                    "The changes of the " + d.table + " table (run php artisan migrate; php artisan migrate:rollback undoes them)"));
        }
        if (wire) {
            EntitySpec s = GridGenerator.entity(p, d.model, null);
            if (s == null) {
                s = entity();
            }
            s.fields.clear();
            for (Col c : added) {
                s.fields.add(field(c));
            }
            FieldAdder fa = new FieldAdder(p, s).at(clock.plusSeconds(1));
            out.addAll(fa.generate());
            notes.addAll(fa.notes);
        }
        modelChanges(out, added, wire);
        if (!st.main.isEmpty() && st.main.stream().anyMatch(x -> x.endsWith("->change();")) && p.major > 0 && p.major < 11
                && !p.read("composer.json").contains("doctrine/dbal")) {
            notes.add("Changing a column on Laravel " + p.major + " needs doctrine/dbal: composer require doctrine/dbal");
        }
        if (!dropped.isEmpty()) {
            notes.add("Removing " + String.join(", ", dropped) + " deletes its data; the migration's down() adds the column back empty.");
        }
        for (String r : renamed) {
            usages(r.substring(0, r.indexOf(' ')), "renamed to " + r.substring(r.indexOf("-> ") + 3));
        }
        for (String x : dropped) {
            usages(x, "removed");
        }
        if (out.isEmpty()) {
            notes.add("Nothing changed: the design is the same as the table.");
        } else {
            notes.add("Run php artisan migrate to change the " + d.table + " table.");
        }
        return out;
    }

    private static Col nullableCopy(Col b) {
        Col c = b.copy();
        if (c.defaultValue == null && !c.type.equals("boolean")) {
            c.nullable = true;
        }
        c.unique = c.unique && c.nullable;
        return c;
    }

    private static String foreign(Col c) {
        return "$table->foreign('" + c.name + "')->references('id')->on('" + c.references + "')" + onDelete(c);
    }

    String alterMigration(Steps st) {
        StringBuilder up = new StringBuilder();
        block(up, st.dropKeys);
        block(up, st.renames);
        block(up, st.main);
        block(up, st.keys);
        StringBuilder down = new StringBuilder();
        block(down, st.undoDropKeys);
        block(down, st.undoMain);
        block(down, st.undoRenames);
        block(down, st.undoKeys);
        return "<?php\n\nuse Illuminate\\Database\\Migrations\\Migration;\nuse Illuminate\\Database\\Schema\\Blueprint;\n"
                + "use Illuminate\\Support\\Facades\\Schema;\n\n/**\n * Made by the table designer of JR NetBeans Pilot.\n */\n"
                + "return new class extends Migration\n{\n    public function up(): void\n    {\n" + up
                + "    }\n\n    public function down(): void\n    {\n" + (down.length() == 0 ? "        //\n" : down) + "    }\n};\n";
    }

    private void block(StringBuilder b, List<String> lines) {
        if (lines.isEmpty()) {
            return;
        }
        if (b.length() > 0) {
            b.append("\n");
        }
        b.append("        Schema::table('").append(d.table).append("', function (Blueprint $table) {\n");
        for (String l : lines) {
            b.append("            ").append(l).append("\n");
        }
        b.append("        });\n");
    }

    /** $fillable and casts follow the renamed, removed (and, without wiring, added) columns. */
    private void modelChanges(List<Change> out, List<Col> added, boolean wired) {
        String rel = "app/Models/" + d.model + ".php";
        Change already = null;
        for (Change c : out) {
            if (c.path.equals(rel)) {
                already = c;
            }
        }
        String before = already != null ? already.before : p.read(rel);
        String text = already != null ? already.after : before;
        if (text.isEmpty()) {
            return;
        }
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        String t = text.replace("\r\n", "\n");
        for (Col c : d.cols) {
            if (!c.original.isEmpty() && !c.original.equals(c.name) && !c.drop) {
                t = inArrays(t, c.original, c.name);
            }
        }
        for (Col b : d.before) {
            boolean gone = d.cols.stream().noneMatch(x -> x.original.equals(b.name) && !x.drop);
            if (gone) {
                t = inArrays(t, b.name, null);
            }
        }
        if (!wired && !added.isEmpty()) {
            Matcher f = Pattern.compile("(protected\\s+\\$fillable\\s*=\\s*\\[)([^\\]]*)(\\])").matcher(t);
            if (f.find()) {
                StringBuilder items = new StringBuilder(f.group(2).replaceAll("\\s+$", ""));
                boolean multi = f.group(2).contains("\n");
                for (Col c : added) {
                    String item = "'" + c.name + "'";
                    if (!f.group(2).contains(item)) {
                        if (items.length() > 0 && !items.toString().strip().endsWith(",")) {
                            items.append(",");
                        }
                        items.append(multi ? "\n        " : items.length() == 0 ? "" : " ").append(item).append(multi ? "," : "");
                    }
                }
                t = t.substring(0, f.start(2)) + items + (multi ? "\n    " : "") + t.substring(f.end(2));
            }
        }
        String after = t.replace("\n", nl);
        if (after.equals(text)) {
            return;
        }
        if (already != null) {
            out.remove(already);
        }
        out.add(Change.edit(rel, before, after, "The model follows the table: $fillable and casts"));
    }

    /** A column name in the model's $fillable, $casts, $hidden, $guarded, $dates arrays renamed (or removed when to is null). */
    static String inArrays(String php, String from, String to) {
        Matcher a = Pattern.compile("(protected\\s+\\$(?:fillable|casts|hidden|guarded|dates|appends)\\s*=\\s*\\[)([^\\]]*)(\\])").matcher(php);
        StringBuilder b = new StringBuilder();
        int last = 0;
        while (a.find()) {
            String items = a.group(2);
            String q = Pattern.quote(from);
            String changed;
            if (to == null) {
                changed = items.replaceAll("(?m)^[ \\t]*['\"]" + q + "['\"][ \\t]*(?:=>[ \\t]*[^,\\n]+)?,?[ \\t]*\\n", "")
                        .replaceAll("['\"]" + q + "['\"][ \\t]*(?:=>[ \\t]*[^,\\]]+)?,?[ \\t]*", "");
            } else {
                changed = items.replaceAll("(['\"])" + q + "(['\"])", "$1" + Matcher.quoteReplacement(to) + "$2");
            }
            b.append(php, last, a.start(2)).append(changed);
            last = a.end(2);
        }
        b.append(php.substring(last));
        return b.toString();
    }

    /** The places in the code that still name a column that is renamed or removed. */
    private void usages(String column, String what) {
        List<String> hits = new ArrayList<>();
        Pattern use = Pattern.compile("(['\"])" + Pattern.quote(column) + "\\1|->" + Pattern.quote(column) + "\\b(?!\\s*\\()");
        // only files that work with this model or its table (another table's "title" is not this one)
        Pattern about = Pattern.compile("\\b" + Pattern.quote(d.model) + "\\b|['\"]" + Pattern.quote(d.table) + "['\".]|\\$"
                + Pattern.quote(Inflector.camel(Inflector.snake(d.model))) + "\\b|\\$" + Pattern.quote(Inflector.camel(d.table)) + "\\b");
        for (String dir : new String[] {"app", "resources/views", "routes", "database/factories", "database/seeders", "tests"}) {
            Path root = p.root.resolve(dir);
            if (!Files.isDirectory(root)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(root)) {
                for (Path f : (Iterable<Path>) files.filter(x -> x.toString().endsWith(".php"))::iterator) {
                    String rel = p.root.relativize(f).toString().replace('\\', '/');
                    if (rel.equals("app/Models/" + d.model + ".php")) {
                        continue;
                    }
                    String text = Files.readString(f, StandardCharsets.UTF_8);
                    if (!about.matcher(text).find()) {
                        continue;
                    }
                    String[] lines = text.split("\n", -1);
                    for (int k = 0; k < lines.length && hits.size() < 30; k++) {
                        if (use.matcher(lines[k]).find()) {
                            hits.add(rel + ":" + (k + 1));
                        }
                    }
                }
            } catch (IOException | RuntimeException ex) {
                // a folder that cannot be read is left out
            }
        }
        if (!hits.isEmpty()) {
            notes.add(column + " is " + what + ": the code still names it at " + String.join(", ", hits)
                    + (hits.size() >= 30 ? " ..." : "") + ". Change those places too (they may be another table's " + column + ").");
        }
    }
}
