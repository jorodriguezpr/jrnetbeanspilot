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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;

/**
 * 0.24.0: where a model really is. A model can be in app/Models, in a folder under it (app/Models/Shop/Item.php) or,
 * in older apps, in app/ itself; its table can be named by $table. The builder used to look only at
 * app/Models/&lt;Model&gt;.php, so such models got the wrong table and the wrong class in the code it wrote.
 */
final class ModelFiles {

    private static final Pattern TABLE = Pattern.compile("\\$table\\s*=\\s*['\"]([\\w.]+)['\"]");
    private static final Pattern NAMESPACE = Pattern.compile("(?m)^\\s*namespace\\s+([\\w\\\\]+)\\s*;");
    private static final Pattern FILLABLE = Pattern.compile("(?s)\\$fillable\\s*=\\s*\\[(.*?)\\]");
    private static final Pattern CASTS = Pattern.compile("(?s)(?:\\$casts\\s*=\\s*\\[|function\\s+casts\\s*\\(\\s*\\)\\s*:\\s*array\\s*\\{\\s*return\\s*\\[)(.*?)\\]");

    private ModelFiles() {
    }

    /** The model's file (relative to the project), or "" when there is none. */
    static String file(LaravelProfile p, String model) {
        String m = model.replace('\\', '/');
        if (p.exists("app/Models/" + m + ".php") && sameCase(p.root.resolve("app/Models/" + m + ".php"))) {
            return "app/Models/" + m + ".php";
        }
        String base = m.substring(m.lastIndexOf('/') + 1);
        for (String dir : new String[] {"app/Models", "app"}) {
            Path d = p.root.resolve(dir);
            if (!Files.isDirectory(d)) {
                continue;
            }
            try (Stream<Path> s = Files.walk(d, dir.equals("app") ? 1 : 6)) {
                Path hit = s.filter(x -> x.getFileName().toString().equals(base + ".php"))
                        .filter(x -> ModelFiles.isModel(read(x))).findFirst().orElse(null);
                if (hit != null) {
                    return p.root.relativize(hit).toString().replace('\\', '/');
                }
            } catch (IOException e) {
                // a folder that cannot be read has no model
            }
        }
        return "";
    }

    /**
     * The model a foreign key points to (customer_id -> Customer, order_item_id -> OrderItem or Order_item or
     * order_item, whichever exists); StudlyCase when none does.
     */
    static String forKey(LaravelProfile p, String base) {
        String studly = Inflector.studly(base);
        String under = base.isEmpty() ? base : Character.toUpperCase(base.charAt(0)) + base.substring(1);
        for (String c : new String[] {studly, under, base}) {
            if (!c.isEmpty() && exists(p, c)) {
                return c;
            }
        }
        return studly;
    }

    /** True when a model file of this name exists anywhere a model can be. */
    static boolean exists(LaravelProfile p, String model) {
        return !file(p, model).isEmpty();
    }

    /** The model's class with its namespace: App\Models\Shop\Item; App\Models\&lt;Model&gt; when it is not made yet. */
    static String cls(LaravelProfile p, String model) {
        String f = file(p, model);
        String base = model.substring(model.replace('/', '\\').lastIndexOf('\\') + 1);
        if (f.isEmpty()) {
            return "App\\Models\\" + model.replace('/', '\\');
        }
        Matcher ns = NAMESPACE.matcher(p.read(f));
        return ns.find() ? ns.group(1) + "\\" + base : "App\\Models\\" + base;
    }

    /** The model's namespace with a backslash at the end: App\\Models\\, or App\\Models\\Shop\\ for a model in a folder. */
    static String namespace(LaravelProfile p, String model) {
        String c = cls(p, model);
        return c.substring(0, c.lastIndexOf('\\') + 1);
    }

    /** The model's table: its $table, or the plural snake case of its name. */
    static String table(LaravelProfile p, String model) {
        String f = file(p, model);
        Matcher tm = TABLE.matcher(f.isEmpty() ? "" : p.read(f));
        String base = model.substring(model.replace('/', '\\').lastIndexOf('\\') + 1);
        return tm.find() ? tm.group(1) : Inflector.table(base);
    }

    /** The table's columns read from the migrations (name, case and a schema in front do not matter), or null. */
    static Map<String, String> migrationColumns(LaravelProfile p, String table) {
        String want = table.toLowerCase(Locale.ROOT).replaceFirst("^.*\\.", "");
        for (Map.Entry<String, Map<String, String>> e : p.tables.entrySet()) {
            if (e.getKey().equalsIgnoreCase(table) || e.getKey().toLowerCase(Locale.ROOT).replaceFirst("^.*\\.", "").equals(want)) {
                return e.getValue();
            }
        }
        return null;
    }

    /**
     * The last way to know a model's columns, when the database cannot be read and no migration makes its table: the
     * model's $fillable, typed by its casts (column -> Blueprint type). Empty when the model lists none.
     */
    static Map<String, String> fillableColumns(LaravelProfile p, String model) {
        Map<String, String> out = new LinkedHashMap<>();
        String f = file(p, model);
        if (f.isEmpty()) {
            return out;
        }
        String src = p.read(f);
        Map<String, String> casts = new LinkedHashMap<>();
        Matcher c = CASTS.matcher(src);
        if (c.find()) {
            Matcher kv = Pattern.compile("['\"]([\\w]+)['\"]\\s*=>\\s*['\"]?([\\w:\\\\]+)").matcher(c.group(1));
            while (kv.find()) {
                casts.put(kv.group(1), kv.group(2).toLowerCase(Locale.ROOT));
            }
        }
        Matcher fl = FILLABLE.matcher(src);
        if (fl.find()) {
            Matcher q = Pattern.compile("['\"]([^'\"]+)['\"]").matcher(fl.group(1));
            while (q.find()) {
                String col = q.group(1);
                String cast = casts.getOrDefault(col, "");
                String type;
                if (col.endsWith("_id")) {
                    type = "foreignId";
                } else if (cast.startsWith("int")) {
                    type = "integer";
                } else if (cast.startsWith("decimal") || cast.equals("float") || cast.equals("double")) {
                    type = "decimal";
                } else if (cast.startsWith("bool")) {
                    type = "boolean";
                } else if (cast.startsWith("datetime") || cast.startsWith("immutable_datetime") || cast.equals("timestamp")) {
                    type = "dateTime";
                } else if (cast.startsWith("date") || cast.startsWith("immutable_date")) {
                    type = "date";
                } else if (cast.equals("array") || cast.equals("json") || cast.startsWith("asarrayobject") || cast.equals("collection")) {
                    type = "json";
                } else {
                    type = "string";
                }
                out.put(col, type);
            }
        }
        return out;
    }

    /** The file's real name has this case (Windows finds Tbl_customer.php for tbl_customer.php; Linux does not). */
    private static boolean sameCase(Path f) {
        try {
            return f.toRealPath().getFileName().toString().equals(f.getFileName().toString());
        } catch (IOException e) {
            return false;
        }
    }

    private static boolean isModel(String src) {
        return src.contains("extends Model") || src.contains("extends Authenticatable") || src.contains("extends Pivot")
                || src.contains("Eloquent\\Model");
    }

    private static String read(Path f) {
        try {
            return Files.readString(f);
        } catch (IOException e) {
            return "";
        }
    }
}
