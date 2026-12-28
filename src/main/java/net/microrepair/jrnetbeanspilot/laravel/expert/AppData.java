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
import java.util.TreeMap;

/**
 * 0.18.0: the app's tables as the Query builder and the Dashboard see them: each table with its model (when it has
 * one), its columns and their kinds, and the tables its foreign keys point to. From the database when its structure
 * was read, else from the models and migrations.
 */
public final class AppData {

    /** One column. */
    public static final class Col {
        public final String name;
        /** Laravel's kind: integer, decimal, string, text, boolean, date, datetime, timestamp, foreign, enum, json ... */
        public final String type;
        /** For a foreign key: the table and column it points to. */
        public String references = "";
        public String refColumn = "id";

        public Col(String name, String type) {
            this.name = name;
            this.type = type == null ? "string" : type.toLowerCase(Locale.ROOT);
        }

        public boolean numeric() {
            return type.matches("(?:big|small|tiny|medium|unsigned)*(?:integer|int)|decimal|float|double|real|numeric|money|unsigned\\w*")
                    && !foreign();
        }

        public boolean date() {
            return type.matches("date|datetime|timestamp|datetimetz|timestamptz|date_time|time\\w*") && !type.equals("time");
        }

        public boolean foreign() {
            return type.equals("foreign") || !references.isEmpty();
        }

        /** A column to group by: a kind with few values (enum, boolean, a short string), or a foreign key. */
        public boolean groupable() {
            return type.matches("enum|boolean|string|char|varchar") || foreign();
        }
    }

    /** One table. */
    public static final class Source {
        public final String table;
        /** The model class (without App\Models\), "" for a table without one. */
        public String model = "";
        public String key = "id";
        public final List<Col> cols = new ArrayList<>();

        Source(String table) {
            this.table = table;
        }

        public Col col(String name) {
            for (Col c : cols) {
                if (c.name.equalsIgnoreCase(name)) {
                    return c;
                }
            }
            return null;
        }

        /** The column that names a record (name, title, label ...); the key when none. */
        public String labelColumn() {
            for (String n : List.of("name", "title", "label", "full_name", "number", "code", "email", "description", "nombre", "titulo")) {
                if (col(n) != null) {
                    return n;
                }
            }
            for (Col c : cols) {
                if (c.type.matches("string|varchar|char") && !c.name.matches("(?i).*(password|token|secret).*")) {
                    return c.name;
                }
            }
            return key;
        }

        @Override
        public String toString() {
            return model.isEmpty() ? table : table + " (" + model + ")";
        }
    }

    public final Map<String, Source> sources = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

    private AppData() {
    }

    /** The tables of the app (the plugin's own and Laravel's housekeeping tables left out). */
    public static AppData of(LaravelProfile p) {
        AppData d = new AppData();
        DbSchema db = p.database();
        LaravelIndex idx = LaravelIndex.of(p);
        if (db != null) {
            for (DbSchema.Table t : db.tables) {
                if (housekeeping(t.name)) {
                    continue;
                }
                Source s = new Source(t.name);
                if (!t.primary.isEmpty()) {
                    s.key = t.primary.get(0);
                }
                for (DbSchema.Column c : t.columns) {
                    Col col = new Col(c.name, c.laravelType());
                    DbSchema.ForeignKey fk = t.foreignOf(c.name);
                    if (fk != null) {
                        col.references = fk.table;
                        col.refColumn = fk.refColumns.isEmpty() ? "id" : fk.refColumns.get(0);
                    }
                    s.cols.add(col);
                }
                d.sources.put(t.name, s);
            }
        }
        for (LaravelIndex.Model m : idx.models.values()) {
            if (m.table.isEmpty() || m.name.equals("AuditLog")) {
                continue;
            }
            Source s = d.sources.get(m.table);
            if (s == null) {
                EntitySpec e = GridGenerator.entity(p, m.name, db);
                if (e == null) {
                    continue;
                }
                s = new Source(m.table);
                s.key = e.primaryKey;
                if (e.fields.stream().noneMatch(f -> f.name.equals(e.primaryKey))) {
                    s.cols.add(new Col(e.primaryKey, e.incrementing ? "integer" : "string"));
                }
                for (EntitySpec.Field f : e.fields) {
                    Col col = new Col(f.name, f.type);
                    if (f.isForeign()) {
                        col.references = f.references.isEmpty() ? Inflector.table(f.relatedModel()) : f.references.replaceFirst("^.*\\.", "");
                        col.refColumn = f.refColumn;
                    }
                    s.cols.add(col);
                }
                if (e.timestamps) {
                    addIfMissing(s, "created_at", "timestamp");
                    addIfMissing(s, "updated_at", "timestamp");
                }
                if (e.softDeletes) {
                    addIfMissing(s, "deleted_at", "timestamp");
                }
                d.sources.put(m.table, s);
            }
            s.model = m.name;
        }
        return d;
    }

    private static void addIfMissing(Source s, String name, String type) {
        if (s.col(name) == null) {
            s.cols.add(new Col(name, type));
        }
    }

    static boolean housekeeping(String table) {
        return table.matches("(?i)migrations|failed_jobs|jobs|job_batches|cache|cache_locks|sessions|password_reset_tokens|password_resets"
                + "|personal_access_tokens|telescope_\\w+|pulse_\\w+|sqlite_\\w+");
    }

    /** The models' sources only (what an Eloquent query starts from). */
    public List<Source> withModels() {
        List<Source> out = new ArrayList<>();
        for (Source s : sources.values()) {
            if (!s.model.isEmpty()) {
                out.add(s);
            }
        }
        return out;
    }
}
