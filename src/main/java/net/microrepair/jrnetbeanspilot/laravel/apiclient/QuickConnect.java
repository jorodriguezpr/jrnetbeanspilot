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

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;

/**
 * 0.14.0: "Quick connect to an API": the rules behind the one-screen dialog. A full URL is split into the API's base
 * URL, the endpoint's path and its query; names are suggested; and the live answer of the API is turned into a sample
 * that keeps only its SHAPE (every field and type, nulls and missing fields) with harmless values, so no real record
 * ends up in the project, in the saved spec or in the generated tests.
 */
public final class QuickConnect {

    private QuickConnect() {
    }

    /** A full URL in three parts. */
    public static final class Parts {
        public final String base;
        public final String path;
        public final String query;

        Parts(String base, String path, String query) {
            this.base = base;
            this.path = path;
            this.query = query;
        }
    }

    private static final Set<String> PREFIX = Set.of("api", "rest", "services", "service", "public", "external", "ws", "json");

    /**
     * https://h.test/api/v1/invoices?status=open -> base https://h.test/api/v1, path /invoices, query status=open.
     * Leading "api", "rest", version parts (v1, v2.1, 2024-01) stay in the base URL; the rest is the endpoint.
     */
    public static Parts split(String url) {
        String u = url == null ? "" : url.strip();
        if (!u.matches("(?i)https?://.+")) {
            throw new IllegalArgumentException("The URL must start with http:// or https://");
        }
        URI uri;
        try {
            uri = URI.create(u.replace(" ", "%20"));
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("That is not a valid URL: " + ex.getMessage());
        }
        if (uri.getHost() == null || uri.getHost().isEmpty()) {
            throw new IllegalArgumentException("The URL has no host name");
        }
        String origin = uri.getScheme().toLowerCase(Locale.ROOT) + "://" + uri.getRawAuthority().replaceFirst("^[^@]*@", "");
        String path = uri.getRawPath() == null ? "" : uri.getRawPath();
        String query = uri.getRawQuery() == null ? "" : uri.getRawQuery();
        List<String> parts = new ArrayList<>();
        for (String p : path.split("/")) {
            if (!p.isEmpty()) {
                parts.add(p);
            }
        }
        int keep = 0;
        while (keep < parts.size() - 1 && (PREFIX.contains(parts.get(keep).toLowerCase(Locale.ROOT))
                || parts.get(keep).matches("(?i)v\\d+(?:\\.\\d+)*|\\d{4}-\\d{2}(?:-\\d{2})?"))) {
            keep++;
        }
        StringBuilder base = new StringBuilder(origin);
        for (int k = 0; k < keep; k++) {
            base.append('/').append(parts.get(k));
        }
        StringBuilder rest = new StringBuilder();
        for (int k = keep; k < parts.size(); k++) {
            rest.append('/').append(parts.get(k));
        }
        return new Parts(base.toString(), rest.length() == 0 ? "/" : rest.toString(), query);
    }

    /** Numbers and uuids in a path become {params} (values kept): /invoices/42 -> /invoices/{id}, /customers/7/orders -> /customers/{customer}/orders. */
    public static String paramPath(String path, Map<String, String> values) {
        String[] parts = path.split("/", -1);
        int last = parts.length - 1;
        while (last > 0 && parts[last].isEmpty()) {
            last--;
        }
        List<String> out = new ArrayList<>();
        String prev = "";
        for (int k = 0; k < parts.length; k++) {
            String p = parts[k];
            boolean id = p.matches("\\d+") || p.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}");
            if (id) {
                // the last id of a path is the record itself ({id}); one in the middle is named by the part before it
                String name = k == last || prev.isEmpty() ? "id"
                        : Inflector.camel(Inflector.singular(Inflector.snake(prev.replace('-', '_'))));
                String unique = name;
                for (int n = 2; values.containsKey(unique); n++) {
                    unique = name + n;
                }
                values.put(unique, p);
                out.add("{" + unique + "}");
            } else {
                out.add(p);
                if (!p.isEmpty()) {
                    prev = p;
                }
            }
        }
        return String.join("/", out);
    }

    /** A name for the API from its host: api.billing-co.com -> BillingCo; 10.0.0.5:8080 -> Api. */
    public static String apiName(String baseUrl) {
        String host;
        try {
            host = URI.create(baseUrl).getHost();
        } catch (IllegalArgumentException ex) {
            host = null;
        }
        if (host == null || host.matches("[\\d.]+|\\[.*\\]") || host.equalsIgnoreCase("localhost")) {
            return "Api";
        }
        String[] labels = host.toLowerCase(Locale.ROOT).split("\\.");
        Set<String> skip = Set.of("api", "www", "rest", "app", "apps", "services", "service", "gateway", "gw", "dev", "test",
                "staging", "sandbox", "prod", "internal", "int", "local", "corp");
        int end = labels.length > 1 ? labels.length - 1 : labels.length;
        if (labels.length > 2 && labels[labels.length - 2].matches("co|com|org|net|gov|gob|edu") && labels[labels.length - 1].length() == 2) {
            end = labels.length - 2;
        }
        for (int k = 0; k < end; k++) {
            if (!skip.contains(labels[k]) && labels[k].matches("[a-z][a-z0-9-]*")) {
                String s = ApiSpec.studly(labels[k].replace('-', ' '));
                return s.isEmpty() ? "Api" : s;
            }
        }
        return "Api";
    }

    /** Adds the endpoint to the spec (an endpoint of the same name is replaced). */
    public static void putEndpoint(ApiSpec s, ApiSpec.Endpoint e) {
        for (int k = 0; k < s.endpoints.size(); k++) {
            if (s.endpoints.get(k).name.equals(e.name)) {
                s.endpoints.set(k, e);
                return;
            }
        }
        s.endpoints.add(e);
    }

    // ---------------------------------------------------------------- the shape of a live answer

    /**
     * The answer as a sample with harmless values: one record of each list (and a second one that has the fields
     * that can be null as null and leaves out the fields that some records do not have), so the shape, the types,
     * the date formats and the nullable / optional fields stay; no value of the real answer is kept.
     */
    public static String safeSample(String json) {
        JsonShape.Node n = JsonShape.of(json);
        if (n == null) {
            return "";
        }
        StringBuilder b = new StringBuilder();
        write(b, sample(n, false), "");
        return b.toString();
    }

    private static Object sample(JsonShape.Node n, boolean second) {
        switch (n.type) {
            case "object": {
                Map<String, Object> m = new LinkedHashMap<>();
                for (Map.Entry<String, JsonShape.Node> f : n.fields.entrySet()) {
                    JsonShape.Node c = f.getValue();
                    if (second && c.optional) {
                        continue;
                    }
                    m.put(f.getKey(), second && c.nullable ? null : sample(c, false));
                }
                return m;
            }
            case "array": {
                List<Object> l = new ArrayList<>();
                if (n.item != null) {
                    l.add(sample(n.item, false));
                    if (n.item.isObject() && varies(n.item)) {
                        l.add(sample(n.item, true));
                    }
                }
                return l;
            }
            case "integer":
                return n.nullable && n.example == null ? 1L : 123L;
            case "number":
                return 12.5d;
            case "boolean":
                return Boolean.TRUE;
            case "string":
                return text(n);
            default:
                return null;
        }
    }

    private static boolean varies(JsonShape.Node obj) {
        for (JsonShape.Node c : obj.fields.values()) {
            if (c.optional || c.nullable) {
                return true;
            }
        }
        return false;
    }

    private static String text(JsonShape.Node n) {
        switch (n.format) {
            case "date":
                return "2026-01-31";
            case "datetime":
                String ex = String.valueOf(n.example);
                return ex.contains("T") ? (ex.endsWith("Z") ? "2026-01-31T10:00:00Z" : "2026-01-31T10:00:00+00:00") : "2026-01-31 10:00:00";
            case "email":
                return "user@example.com";
            case "url":
                return "https://example.com/item";
            case "uuid":
                return "123e4567-e89b-12d3-a456-426614174000";
            default:
                // long texts stay long, so a text column is chosen for them
                return n.maxLength > 255 ? "Text. ".repeat(50) : "text";
        }
    }

    /** JSON with 2-space indentation. */
    static void write(StringBuilder b, Object v, String in) {
        if (v instanceof Map) {
            Map<?, ?> m = (Map<?, ?>) v;
            if (m.isEmpty()) {
                b.append("{}");
                return;
            }
            b.append("{\n");
            int k = 0;
            for (Map.Entry<?, ?> e : m.entrySet()) {
                b.append(in).append("  ");
                string(b, String.valueOf(e.getKey()));
                b.append(": ");
                write(b, e.getValue(), in + "  ");
                b.append(++k < m.size() ? ",\n" : "\n");
            }
            b.append(in).append('}');
        } else if (v instanceof List) {
            List<?> l = (List<?>) v;
            if (l.isEmpty()) {
                b.append("[]");
                return;
            }
            b.append("[\n");
            for (int k = 0; k < l.size(); k++) {
                b.append(in).append("  ");
                write(b, l.get(k), in + "  ");
                b.append(k + 1 < l.size() ? ",\n" : "\n");
            }
            b.append(in).append(']');
        } else if (v instanceof String) {
            string(b, (String) v);
        } else {
            b.append(v == null ? "null" : String.valueOf(v));
        }
    }

    private static void string(StringBuilder b, String s) {
        b.append('"');
        for (char c : s.toCharArray()) {
            switch (c) {
                case '"':
                    b.append("\\\"");
                    break;
                case '\\':
                    b.append("\\\\");
                    break;
                case '\n':
                    b.append("\\n");
                    break;
                case '\r':
                    b.append("\\r");
                    break;
                case '\t':
                    b.append("\\t");
                    break;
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

    /** The answer's headers as text lines, the ones that can hold secrets masked. */
    public static String headers(Map<String, List<String>> headers) {
        StringBuilder b = new StringBuilder();
        for (Map.Entry<String, List<String>> h : new java.util.TreeMap<>(headers).entrySet()) {
            if (h.getKey() == null || h.getKey().startsWith(":")) {
                continue;
            }
            boolean secret = h.getKey().toLowerCase(Locale.ROOT).matches("set-cookie|authorization|.*token.*|.*api-key.*");
            b.append(h.getKey()).append(": ").append(secret ? "***" : String.join(", ", h.getValue())).append('\n');
        }
        return b.toString();
    }
}
