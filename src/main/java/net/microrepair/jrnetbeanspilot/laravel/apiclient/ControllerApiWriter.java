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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.rad.PhpSource;

/**
 * 0.14.0: one endpoint of an API as a function of a controller: in a NEW controller, or added to a controller that is
 * already there (its other code is not touched; missing {@code use} lines are added, a short name that would clash
 * is written in full). The function calls the API's client (made by {@link ApiClientGenerator}) and answers its
 * JSON; with a linked model a second function saves the answer as rows. Each function carries
 * {@code @jrpilot-api Name.endpoint} in its doc comment, so running it again replaces only that function, and the
 * "API functions" window finds it. Routes are one line each, marked the same way, in routes/web.php or routes/api.php.
 */
public final class ControllerApiWriter {

    /** Where the function goes. */
    public static final class Target {
        /** The controller under app/Http/Controllers, without .php: InvoicesController or Api/InvoicesController. */
        public String controller = "";
        /** Add the routes (web or api); none = only the functions. */
        public String routeFile = "web";
        /** The route's URI for the function (with the endpoint's {params}); "" = /api-name/endpoint-path. */
        public String url = "";
        public String middleware = "";
        /** Also a function that saves the answer into the linked model (when the endpoint has one). */
        public boolean save = true;
    }

    private final LaravelProfile p;
    private final ApiSpec s;
    private final ApiSpec.Endpoint e;
    private final Target t;
    private final ApiClientGenerator g;
    public final List<String> notes = new ArrayList<>();
    /** What the routes call, for the summary: "GET /billing/invoices -> InvoicesController@listInvoices". */
    public final List<String> made = new ArrayList<>();

    public ControllerApiWriter(LaravelProfile p, ApiSpec s, String endpoint, Target t) {
        this.p = p;
        this.s = s;
        this.t = t;
        ApiSpec.Endpoint found = null;
        for (ApiSpec.Endpoint x : s.endpoints) {
            if (x.name.equals(endpoint)) {
                found = x;
            }
        }
        if (found == null) {
            throw new IllegalArgumentException("The " + s.name + " API has no endpoint " + endpoint);
        }
        this.e = found;
        this.g = new ApiClientGenerator(p, s);
    }

    /** The tag of a function: Billing.listInvoices (and "Billing.listInvoices save"). */
    public static String tag(ApiSpec s, ApiSpec.Endpoint e, boolean save) {
        return s.name + "." + e.name + (save ? " save" : "");
    }

    /** The changes to review: the client layer, the controller and the routes. */
    public List<Change> generate() {
        if (!t.controller.matches("(?:[A-Z]\\w*/)*[A-Z]\\w*")) {
            throw new IllegalArgumentException("The controller must be a class name such as InvoicesController (or Api/InvoicesController)");
        }
        List<Change> out = new ArrayList<>(g.generate());
        notes.addAll(g.notes);
        ApiSpec.Mapping save = saveMapping();
        String rel = "app/Http/Controllers/" + t.controller + ".php";
        String before = g.raw(rel);
        String text = before.isEmpty() ? newController() : before;
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        text = text.replace("\r\n", "\n");
        Names names = new Names(text);
        text = putFunction(text, tag(s, e, false), e.name, function(names), names);
        if (save != null) {
            text = putFunction(text, tag(s, e, true), saveName(), saveFunction(names, save), names);
        }
        text = names.addUses(text);
        if (nl.equals("\r\n")) {
            text = text.replace("\n", "\r\n");
        }
        if (before.isEmpty()) {
            out.add(Change.create(rel, text, "A new controller with the function that calls " + e.method + " " + e.path));
        } else if (!before.equals(text)) {
            out.add(Change.edit(rel, before, text, "The function that calls " + e.method + " " + e.path + " (the rest of the controller is kept)"));
        }
        if (!t.routeFile.equals("none")) {
            routes(out, save != null);
        }
        return out;
    }

    /** The function that saves the answer. */
    public String saveName() {
        return "save" + e.studly();
    }

    private ApiSpec.Mapping saveMapping() {
        if (!t.save || e.hasBody() || !g.recordOf.containsKey(e.name)) {
            return null;
        }
        for (ApiSpec.Mapping m : e.mappings) {
            if (!m.model.isEmpty() && m.receives()) {
                return m;
            }
        }
        return null;
    }

    // ---------------------------------------------------------------- the controller

    private String namespace() {
        int slash = t.controller.lastIndexOf('/');
        return "App\\Http\\Controllers" + (slash < 0 ? "" : "\\" + t.controller.substring(0, slash).replace('/', '\\'));
    }

    private String shortName() {
        return t.controller.substring(t.controller.lastIndexOf('/') + 1);
    }

    private String newController() {
        String ns = namespace();
        StringBuilder b = new StringBuilder("<?php\n\nnamespace ").append(ns).append(";\n\n");
        if (!ns.equals("App\\Http\\Controllers")) {
            b.append("use App\\Http\\Controllers\\Controller;\n\n");
        }
        b.append("class ").append(shortName()).append(" extends Controller\n{\n}\n");
        return b.toString();
    }

    /** Short names for the classes the functions use; the use lines that are missing. */
    static final class Names {
        private final Map<String, String> imported;
        private final String self;
        private final String namespace;
        final Map<String, String> add = new LinkedHashMap<>();

        Names(String php) {
            imported = PhpSource.uses(php);
            self = PhpSource.className(php);
            namespace = PhpSource.namespace(php);
        }

        /** The name to write for a class: its short name (a use line is added) or \Full\Name when that clashes. */
        String of(String full) {
            for (Map.Entry<String, String> u : imported.entrySet()) {
                if (u.getValue().equalsIgnoreCase(full)) {
                    return u.getKey();
                }
            }
            String shortName = full.substring(full.lastIndexOf('\\') + 1);
            String already = add.get(shortName);
            if (already != null) {
                return already.equals(full) ? shortName : "\\" + full;
            }
            if (imported.containsKey(shortName) || shortName.equalsIgnoreCase(self)) {
                return "\\" + full;
            }
            if (full.equals(namespace + "\\" + shortName)) {
                return shortName;
            }
            add.put(shortName, full);
            return shortName;
        }

        /** The text with the new use lines after the last one (or after the namespace line). */
        String addUses(String php) {
            if (add.isEmpty()) {
                return php;
            }
            StringBuilder lines = new StringBuilder();
            List<String> sorted = new ArrayList<>(add.values());
            sorted.sort(String::compareToIgnoreCase);
            for (String full : sorted) {
                lines.append("use ").append(full).append(";\n");
            }
            String code = PhpSource.code(php);
            int classAt = classStart(code);
            Matcher m = Pattern.compile("(?m)^use\\s+[\\w\\\\]+(?:\\s+as\\s+\\w+)?\\s*;[ \\t]*\\n").matcher(code);
            int after = -1;
            while (m.find() && (classAt < 0 || m.start() < classAt)) {
                after = m.end();
            }
            if (after >= 0) {
                return php.substring(0, after) + lines + php.substring(after);
            }
            Matcher ns = Pattern.compile("(?m)^namespace\\s+[\\w\\\\]+\\s*;[ \\t]*\\n").matcher(code);
            if (ns.find()) {
                return php.substring(0, ns.end()) + "\n" + lines + php.substring(ns.end());
            }
            int open = php.indexOf("<?php");
            int at = open < 0 ? 0 : php.indexOf('\n', open) + 1;
            return php.substring(0, at) + "\n" + lines + php.substring(at);
        }
    }

    private static int classStart(String code) {
        Matcher c = Pattern.compile("(?m)^\\s*(?:final\\s+|abstract\\s+|readonly\\s+)*class\\s+\\w+").matcher(code);
        return c.find() ? c.start() : -1;
    }

    /** Adds the function before the class's last '}', or replaces the function that has the same tag. */
    static String putFunction(String php, String tag, String name, String function, Names names) {
        String fn = function.replaceAll("\\s+$", "");
        Segment old = Segment.tagged(php, tag);
        if (old != null) {
            return php.substring(0, old.start) + fn + php.substring(old.end);
        }
        if (PhpSource.method(PhpSource.methods(php), name) != null) {
            throw new IllegalArgumentException("The controller already has a function " + name + "() that JR Pilot did not make: "
                    + "choose another function name");
        }
        String code = PhpSource.code(php);
        int cls = classStart(code);
        if (cls < 0) {
            throw new IllegalArgumentException("No class found in the controller");
        }
        int open = code.indexOf('{', cls);
        int close = open < 0 ? -1 : PhpSource.matching(code, open);
        if (close < 0) {
            throw new IllegalArgumentException("The controller's class has no closing brace");
        }
        int end = close;
        while (end > open + 1 && Character.isWhitespace(php.charAt(end - 1))) {
            end--;
        }
        boolean empty = php.substring(open + 1, end).isBlank();
        return php.substring(0, empty ? open + 1 : end) + (empty ? "\n" : "\n\n") + fn + "\n" + php.substring(close);
    }

    /** Where a tagged function is in a file: from its doc comment's line to its closing brace. */
    public static final class Segment {
        public final int start;
        public final int end;
        public final String name;

        Segment(int start, int end, String name) {
            this.start = start;
            this.end = end;
            this.name = name;
        }

        /** The function whose doc comment has {@code @jrpilot-api tag} (exactly), or null. */
        public static Segment tagged(String php, String tag) {
            Matcher m = Pattern.compile("@jrpilot-api[ \\t]+" + Pattern.quote(tag) + "[ \\t]*(?=\\r?\\n|\\*/)").matcher(php);
            while (m.find()) {
                int docStart = php.lastIndexOf("/**", m.start());
                int docEnd = php.indexOf("*/", m.end());
                if (docStart < 0 || docEnd < 0) {
                    continue;
                }
                for (PhpSource.Method f : PhpSource.methods(php)) {
                    if (f.start > docEnd && php.substring(docEnd + 2, f.start).isBlank()) {
                        int lineStart = php.lastIndexOf('\n', docStart) + 1;
                        return new Segment(lineStart, f.bodyEnd + 1, f.name);
                    }
                }
            }
            return null;
        }
    }

    private String errorReturn(Names n) {
        return "            return response()->json(['message' => $e->getMessage(), 'errors' => $e->errors()],\n"
                + "                $e->status && $e->status >= 400 ? $e->status : 502);\n";
    }

    private String signature(Names n, String first) {
        List<String> a = new ArrayList<>();
        a.add(n.of("Illuminate\\Http\\Request") + " $request");
        a.add(first);
        for (String pp : e.pathParams()) {
            a.add("$" + Inflector.camel(pp));
        }
        return String.join(", ", a);
    }

    private String query() {
        List<String> q = e.queryParams();
        if (q.isEmpty()) {
            return "";
        }
        List<String> quoted = new ArrayList<>();
        for (String k : q) {
            quoted.add(JsonShape.phpString(k));
        }
        return "        $query = array_filter($request->only([" + String.join(", ", quoted)
                + "]), fn ($value) => $value !== null && $value !== '');\n";
    }

    private List<String> callArgs(Names n, boolean save) {
        List<String> a = new ArrayList<>();
        for (String pp : e.pathParams()) {
            a.add("$" + Inflector.camel(pp));
        }
        if (e.hasBody() && !save) {
            String pl = g.payloadOf.get(e.name);
            a.add(pl != null ? n.of(s.namespace() + "\\Data\\" + pl) + "::fromArray($data)" : "$data");
        }
        a.add(e.queryParams().isEmpty() ? "[]" : "$query");
        return a;
    }

    String function(Names n) {
        String client = n.of(s.namespace() + "\\" + s.clientClass());
        String ex = n.of(s.namespace() + "\\" + s.exceptionClass());
        StringBuilder b = new StringBuilder();
        b.append("    /**\n     * ").append(e.method).append(" ").append(e.path).append(" on the ").append(s.name)
                .append(" API: answers its JSON.\n     *\n     * @jrpilot-api ").append(tag(s, e, false)).append("\n     */\n");
        b.append("    public function ").append(e.name).append("(").append(signature(n, client + " $client")).append(")\n    {\n");
        if (e.hasBody()) {
            Map<String, List<String>> rules = g.rules(e);
            b.append("        $data = $request->validate([\n");
            for (Map.Entry<String, List<String>> r : rules.entrySet()) {
                if (e.pathParams().contains(r.getKey())) {
                    continue;
                }
                List<String> q = new ArrayList<>();
                for (String rule : r.getValue()) {
                    q.add(JsonShape.phpString(rule));
                }
                b.append("            ").append(JsonShape.phpString(r.getKey())).append(" => [").append(String.join(", ", q)).append("],\n");
            }
            b.append("        ]);\n");
        }
        b.append(query());
        b.append(e.hasBody() || !e.queryParams().isEmpty() ? "\n" : "").append("        try {\n            $result = $client->").append(e.name).append("(").append(String.join(", ", callArgs(n, false)))
                .append(");\n        } catch (").append(ex).append(" $e) {\n").append(errorReturn(n)).append("        }\n\n");
        String rec = g.recordOf.get(e.name);
        String answer = rec == null ? "$result" : e.returnsList() ? "array_map(fn ($row) => $row->toArray(), $result)" : "$result->toArray()";
        b.append("        return response()->json(").append(answer).append(");\n    }\n");
        return b.toString();
    }

    String saveFunction(Names n, ApiSpec.Mapping m) {
        String sync = n.of(s.namespace() + "\\" + s.syncClass());
        String ex = n.of(s.namespace() + "\\" + s.exceptionClass());
        StringBuilder b = new StringBuilder();
        b.append("    /**\n     * Saves what ").append(e.method).append(" ").append(e.path).append(" gives as ").append(m.model)
                .append(" rows").append(m.modelKey.isEmpty() ? "" : " (found again by " + m.modelKey + ")").append(".\n     *\n     * @jrpilot-api ")
                .append(tag(s, e, true)).append("\n     */\n");
        b.append("    public function ").append(saveName()).append("(").append(signature(n, sync + " $sync")).append(")\n    {\n");
        b.append(query());
        b.append(e.queryParams().isEmpty() ? "" : "\n").append("        try {\n            $saved = $sync->").append(ApiClientGenerator.saveMethod(e, m)).append("(")
                .append(String.join(", ", callArgs(n, true))).append(");\n        } catch (").append(ex).append(" $e) {\n").append(errorReturn(n))
                .append("        }\n\n");
        if (e.returnsList()) {
            b.append("        return response()->json(['saved' => $saved]);\n    }\n");
        } else {
            b.append("        return response()->json(['saved' => 1, 'id' => $saved->getKey()]);\n    }\n");
        }
        return b.toString();
    }

    // ---------------------------------------------------------------- routes

    /** The route's URI: the one typed, or /api-name/endpoint-path; the endpoint's {params} as the function's names. */
    public String url() {
        String u = t.url == null || t.url.isBlank() ? "/" + s.slug() + e.path : t.url.strip();
        if (!u.startsWith("/")) {
            u = "/" + u;
        }
        for (String pp : e.pathParams()) {
            u = u.replaceAll("\\{" + Pattern.quote(pp) + "(\\??)\\}", "{" + Inflector.camel(pp) + "$1}");
        }
        return u.replaceAll("/+$", "").isEmpty() ? "/" : u.replaceAll("/+$", "");
    }

    private void routes(List<Change> out, boolean save) {
        String file = t.routeFile.equals("api") ? "routes/api.php" : "routes/web.php";
        if (t.routeFile.equals("api") && !p.exists(file)) {
            notes.add("routes/api.php is not there (php artisan install:api makes it): the routes went to routes/web.php.");
            file = "routes/web.php";
        }
        String before = g.raw(file);
        String text = before.isEmpty() ? "<?php\n\nuse Illuminate\\Support\\Facades\\Route;\n" : before;
        String nl = text.contains("\r\n") ? "\r\n" : "\n";
        text = text.replace("\r\n", "\n");
        String fq = "\\" + namespace() + "\\" + shortName();
        String verb = e.method.toLowerCase(java.util.Locale.ROOT);
        String name = s.slug() + "." + e.slug();
        text = routeLine(text, tag(s, e, false), "Route::" + verb + "('" + url() + "', [" + fq + "::class, '" + e.name + "'])->name('"
                + name + "')" + middleware());
        made.add(e.method + " " + (file.endsWith("api.php") ? "/api" : "") + url() + "  ->  " + shortName() + "@" + e.name);
        if (save) {
            String su = (url().equals("/") ? "" : url()) + "/save";
            text = routeLine(text, tag(s, e, true), "Route::post('" + su + "', [" + fq + "::class, '" + saveName() + "'])->name('" + name
                    + ".save')" + middleware());
            made.add("POST " + (file.endsWith("api.php") ? "/api" : "") + su + "  ->  " + shortName() + "@" + saveName());
            if (file.endsWith("web.php")) {
                notes.add("The save route is a POST in routes/web.php: it needs the CSRF token (call it from a form or with the token)"
                        + ", or put it in routes/api.php.");
            }
        }
        if (nl.equals("\r\n")) {
            text = text.replace("\n", "\r\n");
        }
        if (before.isEmpty()) {
            out.add(Change.create(file, text, "The routes of the API functions"));
        } else if (!before.equals(text)) {
            out.add(Change.edit(file, before, text, "The routes of the API functions (one line each, marked @jrpilot-api)"));
        }
    }

    private String middleware() {
        String m = t.middleware == null ? "" : t.middleware.strip();
        if (m.isEmpty()) {
            return "";
        }
        List<String> q = new ArrayList<>();
        for (String part : m.split("\\s*,\\s*")) {
            if (!part.isEmpty()) {
                q.add(JsonShape.phpString(part));
            }
        }
        return "->middleware(" + (q.size() == 1 ? q.get(0) : "[" + String.join(", ", q) + "]") + ")";
    }

    /** Replaces the route line that has the tag, or adds it at the end. */
    static String routeLine(String text, String tag, String route) {
        String line = route + "; // @jrpilot-api " + tag;
        Matcher m = Pattern.compile("(?m)^.*// @jrpilot-api " + Pattern.quote(tag) + "[ \\t]*$").matcher(text);
        if (m.find()) {
            return text.substring(0, m.start()) + line + text.substring(m.end());
        }
        String base = text.endsWith("\n") ? text : text + "\n";
        String trimmed = base.replaceAll("\\s+$", "");
        String lastLine = trimmed.substring(trimmed.lastIndexOf('\n') + 1);
        // routes made here stay together; the first one gets a blank line before it
        return base + (base.endsWith("\n\n") || lastLine.contains("// @jrpilot-api ") ? "" : "\n") + line + "\n";
    }
}
