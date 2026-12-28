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
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;

/**
 * 0.13.0: the data classes of an API, made from the shapes of its sample JSON: typed properties (all nullable, so
 * a missing field is no error), fromArray() and toArray() with the API's own field names, one class for each nested
 * object, and arrays of them for lists of objects. A class named the same by two endpoints gets the fields of both.
 * A model linked to an endpoint gets from{Model}() (send a record) or to{Model}Attributes() (save what comes back).
 */
public final class ApiDtoWriter {

    /** A class to write. */
    static final class Dto {
        final String name;
        JsonShape.Node shape;
        /** A payload (sent): toArray() leaves out the fields that are null. */
        boolean payload;
        /** Models: name -> mapping (API field -> column) to write from/to methods for. */
        final Map<String, ApiSpec.Mapping> sendModels = new LinkedHashMap<>();
        final Map<String, ApiSpec.Mapping> receiveModels = new LinkedHashMap<>();
        /** Nested field key -> class name. */
        final Map<String, String> nested = new LinkedHashMap<>();

        Dto(String name, JsonShape.Node shape, boolean payload) {
            this.name = name;
            this.shape = shape;
            this.payload = payload;
        }
    }

    private final ApiSpec spec;
    final Map<String, Dto> classes = new LinkedHashMap<>();

    ApiDtoWriter(ApiSpec spec) {
        this.spec = spec;
    }

    /** The class for an object shape (nested ones too), merged with a class of the same name; returns its name. */
    String add(String name, JsonShape.Node shape, boolean payload) {
        if (shape == null || !shape.isObject()) {
            return null;
        }
        Dto d = classes.get(name);
        if (d == null) {
            d = new Dto(name, shape, payload);
            classes.put(name, d);
        } else {
            d.shape = JsonShape.merge(d.shape, shape, false);
            d.payload &= payload;
        }
        String base = name.replaceFirst("(Data|Payload)$", "");
        for (Map.Entry<String, JsonShape.Node> f : d.shape.fields.entrySet()) {
            JsonShape.Node n = f.getValue();
            JsonShape.Node obj = n.isObject() ? n : n.isListOfObjects() ? n.item : null;
            if (obj != null) {
                String child = base + Inflector.studly(Inflector.singular(Inflector.snake(prop(f.getKey())))) + "Data";
                d.nested.put(f.getKey(), child);
                add(child, obj, payload);
            }
        }
        return name;
    }

    /** The PHP property name of a JSON key (invoice_number -> invoiceNumber; "first name" -> firstName). */
    static String prop(String key) {
        String k = key.replaceAll("[^A-Za-z0-9_]+", "_").replaceAll("^_+|_+$", "");
        if (k.isEmpty()) {
            k = "value";
        }
        if (Character.isDigit(k.charAt(0))) {
            k = "f" + k;
        }
        String c = k.contains("_") || k.equals(k.toUpperCase(java.util.Locale.ROOT)) ? Inflector.camel(k.toLowerCase(java.util.Locale.ROOT)) : k;
        return Character.toLowerCase(c.charAt(0)) + c.substring(1);
    }

    /** The PHP type of a property ("?int"; "" for an untyped one). */
    String type(Dto d, String key, JsonShape.Node n) {
        switch (n.type) {
            case "integer":
                return "?int";
            case "number":
                return "?float";
            case "boolean":
                return "?bool";
            case "string":
                return "?string";
            case "object":
                return "?" + d.nested.get(key);
            case "array":
                return "array";
            default:
                return "";
        }
    }

    /** {@code $data['k']} read as the property's type. */
    String read(Dto d, String key, JsonShape.Node n, String src) {
        String at = src + "[" + JsonShape.phpString(key) + "]";
        switch (n.type) {
            case "integer":
                return "isset(" + at + ") ? (int) " + at + " : null";
            case "number":
                return "isset(" + at + ") ? (float) " + at + " : null";
            case "boolean":
                return "isset(" + at + ") ? (bool) " + at + " : null";
            case "string":
                return "isset(" + at + ") ? (string) " + at + " : null";
            case "object":
                return "isset(" + at + ") && is_array(" + at + ") ? " + d.nested.get(key) + "::fromArray(" + at + ") : null";
            case "array":
                if (n.isListOfObjects()) {
                    return "array_map(fn ($row) => " + d.nested.get(key) + "::fromArray((array) $row), (array) (" + at + " ?? []))";
                }
                return "(array) (" + at + " ?? [])";
            default:
                return at + " ?? null";
        }
    }

    /** The PHP code of every class (file -> text). */
    Map<String, String> files() {
        Map<String, String> out = new LinkedHashMap<>();
        for (Dto d : classes.values()) {
            out.put(spec.folder() + "/Data/" + d.name + ".php", write(d));
        }
        return out;
    }

    private String write(Dto d) {
        StringBuilder b = new StringBuilder();
        Set<String> uses = new LinkedHashSet<>();
        for (String m : d.sendModels.keySet()) {
            uses.add("App\\Models\\" + m);
        }
        for (String m : d.receiveModels.keySet()) {
            uses.add("App\\Models\\" + m);
        }
        b.append("<?php\n\nnamespace ").append(spec.namespace()).append("\\Data;\n\n");
        for (String u : uses) {
            b.append("use ").append(u).append(";\n");
        }
        if (!uses.isEmpty()) {
            b.append("\n");
        }
        b.append("/**\n * ").append(d.payload ? "The data sent to" : "A record of").append(" the ").append(spec.name)
                .append(" API.\n */\n");
        b.append("class ").append(d.name).append("\n{\n");
        for (Map.Entry<String, JsonShape.Node> f : d.shape.fields.entrySet()) {
            String t = type(d, f.getKey(), f.getValue());
            if (f.getValue().isListOfObjects()) {
                b.append("    /** @var ").append(d.nested.get(f.getKey())).append("[] */\n");
            }
            b.append("    public ").append(t.isEmpty() ? "" : t + " ").append("$").append(prop(f.getKey()))
                    .append(t.equals("array") ? " = [];\n" : " = null;\n");
        }
        b.append("\n    public static function fromArray(array $data): self\n    {\n        $item = new self();\n");
        for (Map.Entry<String, JsonShape.Node> f : d.shape.fields.entrySet()) {
            b.append("        $item->").append(prop(f.getKey())).append(" = ").append(read(d, f.getKey(), f.getValue(), "$data"))
                    .append(";\n");
        }
        b.append("\n        return $item;\n    }\n\n");
        b.append("    public function toArray(): array\n    {\n        ").append(d.payload ? "$data = [\n" : "return [\n");
        for (Map.Entry<String, JsonShape.Node> f : d.shape.fields.entrySet()) {
            String p = "$this->" + prop(f.getKey());
            String v;
            if (f.getValue().isObject()) {
                v = p + " ? " + p + "->toArray() : null";
            } else if (f.getValue().isListOfObjects()) {
                v = "array_map(fn (" + d.nested.get(f.getKey()) + " $row) => $row->toArray(), " + p + ")";
            } else {
                v = p;
            }
            b.append("            ").append(JsonShape.phpString(f.getKey())).append(" => ").append(v).append(",\n");
        }
        b.append("        ];\n");
        if (d.payload) {
            b.append("\n        return array_filter($data, fn ($value) => $value !== null && $value !== []);\n");
        }
        b.append("    }\n");
        for (Map.Entry<String, ApiSpec.Mapping> m : d.sendModels.entrySet()) {
            b.append(fromModel(d, m.getKey(), m.getValue()));
        }
        for (Map.Entry<String, ApiSpec.Mapping> m : d.receiveModels.entrySet()) {
            b.append(toModel(d, m.getKey(), m.getValue()));
        }
        b.append("}\n");
        return b.toString();
    }

    /** from{Model}(): the API data made from a record of the model. */
    private String fromModel(Dto d, String model, ApiSpec.Mapping m) {
        String var = "$" + Inflector.camel(Inflector.snake(model));
        StringBuilder b = new StringBuilder();
        b.append("\n    public static function from").append(model).append("(").append(model).append(" ").append(var)
                .append("): self\n    {\n        $item = new self();\n");
        Set<String> made = new LinkedHashSet<>();
        for (Map.Entry<String, String> f : m.fields.entrySet()) {
            String path = f.getKey();
            if (path.contains("*") || f.getValue().isBlank()) {
                continue;
            }
            JsonShape.Node n = JsonShape.at(d.shape, path);
            if (n == null || !n.isScalar()) {
                continue;
            }
            String[] parts = path.split("\\.");
            StringBuilder target = new StringBuilder("$item");
            Dto owner = d;
            for (int k = 0; k < parts.length - 1; k++) {
                String child = owner.nested.get(parts[k]);
                target.append("->").append(prop(parts[k]));
                if (child == null) {
                    break;
                }
                if (made.add(target.toString())) {
                    b.append("        ").append(target).append(" = ").append(target).append(" ?? new ").append(child).append("();\n");
                }
                owner = classes.get(child);
            }
            target.append("->").append(prop(parts[parts.length - 1]));
            b.append("        ").append(target).append(" = ").append(cast(var + "->" + f.getValue(), n)).append(";\n");
        }
        b.append("\n        return $item;\n    }\n");
        return b.toString();
    }

    /** to{Model}Attributes(): the model's columns from this record of the API. */
    private String toModel(Dto d, String model, ApiSpec.Mapping m) {
        StringBuilder b = new StringBuilder();
        b.append("\n    public function to").append(model).append("Attributes(): array\n    {\n        return [\n");
        for (Map.Entry<String, String> f : m.fields.entrySet()) {
            String path = f.getKey();
            if (path.contains("*") || f.getValue().isBlank()) {
                continue;
            }
            JsonShape.Node n = JsonShape.at(d.shape, path);
            if (n != null && !n.isScalar() && !path.contains(".")) {
                // 0.14.0: an object or a list of the record kept in a JSON column (cast to an array by the model)
                String pr = "$this->" + prop(path);
                String v = n.isObject() ? pr + " === null ? null : " + pr + "->toArray()"
                        : n.isListOfObjects() ? "array_map(fn ($row) => $row->toArray(), " + pr + ")" : pr;
                b.append("            ").append(JsonShape.phpString(f.getValue())).append(" => ").append(v).append(",\n");
                continue;
            }
            if (n == null || !n.isScalar()) {
                continue;
            }
            String[] parts = path.split("\\.");
            StringBuilder expr = new StringBuilder("$this");
            StringBuilder guard = new StringBuilder();
            for (int k = 0; k < parts.length; k++) {
                expr.append("->").append(prop(parts[k]));
                if (k < parts.length - 1) {
                    guard.append(guard.length() == 0 ? "" : " && ").append(expr);
                }
            }
            String v = guard.length() == 0 ? expr.toString() : guard + " ? " + expr + " : null";
            b.append("            ").append(JsonShape.phpString(f.getValue())).append(" => ").append(v).append(",\n");
        }
        b.append("        ];\n    }\n");
        return b.toString();
    }

    /** A model value as the API field's type (dates formatted like the sample). */
    static String cast(String expr, JsonShape.Node n) {
        switch (n.type) {
            case "integer":
                return expr + " === null ? null : (int) " + expr;
            case "number":
                return expr + " === null ? null : (float) " + expr;
            case "boolean":
                return expr + " === null ? null : (bool) " + expr;
            case "string":
                if (n.format.equals("date") || n.format.equals("datetime")) {
                    String f = n.format.equals("date") ? "Y-m-d" : String.valueOf(n.example).contains("T") ? "Y-m-d\\TH:i:sP" : "Y-m-d H:i:s";
                    return expr + " instanceof \\DateTimeInterface ? " + expr + "->format('" + f + "') : (" + expr + " === null ? null : "
                            + "(string) " + expr + ")";
                }
                return expr + " === null ? null : (string) " + expr;
            default:
                return expr;
        }
    }

    /** The scalar fields of a record that a model column can take (paths through objects, not lists). */
    public static List<String> mappable(JsonShape.Node record) {
        List<String> out = new ArrayList<>();
        for (JsonShape.Field f : JsonShape.leaves(record, 3)) {
            if (!f.path.contains("*") && f.node.isScalar()) {
                out.add(f.path);
            }
        }
        return out;
    }
}
