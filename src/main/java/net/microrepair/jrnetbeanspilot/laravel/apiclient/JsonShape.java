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
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 0.13.0: the shape of sample JSON: objects with their fields, arrays with the shape of their items (all items
 * merged), and the type of each value (string, integer, number, boolean, or unknown for null), with formats a
 * string shows (date, date-time, email, URL, UUID). Whole numbers and decimals are told apart. Also writes JSON
 * pretty and as a PHP array literal.
 */
public final class JsonShape {

    /** One value of the shape. */
    public static final class Node {
        /** object, array, string, integer, number, boolean, unknown */
        public String type;
        /** date, datetime, email, url, uuid, or "" */
        public String format = "";
        /** A sample had null here. */
        public boolean nullable;
        /** Some samples (items of an array) do not have this field. */
        public boolean optional;
        public final Map<String, Node> fields = new LinkedHashMap<>();
        public Node item;
        /** The first value seen (for scalars). */
        public Object example;
        public int maxLength;

        Node(String type) {
            this.type = type;
        }

        public boolean isObject() {
            return type.equals("object");
        }

        public boolean isArray() {
            return type.equals("array");
        }

        public boolean isScalar() {
            return !isObject() && !isArray();
        }

        /** An array whose items are objects. */
        public boolean isListOfObjects() {
            return isArray() && item != null && item.isObject();
        }
    }

    /** A field of a shape, flat: its path (customer.name, lines.*.qty) and its node. */
    public static final class Field {
        public final String path;
        public final Node node;

        Field(String path, Node node) {
            this.path = path;
            this.node = node;
        }
    }

    private JsonShape() {
    }

    /** The shape of a sample (null for an empty text). Throws IllegalArgumentException with the place of a mistake. */
    public static Node of(String json) {
        if (json == null || json.isBlank()) {
            return null;
        }
        return shape(read(json));
    }

    /** The value of a sample (maps keep their order; numbers are Long or Double). */
    public static Object read(String json) {
        Reader r = new Reader(json);
        r.ws();
        Object v = r.value();
        r.ws();
        if (r.i < r.s.length()) {
            throw r.err("more text after the JSON value");
        }
        return v;
    }

    private static final Pattern DATE = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern DATETIME = Pattern.compile("\\d{4}-\\d{2}-\\d{2}[T ]\\d{2}:\\d{2}(:\\d{2}(\\.\\d+)?)?(Z|[+-]\\d{2}:?\\d{2})?");
    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s]+\\.[^@\\s]+");
    private static final Pattern URL = Pattern.compile("(?i)https?://\\S+");
    private static final Pattern UUID = Pattern.compile("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");

    @SuppressWarnings("unchecked")
    static Node shape(Object v) {
        if (v instanceof Map) {
            Node n = new Node("object");
            for (Map.Entry<String, Object> e : ((Map<String, Object>) v).entrySet()) {
                n.fields.put(e.getKey(), shape(e.getValue()));
            }
            return n;
        }
        if (v instanceof List) {
            Node n = new Node("array");
            for (Object o : (List<Object>) v) {
                n.item = n.item == null ? shape(o) : merge(n.item, shape(o), true);
            }
            return n;
        }
        if (v == null) {
            Node n = new Node("unknown");
            n.nullable = true;
            return n;
        }
        Node n;
        if (v instanceof Boolean) {
            n = new Node("boolean");
        } else if (v instanceof Long) {
            n = new Node("integer");
        } else if (v instanceof Number) {
            n = new Node("number");
        } else {
            String s = String.valueOf(v);
            n = new Node("string");
            n.maxLength = s.length();
            n.format = DATETIME.matcher(s).matches() && !DATE.matcher(s).matches() ? "datetime" : DATE.matcher(s).matches() ? "date"
                    : EMAIL.matcher(s).matches() ? "email" : URL.matcher(s).matches() ? "url" : UUID.matcher(s).matches() ? "uuid" : "";
        }
        n.example = v;
        return n;
    }

    /** Two shapes of the same place as one: fields of both (missing ones optional), types widened. */
    public static Node merge(Node a, Node b, boolean items) {
        if (a == null) {
            return b;
        }
        if (b == null) {
            return a;
        }
        if (a.type.equals("unknown") && !b.type.equals("unknown")) {
            b.nullable = true;
            return b;
        }
        if (b.type.equals("unknown")) {
            a.nullable = true;
            return a;
        }
        if (a.isObject() && b.isObject()) {
            for (Map.Entry<String, Node> e : b.fields.entrySet()) {
                Node old = a.fields.get(e.getKey());
                if (old == null) {
                    e.getValue().optional |= items;
                    a.fields.put(e.getKey(), e.getValue());
                } else {
                    a.fields.put(e.getKey(), merge(old, e.getValue(), items));
                }
            }
            for (Map.Entry<String, Node> e : a.fields.entrySet()) {
                if (!b.fields.containsKey(e.getKey())) {
                    e.getValue().optional |= items;
                }
            }
            return a;
        }
        if (a.isArray() && b.isArray()) {
            a.item = merge(a.item, b.item, true);
            return a;
        }
        if (a.type.equals(b.type)) {
            a.maxLength = Math.max(a.maxLength, b.maxLength);
            if (!a.format.equals(b.format)) {
                a.format = a.format.equals("date") && b.format.equals("datetime") || a.format.equals("datetime")
                        && b.format.equals("date") ? "datetime" : "";
            }
            a.nullable |= b.nullable;
            return a;
        }
        if (a.type.equals("integer") && b.type.equals("number") || a.type.equals("number") && b.type.equals("integer")) {
            a.type = "number";
            a.nullable |= b.nullable;
            return a;
        }
        // mixed values: kept as strings
        Node s = new Node("string");
        s.nullable = a.nullable || b.nullable;
        s.example = a.example;
        return s;
    }

    /** The node at a dot path (customer.name; lines.* for the items of an array), or null. */
    public static Node at(Node root, String path) {
        if (root == null || path == null || path.isEmpty()) {
            return root;
        }
        Node n = root;
        for (String part : path.split("\\.")) {
            if (n == null) {
                return null;
            }
            n = part.equals("*") ? n.item : n.fields.get(part);
        }
        return n;
    }

    /** The scalar fields under a node with their dot paths (array items as path.*.field), up to {@code depth} levels. */
    public static List<Field> leaves(Node root, int depth) {
        List<Field> out = new ArrayList<>();
        leaves(root, "", depth, out);
        return out;
    }

    private static void leaves(Node n, String prefix, int depth, List<Field> out) {
        if (n == null || depth < 0) {
            return;
        }
        if (n.isObject()) {
            for (Map.Entry<String, Node> e : n.fields.entrySet()) {
                String p = prefix.isEmpty() ? e.getKey() : prefix + "." + e.getKey();
                if (e.getValue().isScalar()) {
                    out.add(new Field(p, e.getValue()));
                } else {
                    leaves(e.getValue(), p, depth - 1, out);
                }
            }
        } else if (n.isArray()) {
            if (n.item != null && n.item.isScalar()) {
                out.add(new Field(prefix, n));
            } else {
                leaves(n.item, prefix.isEmpty() ? "*" : prefix + ".*", depth - 1, out);
            }
        }
    }

    /**
     * Where the list of records is in an answer: "" when the answer is the list, "data" for {"data": [...], "meta": ...};
     * null when the answer holds no list of objects.
     */
    public static String listPath(Node response) {
        if (response == null) {
            return null;
        }
        if (response.isListOfObjects()) {
            return "";
        }
        if (response.isObject()) {
            for (String k : new String[] {"data", "items", "results", "records", "rows", "list", "content", "value"}) {
                Node n = response.fields.get(k);
                if (n != null && n.isListOfObjects()) {
                    return k;
                }
            }
            // a wrapper ({"invoices": [...], "count": 2}), not a record that holds a list (an invoice and its lines)
            int plain = 0;
            for (Map.Entry<String, Node> e : response.fields.entrySet()) {
                if (e.getKey().matches("(?i)id|uuid|.*_id|.*Id") || e.getValue().isScalar() && ++plain > 4) {
                    return null;
                }
            }
            String only = null;
            for (Map.Entry<String, Node> e : response.fields.entrySet()) {
                if (e.getValue().isListOfObjects()) {
                    if (only != null) {
                        return null;
                    }
                    only = e.getKey();
                }
            }
            return only;
        }
        return null;
    }

    // ---------------------------------------------------------------- writing

    /** JSON with 2-space indentation. */
    public static String pretty(String json) {
        StringBuilder b = new StringBuilder();
        pretty(b, read(json), "");
        return b.toString();
    }

    @SuppressWarnings("unchecked")
    private static void pretty(StringBuilder b, Object v, String in) {
        if (v instanceof Map) {
            Map<String, Object> m = (Map<String, Object>) v;
            if (m.isEmpty()) {
                b.append("{}");
                return;
            }
            b.append("{\n");
            int k = 0;
            for (Map.Entry<String, Object> e : m.entrySet()) {
                b.append(in).append("  ");
                str(b, e.getKey());
                b.append(": ");
                pretty(b, e.getValue(), in + "  ");
                b.append(++k < m.size() ? ",\n" : "\n");
            }
            b.append(in).append('}');
        } else if (v instanceof List) {
            List<Object> l = (List<Object>) v;
            if (l.isEmpty()) {
                b.append("[]");
                return;
            }
            b.append("[\n");
            for (int k = 0; k < l.size(); k++) {
                b.append(in).append("  ");
                pretty(b, l.get(k), in + "  ");
                b.append(k + 1 < l.size() ? ",\n" : "\n");
            }
            b.append(in).append(']');
        } else if (v instanceof String) {
            str(b, (String) v);
        } else if (v instanceof Double) {
            double d = (Double) v;
            b.append(d == Math.rint(d) && Math.abs(d) < 1e15 ? String.format(java.util.Locale.ROOT, "%.1f", d) : String.valueOf(d));
        } else {
            b.append(v);
        }
    }

    private static void str(StringBuilder b, String s) {
        b.append('"');
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"': b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) {
                        b.append(String.format("\\u%04x", (int) c));
                    } else {
                        b.append(c);
                    }
            }
        }
        b.append('"');
    }

    /** A sample as a PHP array literal ({@code ['id' => 1, 'lines' => [['qty' => 2]]]}), indented from {@code in}. */
    @SuppressWarnings("unchecked")
    public static String php(Object v, String in, String unit) {
        if (v instanceof Map) {
            Map<String, Object> m = (Map<String, Object>) v;
            if (m.isEmpty()) {
                return "[]";
            }
            StringBuilder b = new StringBuilder("[\n");
            for (Map.Entry<String, Object> e : m.entrySet()) {
                b.append(in).append(unit).append(phpString(e.getKey())).append(" => ").append(php(e.getValue(), in + unit, unit))
                        .append(",\n");
            }
            return b.append(in).append(']').toString();
        }
        if (v instanceof List) {
            List<Object> l = (List<Object>) v;
            if (l.isEmpty()) {
                return "[]";
            }
            StringBuilder b = new StringBuilder("[\n");
            for (Object o : l) {
                b.append(in).append(unit).append(php(o, in + unit, unit)).append(",\n");
            }
            return b.append(in).append(']').toString();
        }
        if (v == null) {
            return "null";
        }
        if (v instanceof String) {
            return phpString((String) v);
        }
        if (v instanceof Double) {
            double d = (Double) v;
            return d == Math.rint(d) && Math.abs(d) < 1e15 ? String.format(java.util.Locale.ROOT, "%.1f", d) : String.valueOf(d);
        }
        return String.valueOf(v);
    }

    public static String phpString(String s) {
        return "'" + s.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }

    // ---------------------------------------------------------------- reading

    /** A JSON reader that keeps whole numbers (Long) and decimals (Double) apart and says where a mistake is. */
    private static final class Reader {
        final String s;
        int i;

        Reader(String s) {
            this.s = s;
        }

        IllegalArgumentException err(String what) {
            int line = 1;
            int col = 1;
            for (int k = 0; k < i && k < s.length(); k++) {
                if (s.charAt(k) == '\n') {
                    line++;
                    col = 1;
                } else {
                    col++;
                }
            }
            return new IllegalArgumentException("JSON: " + what + " at line " + line + ", column " + col);
        }

        void ws() {
            while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
                i++;
            }
        }

        Object value() {
            if (i >= s.length()) {
                throw err("a value is missing");
            }
            char c = s.charAt(i);
            switch (c) {
                case '{':
                    return object();
                case '[':
                    return array();
                case '"':
                    return string();
                case 't':
                    return word("true", Boolean.TRUE);
                case 'f':
                    return word("false", Boolean.FALSE);
                case 'n':
                    return word("null", null);
                default:
                    if (c == '-' || Character.isDigit(c)) {
                        return number();
                    }
                    throw err("unexpected '" + c + "'");
            }
        }

        Object word(String w, Object v) {
            if (!s.startsWith(w, i)) {
                throw err("unexpected word");
            }
            i += w.length();
            return v;
        }

        Map<String, Object> object() {
            Map<String, Object> m = new LinkedHashMap<>();
            i++;
            ws();
            if (i < s.length() && s.charAt(i) == '}') {
                i++;
                return m;
            }
            while (true) {
                ws();
                if (i >= s.length() || s.charAt(i) != '"') {
                    throw err("a field name in quotes is expected");
                }
                String k = string();
                ws();
                if (i >= s.length() || s.charAt(i) != ':') {
                    throw err("':' is expected after \"" + k + "\"");
                }
                i++;
                ws();
                m.put(k, value());
                ws();
                if (i < s.length() && s.charAt(i) == ',') {
                    i++;
                    continue;
                }
                if (i < s.length() && s.charAt(i) == '}') {
                    i++;
                    return m;
                }
                throw err("',' or '}' is expected");
            }
        }

        List<Object> array() {
            List<Object> l = new ArrayList<>();
            i++;
            ws();
            if (i < s.length() && s.charAt(i) == ']') {
                i++;
                return l;
            }
            while (true) {
                ws();
                l.add(value());
                ws();
                if (i < s.length() && s.charAt(i) == ',') {
                    i++;
                    continue;
                }
                if (i < s.length() && s.charAt(i) == ']') {
                    i++;
                    return l;
                }
                throw err("',' or ']' is expected");
            }
        }

        String string() {
            StringBuilder b = new StringBuilder();
            i++;
            while (i < s.length()) {
                char c = s.charAt(i++);
                if (c == '"') {
                    return b.toString();
                }
                if (c == '\\' && i < s.length()) {
                    char e = s.charAt(i++);
                    switch (e) {
                        case 'n': b.append('\n'); break;
                        case 't': b.append('\t'); break;
                        case 'r': b.append('\r'); break;
                        case 'b': b.append('\b'); break;
                        case 'f': b.append('\f'); break;
                        case 'u':
                            if (i + 4 > s.length()) {
                                throw err("a \\u escape is cut");
                            }
                            b.append((char) Integer.parseInt(s.substring(i, i + 4), 16));
                            i += 4;
                            break;
                        default: b.append(e);
                    }
                } else {
                    b.append(c);
                }
            }
            throw err("a string is not closed");
        }

        Object number() {
            int start = i;
            if (s.charAt(i) == '-') {
                i++;
            }
            boolean dec = false;
            while (i < s.length()) {
                char c = s.charAt(i);
                if (Character.isDigit(c)) {
                    i++;
                } else if (c == '.' || c == 'e' || c == 'E' || (c == '+' || c == '-') && (s.charAt(i - 1) == 'e'
                        || s.charAt(i - 1) == 'E')) {
                    dec = true;
                    i++;
                } else {
                    break;
                }
            }
            String t = s.substring(start, i);
            try {
                if (!dec) {
                    return Long.valueOf(t);
                }
                return Double.valueOf(t);
            } catch (NumberFormatException ex) {
                if (!dec) {
                    return Double.valueOf(t); // too big for a long
                }
                throw err("a number is not valid");
            }
        }
    }
}
