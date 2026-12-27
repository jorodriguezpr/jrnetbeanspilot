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
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.microrepair.jrnetbeanspilot.laravel.Json;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;

/**
 * 0.13.0: an external (or internal network) API as the developer describes it: where it is, how it signs in, its
 * endpoints with sample JSON, and which models send or receive the data. Kept in the project as
 * {@code .jrpilot/api/NAME.json} without any secret, so the wizard can open it again to add endpoints.
 */
public final class ApiSpec {

    /** How the application signs in to the API. */
    public static final class Auth {
        /** none, bearer, basic, header, query, oauth2 */
        public String type = "none";
        /** The header of an API key (X-API-Key) or the query parameter (api_key). */
        public String keyName = "";
        /** OAuth2 client credentials: the token URL and the scope. */
        public String tokenUrl = "";
        public String scope = "";
        /** Secrets typed in the wizard: they go to .env only, never to the spec file. */
        public transient String token = "";
        public transient String user = "";
        public transient String password = "";
        public transient String clientId = "";
        public transient String clientSecret = "";
    }

    /** Which model sends or receives the data of an endpoint, and how fields match columns. */
    public static final class Mapping {
        public String model = "";
        /** send (a record goes to the API), receive (what comes back is saved), both */
        public String direction = "receive";
        /** For saving: the API field and the model column that find the record again (updateOrCreate). */
        public String apiKey = "";
        public String modelKey = "";
        /** API field path (on the record: id, customer.name) -> model column. */
        public final Map<String, String> fields = new LinkedHashMap<>();

        public boolean sends() {
            return direction.equals("send") || direction.equals("both");
        }

        public boolean receives() {
            return direction.equals("receive") || direction.equals("both");
        }
    }

    /** One endpoint. */
    public static final class Endpoint {
        /** camelCase method name: listInvoices, createInvoice. */
        public String name = "";
        public String method = "GET";
        /** The path after the base URL, with {params}: /invoices/{id}. */
        public String path = "";
        /** Sample query: status=open&page=1. */
        public String query = "";
        public String requestSample = "";
        public String responseSample = "";
        /** Where the records are in the answer ("" = the answer itself, "data", ...); null = not a list. */
        public String listPath = null;
        public final List<Mapping> mappings = new ArrayList<>();

        public boolean hasBody() {
            return method.equals("POST") || method.equals("PUT") || method.equals("PATCH");
        }

        /** The {params} of the path, in order. */
        public List<String> pathParams() {
            List<String> out = new ArrayList<>();
            Matcher m = Pattern.compile("\\{(\\w+)\\??\\}").matcher(path);
            while (m.find()) {
                out.add(m.group(1));
            }
            return out;
        }

        /** The sample query's parameter names, in order. */
        public List<String> queryParams() {
            List<String> out = new ArrayList<>();
            for (String part : query.replaceFirst("^\\?", "").split("&")) {
                String k = part.replaceFirst("=.*$", "").strip();
                if (k.matches("[\\w.\\[\\]-]+") && !out.contains(k)) {
                    out.add(k);
                }
            }
            return out;
        }

        /** The sample query's values, by name. */
        public Map<String, String> queryValues() {
            Map<String, String> out = new LinkedHashMap<>();
            for (String part : query.replaceFirst("^\\?", "").split("&")) {
                int eq = part.indexOf('=');
                String k = (eq < 0 ? part : part.substring(0, eq)).strip();
                if (!k.isEmpty()) {
                    out.put(k, eq < 0 ? "" : java.net.URLDecoder.decode(part.substring(eq + 1), java.nio.charset.StandardCharsets.UTF_8));
                }
            }
            return out;
        }

        /** kebab-case for URLs and view names: list-invoices. */
        public String slug() {
            return Inflector.kebab(name);
        }

        /** StudlyCase: ListInvoices. */
        public String studly() {
            return name.isEmpty() ? "" : Character.toUpperCase(name.charAt(0)) + name.substring(1);
        }

        public JsonShape.Node request() {
            return JsonShape.of(requestSample);
        }

        public JsonShape.Node response() {
            return JsonShape.of(responseSample);
        }

        /** The shape of one record of the answer: the list's item, or the object at the list path, or the answer. */
        public JsonShape.Node record() {
            JsonShape.Node r = response();
            if (r == null) {
                return null;
            }
            String lp = listPath == null ? null : listPath;
            if (lp != null) {
                JsonShape.Node list = lp.isEmpty() ? r : JsonShape.at(r, lp);
                return list == null ? null : list.item;
            }
            return r;
        }

        /** The answer is a list of records. */
        public boolean returnsList() {
            return listPath != null && record() != null;
        }

        /** The name of a record of this endpoint: from the last fixed part of the path (invoices -> Invoice). */
        public String resource() {
            String last = "";
            for (String part : path.split("/")) {
                if (!part.isBlank() && !part.startsWith("{") && part.matches("[A-Za-z][\\w-]*")) {
                    last = part;
                }
            }
            if (last.isEmpty()) {
                last = name.replaceFirst("^(get|list|fetch|find|show|create|store|send|post|add|update|put|patch|save|delete|remove)",
                        "");
            }
            String s = Inflector.studly(Inflector.singular(Inflector.snake(last.replace('-', '_'))));
            return s.isEmpty() ? "Record" : s;
        }
    }

    /** StudlyCase name: Billing. */
    public String name = "";
    public String baseUrl = "";
    /** On the company network (true) or on the internet. */
    public boolean internal;
    /** Accept certificates that are not public (self-signed, company CA). */
    public boolean allowSelfSigned;
    public String proxy = "";
    public int timeout = 15;
    public int retries = 2;
    public final Auth auth = new Auth();
    /** Headers sent with every call (no secrets): Accept-Language: es. */
    public final Map<String, String> headers = new LinkedHashMap<>();
    public final List<Endpoint> endpoints = new ArrayList<>();
    /** What to make. */
    public boolean pages = true;
    public boolean sync = true;
    public boolean tests = true;
    public boolean requiredFromSample = true;
    public String routePrefix = "";
    public String middleware = "auth";

    // ---------------------------------------------------------------- names

    /** "billing api" -> Billing; "Pay-Gate" -> PayGate. */
    public static String studly(String s) {
        String t = s == null ? "" : s.replaceAll("(?i)\\bapi\\b", " ").replaceAll("[^A-Za-z0-9]+", " ").strip();
        StringBuilder b = new StringBuilder();
        for (String w : t.split("\\s+")) {
            if (!w.isEmpty()) {
                b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
            }
        }
        String out = b.toString();
        return out.isEmpty() || Character.isDigit(out.charAt(0)) ? "External" + out : out;
    }

    /** billing; pay_gate (config key). */
    public String configKey() {
        return Inflector.snake(name);
    }

    /** BILLING_API (.env prefix). */
    public String envPrefix() {
        return configKey().toUpperCase(Locale.ROOT) + "_API";
    }

    /** billing-api (URLs and views). */
    public String slug() {
        return routePrefix.isBlank() ? Inflector.kebab(name) + "-api" : routePrefix.replaceAll("^/+|/+$", "");
    }

    /** App\Services\BillingApi */
    public String namespace() {
        return "App\\Services\\" + name + "Api";
    }

    public String folder() {
        return "app/Services/" + name + "Api";
    }

    public String clientClass() {
        return name + "Client";
    }

    public String exceptionClass() {
        return name + "ApiException";
    }

    public String syncClass() {
        return name + "Sync";
    }

    public String controllerClass() {
        return name + "ApiController";
    }

    /** The camelCase name an endpoint gets from its method and path: GET /invoices -> listInvoices. */
    public static String suggestName(String method, String path) {
        List<String> fixed = new ArrayList<>();
        boolean param = false;
        for (String part : path.replaceFirst("[?#].*$", "").split("/")) {
            if (part.isBlank()) {
                continue;
            }
            if (part.startsWith("{") || part.matches("\\d+") || part.matches("(?i)[0-9a-f-]{32,36}")) {
                param = true;
            } else if (part.matches("[A-Za-z][\\w-]*") && !part.matches("(?i)v\\d+|api")) {
                fixed.add(part);
                param = false;
            }
        }
        String res = fixed.isEmpty() ? "record" : fixed.get(fixed.size() - 1).replace('-', '_');
        String one = Inflector.studly(Inflector.singular(Inflector.snake(res)));
        String many = Inflector.studly(Inflector.plural(Inflector.snake(Inflector.singular(Inflector.snake(res)))));
        String m = method.toUpperCase(Locale.ROOT);
        String verb = m.equals("GET") ? (param ? "get" + one : "list" + many) : m.equals("POST") ? "create" + one
                : m.equals("DELETE") ? "delete" + one : "update" + one;
        return verb;
    }

    // ---------------------------------------------------------------- the spec file

    public static String file(String name) {
        return ".jrpilot/api/" + Inflector.kebab(name) + ".json";
    }

    /** The spec as JSON (no secrets). */
    public String toJson() {
        List<Object> eps = new ArrayList<>();
        for (Endpoint e : endpoints) {
            List<Object> maps = new ArrayList<>();
            for (Mapping m : e.mappings) {
                maps.add(Json.obj("model", m.model, "direction", m.direction, "apiKey", m.apiKey, "modelKey", m.modelKey,
                        "fields", new LinkedHashMap<String, Object>(m.fields)));
            }
            Map<String, Object> o = Json.obj("name", e.name, "method", e.method, "path", e.path, "query", e.query,
                    "requestSample", e.requestSample, "responseSample", e.responseSample, "mappings", maps);
            o.put("listPath", e.listPath);
            eps.add(o);
        }
        Map<String, Object> a = Json.obj("type", auth.type, "keyName", auth.keyName, "tokenUrl", auth.tokenUrl, "scope", auth.scope);
        Map<String, Object> root = Json.obj("jrapi", 1, "name", name, "baseUrl", baseUrl, "internal", internal, "allowSelfSigned",
                allowSelfSigned, "proxy", proxy, "timeout", timeout, "retries", retries, "auth", a, "headers",
                new LinkedHashMap<String, Object>(headers), "endpoints", eps, "pages", pages, "sync", sync, "tests", tests,
                "requiredFromSample", requiredFromSample, "routePrefix", routePrefix, "middleware", middleware);
        return JsonShape.pretty(Json.write(root)) + "\n";
    }

    /** A spec read back from its file; null when the text is not one. */
    @SuppressWarnings("unchecked")
    public static ApiSpec fromJson(String text) {
        Map<String, Object> m = Json.parseObjectOrNull(text == null ? "" : text);
        if (m == null || !m.containsKey("jrapi")) {
            return null;
        }
        ApiSpec s = new ApiSpec();
        s.name = Json.str(m, "name", "");
        s.baseUrl = Json.str(m, "baseUrl", "");
        s.internal = Json.bool(m, "internal", false);
        s.allowSelfSigned = Json.bool(m, "allowSelfSigned", false);
        s.proxy = Json.str(m, "proxy", "");
        s.timeout = Json.num(m, "timeout", 15);
        s.retries = Json.num(m, "retries", 2);
        s.pages = Json.bool(m, "pages", true);
        s.sync = Json.bool(m, "sync", true);
        s.tests = Json.bool(m, "tests", true);
        s.requiredFromSample = Json.bool(m, "requiredFromSample", true);
        s.routePrefix = Json.str(m, "routePrefix", "");
        s.middleware = Json.str(m, "middleware", "auth");
        if (m.get("auth") instanceof Map) {
            Map<String, Object> a = (Map<String, Object>) m.get("auth");
            s.auth.type = Json.str(a, "type", "none");
            s.auth.keyName = Json.str(a, "keyName", "");
            s.auth.tokenUrl = Json.str(a, "tokenUrl", "");
            s.auth.scope = Json.str(a, "scope", "");
        }
        if (m.get("headers") instanceof Map) {
            for (Map.Entry<String, Object> h : ((Map<String, Object>) m.get("headers")).entrySet()) {
                s.headers.put(h.getKey(), String.valueOf(h.getValue()));
            }
        }
        if (m.get("endpoints") instanceof List) {
            for (Object o : (List<Object>) m.get("endpoints")) {
                if (!(o instanceof Map)) {
                    continue;
                }
                Map<String, Object> e = (Map<String, Object>) o;
                Endpoint ep = new Endpoint();
                ep.name = Json.str(e, "name", "");
                ep.method = Json.str(e, "method", "GET");
                ep.path = Json.str(e, "path", "");
                ep.query = Json.str(e, "query", "");
                ep.requestSample = Json.str(e, "requestSample", "");
                ep.responseSample = Json.str(e, "responseSample", "");
                ep.listPath = e.get("listPath") == null ? null : String.valueOf(e.get("listPath"));
                if (e.get("mappings") instanceof List) {
                    for (Object mo : (List<Object>) e.get("mappings")) {
                        Map<String, Object> mm = (Map<String, Object>) mo;
                        Mapping mp = new Mapping();
                        mp.model = Json.str(mm, "model", "");
                        mp.direction = Json.str(mm, "direction", "receive");
                        mp.apiKey = Json.str(mm, "apiKey", "");
                        mp.modelKey = Json.str(mm, "modelKey", "");
                        if (mm.get("fields") instanceof Map) {
                            for (Map.Entry<String, Object> f : ((Map<String, Object>) mm.get("fields")).entrySet()) {
                                mp.fields.put(f.getKey(), String.valueOf(f.getValue()));
                            }
                        }
                        ep.mappings.add(mp);
                    }
                }
                s.endpoints.add(ep);
            }
        }
        return s;
    }

    /**
     * The model columns for the API fields, matched by name (invoice_number = invoiceNumber = InvoiceNumber; an "id"
     * of the API goes to a column like external_id or api_id when the model has one).
     */
    public static Map<String, String> autoMap(List<String> apiFields, List<String> columns) {
        Map<String, String> out = new LinkedHashMap<>();
        Map<String, String> norm = new LinkedHashMap<>();
        for (String c : columns) {
            norm.put(c.replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT), c);
        }
        for (String f : apiFields) {
            String last = f.contains(".") ? f.substring(f.lastIndexOf('.') + 1) : f;
            String whole = f.replace(".", "_").replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
            String n = last.replaceAll("[^A-Za-z0-9]", "").toLowerCase(Locale.ROOT);
            String col = null;
            if (f.equals("id") || n.equals("id") && !f.contains(".")) {
                for (String k : new String[] {"externalid", "apiid", "remoteid", "extid", "sourceid", "referenceid"}) {
                    if (norm.containsKey(k)) {
                        col = norm.get(k);
                        break;
                    }
                }
            } else if (n.equals("id")) {
                col = norm.get(whole); // customer.id -> customer_id only
            } else {
                col = norm.get(whole);
                if (col == null) {
                    col = norm.get(n);
                }
            }
            // the model's own primary key is never filled from the API by a guess
            if (col != null && !col.equalsIgnoreCase("id") && !out.containsValue(col)) {
                out.put(f, col);
            }
        }
        return out;
    }
}
