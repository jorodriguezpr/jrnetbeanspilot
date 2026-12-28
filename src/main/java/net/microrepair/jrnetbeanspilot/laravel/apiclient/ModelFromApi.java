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
package net.microrepair.jrnetbeanspilot.laravel.apiclient;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;

/**
 * 0.14.0: a NEW Eloquent model (migration + model class) made from one record of an API's answer. Every field of the
 * record becomes a nullable column of the matching type (whole number, decimal, true/false, date, date-time, text);
 * an object or a list inside the record becomes a JSON column (cast to an array). The table keeps its own id; the
 * API's id is saved as {@code api_id} and the chosen key field gets a unique index, so saving the answer again
 * updates the rows instead of adding them twice.
 */
public final class ModelFromApi {

    /** One column: the API field it takes, its name, its migration call and its cast ("" = none). */
    public static final class Column {
        public final String field;
        public final String name;
        public final String type;
        public final String cast;
        public final boolean json;

        Column(String field, String name, String type, String cast, boolean json) {
            this.field = field;
            this.name = name;
            this.type = type;
            this.cast = cast;
            this.json = json;
        }
    }

    public final String model;
    public final String table;
    public final List<Column> columns = new ArrayList<>();
    /** The API field and the column that find a row again ("" when none). */
    public String keyField = "";
    public String keyColumn = "";

    private ModelFromApi(String model, String table) {
        this.model = model;
        this.table = table;
    }

    /** Columns for a record shape; {@code keyField} = the API field that is unique ("" = id when there is one). */
    public static ModelFromApi plan(JsonShape.Node record, String model, String keyField) {
        if (record == null || !record.isObject()) {
            throw new IllegalArgumentException("The answer has no record (an object) to make a model from");
        }
        if (!model.matches("[A-Z][A-Za-z0-9]*")) {
            throw new IllegalArgumentException("The model name must be StudlyCase, such as Invoice");
        }
        ModelFromApi m = new ModelFromApi(model, Inflector.plural(Inflector.snake(model)));
        Set<String> used = new LinkedHashSet<>(List.of("id", "created_at", "updated_at"));
        String key = keyField == null || keyField.isBlank() ? (record.fields.containsKey("id") ? "id" : "") : keyField.strip();
        if (!key.isEmpty() && (!record.fields.containsKey(key) || !record.fields.get(key).isScalar())) {
            throw new IllegalArgumentException("The key \"" + key + "\" must be a field of the record (not an object or a list)");
        }
        for (Map.Entry<String, JsonShape.Node> f : record.fields.entrySet()) {
            String name = column(f.getKey());
            if (used.contains(name)) {
                name = "api_" + name;
            }
            for (int n = 2; used.contains(name); n++) {
                name = column(f.getKey()) + "_" + n;
            }
            used.add(name);
            JsonShape.Node n = f.getValue();
            Column c = n.isScalar() ? scalar(f.getKey(), name, n) : new Column(f.getKey(), name, "json", "array", true);
            m.columns.add(c);
            if (f.getKey().equals(key)) {
                m.keyField = key;
                m.keyColumn = name;
            }
        }
        if (m.columns.isEmpty()) {
            throw new IllegalArgumentException("The record has no fields");
        }
        return m;
    }

    /** A column name from a JSON key: invoiceNumber -> invoice_number, "First Name" -> first_name. */
    static String column(String key) {
        String s = Inflector.snake(key.replaceAll("[^A-Za-z0-9_]+", "_")).replaceAll("_+", "_").replaceAll("^_|_$", "")
                .toLowerCase(java.util.Locale.ROOT);
        if (s.isEmpty()) {
            s = "value";
        }
        return Character.isDigit(s.charAt(0)) ? "f_" + s : s;
    }

    private static Column scalar(String field, String name, JsonShape.Node n) {
        switch (n.type) {
            case "integer":
                return new Column(field, name, "bigInteger", "integer", false);
            case "number":
                return new Column(field, name, "decimal", "float", false);
            case "boolean":
                return new Column(field, name, "boolean", "boolean", false);
            case "string":
                switch (n.format) {
                    case "date":
                        return new Column(field, name, "date", "date", false);
                    case "datetime":
                        return new Column(field, name, "dateTime", "datetime", false);
                    case "uuid":
                        return new Column(field, name, "uuid", "", false);
                    default:
                        return new Column(field, name, n.maxLength > 255 ? "text" : "string", "", false);
                }
            default:
                // only null in the sample: text keeps any value
                return new Column(field, name, "text", "", false);
        }
    }

    /** The mapping for the API client (receive: the answer's records are saved as rows of this model). */
    public ApiSpec.Mapping mapping() {
        ApiSpec.Mapping mp = new ApiSpec.Mapping();
        mp.model = model;
        mp.direction = "receive";
        mp.apiKey = keyField;
        mp.modelKey = keyColumn;
        for (Column c : columns) {
            mp.fields.put(c.field, c.name);
        }
        return mp;
    }

    /** The migration and the model, as changes to review. {@code stamp}: 2026_12_28_101500. */
    public List<Change> files(LaravelProfileView p, String stamp) {
        List<Change> out = new ArrayList<>();
        String modelPath = "app/Models/" + model + ".php";
        if (p.exists(modelPath)) {
            throw new IllegalArgumentException(modelPath + " already exists: choose another model name, or link the existing model");
        }
        out.add(Change.create("database/migrations/" + stamp + "_create_" + table + "_table.php", migration(),
                "The table for the " + model + " records the API gives (run php artisan migrate)"));
        out.add(Change.create(modelPath, modelClass(), "The model of the " + table + " table, made from the API's answer"));
        return out;
    }

    /** What the files need to know about the project. */
    public interface LaravelProfileView {
        boolean exists(String rel);
    }

    String migration() {
        StringBuilder b = new StringBuilder("<?php\n\nuse Illuminate\\Database\\Migrations\\Migration;\n"
                + "use Illuminate\\Database\\Schema\\Blueprint;\nuse Illuminate\\Support\\Facades\\Schema;\n\n");
        b.append("return new class extends Migration\n{\n    public function up(): void\n    {\n");
        b.append("        Schema::create('").append(table).append("', function (Blueprint $table) {\n            $table->id();\n");
        for (Column c : columns) {
            b.append("            $table->").append(c.type).append("('").append(c.name).append("'");
            if (c.type.equals("decimal")) {
                b.append(", 15, 4");
            }
            b.append(")->nullable()");
            if (c.name.equals(keyColumn)) {
                b.append("->unique()");
            }
            b.append(";\n");
        }
        b.append("            $table->timestamps();\n        });\n    }\n\n    public function down(): void\n    {\n");
        b.append("        Schema::dropIfExists('").append(table).append("');\n    }\n};\n");
        return b.toString();
    }

    String modelClass() {
        StringBuilder b = new StringBuilder("<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\n");
        b.append("/**\n * A record of the ").append(table).append(" table, filled from an API's answer.\n */\n");
        b.append("class ").append(model).append(" extends Model\n{\n    protected $fillable = [\n");
        for (Column c : columns) {
            b.append("        '").append(c.name).append("',\n");
        }
        b.append("    ];\n");
        Map<String, String> casts = new LinkedHashMap<>();
        for (Column c : columns) {
            if (!c.cast.isEmpty()) {
                casts.put(c.name, c.cast);
            }
        }
        if (!casts.isEmpty()) {
            b.append("\n    protected $casts = [\n");
            for (Map.Entry<String, String> c : casts.entrySet()) {
                b.append("        '").append(c.getKey()).append("' => '").append(c.getValue()).append("',\n");
            }
            b.append("    ];\n");
        }
        b.append("}\n");
        return b.toString();
    }
}
