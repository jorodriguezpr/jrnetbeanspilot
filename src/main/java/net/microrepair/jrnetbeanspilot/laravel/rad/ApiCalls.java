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
package net.microrepair.jrnetbeanspilot.laravel.rad;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 0.14.0: every function of the Laravel application that calls an API, read from the code (no AI): the functions
 * JR Pilot made ({@code @jrpilot-api} tag), the methods of the API clients it made, code that calls those clients,
 * and hand-written calls with the Http facade, Guzzle, cURL or file_get_contents on a URL. Each function has its
 * calls (method and target), its line and the routes that lead to it.
 */
public final class ApiCalls {

    /** One call inside a function. */
    public static final class Call {
        public final String verb;
        public final String target;
        public final int line;

        Call(String verb, String target, int line) {
            this.verb = verb;
            this.target = target;
            this.line = line;
        }

        public String label() {
            return (verb.isEmpty() ? "" : verb + " ") + target;
        }
    }

    /** A function that calls an API. */
    public static final class Function {
        /** Relative to the project, with / */
        public final String file;
        public final String className;
        public final String fullClass;
        public final String method;
        public final int line;
        /** jrpilot (made by JR Pilot), client (a method of an API client), uses-client, http, guzzle, curl */
        public final String kind;
        /** The @jrpilot-api tag (Billing.listInvoices), "" when none. */
        public final String tag;
        public final List<Call> calls = new ArrayList<>();
        public final List<String> routes = new ArrayList<>();

        Function(String file, String className, String fullClass, String method, int line, String kind, String tag) {
            this.file = file;
            this.className = className;
            this.fullClass = fullClass;
            this.method = method;
            this.line = line;
            this.kind = kind;
            this.tag = tag;
        }

        public String label() {
            return className + "@" + method;
        }

        /** The API name of a tag (Billing), "" when none. */
        public String api() {
            int dot = tag.indexOf('.');
            return dot < 0 ? "" : tag.substring(0, dot);
        }

        /** The endpoint of a tag (listInvoices), "" when none. */
        public String endpoint() {
            int dot = tag.indexOf('.');
            return dot < 0 ? "" : tag.substring(dot + 1).replaceFirst("\\s+save$", "");
        }

        public boolean saves() {
            return tag.endsWith(" save");
        }

        public String kindLabel() {
            switch (kind) {
                case "jrpilot":
                    return saves() ? "Made by JR Pilot (saves)" : "Made by JR Pilot";
                case "client":
                    return "API client";
                case "uses-client":
                    return "Uses an API client";
                case "http":
                    return "Http facade";
                case "guzzle":
                    return "Guzzle";
                case "curl":
                    return "cURL";
                default:
                    return kind;
            }
        }
    }

    private ApiCalls() {
    }

    private static final Pattern TAG = Pattern.compile("@jrpilot-api[ \\t]+([A-Za-z]\\w*\\.\\w+(?:[ \\t]+save)?)[ \\t]*(?=\\r?\\n|\\*/)");
    private static final Pattern HTTP = Pattern.compile("\\bHttp\\s*::\\s*(?:\\w+\\s*\\((?:[^()]|\\((?:[^()]|\\([^()]*\\))*\\))*\\)\\s*->\\s*)*"
            + "(get|post|put|patch|delete|head)\\s*\\(");
    private static final Pattern HTTP_SEND = Pattern.compile("\\bHttp\\s*::\\s*(?:\\w+\\s*\\((?:[^()]|\\([^()]*\\))*\\)\\s*->\\s*)*send\\s*\\(");
    private static final Pattern CLIENT_SEND = Pattern.compile("\\$this\\s*->\\s*send\\s*\\(\\s*['\"](GET|POST|PUT|PATCH|DELETE|HEAD)['\"]\\s*,");
    private static final Pattern GUZZLE = Pattern.compile("->\\s*(?:request|requestAsync)\\s*\\(\\s*['\"](GET|POST|PUT|PATCH|DELETE|HEAD)['\"]\\s*,");
    private static final Pattern CURL = Pattern.compile("\\bcurl_init\\s*\\(|CURLOPT_URL\\s*,");
    private static final Pattern FILE_URL = Pattern.compile("\\bfile_get_contents\\s*\\(\\s*(['\"]https?://[^'\"]*['\"])");
    private static final Pattern CALL = Pattern.compile("(\\$\\w+|\\$this\\s*->\\s*\\w+|app\\s*\\(\\s*[\\w\\\\]+::class\\s*\\))\\s*->\\s*(\\w+)\\s*\\(");

    /** Scans app/ of the project; {@code clients}: full class names of API clients made by JR Pilot. */
    public static List<Function> scan(Path root, Collection<String> clients) throws IOException {
        List<Function> out = new ArrayList<>();
        Path app = root.resolve("app");
        if (!Files.isDirectory(app)) {
            return out;
        }
        List<Path> files = new ArrayList<>();
        try (Stream<Path> s = Files.walk(app)) {
            s.filter(f -> f.toString().endsWith(".php") && Files.isRegularFile(f)).sorted().forEach(files::add);
        }
        RouteMap rm;
        try {
            rm = RouteMap.of(root);
        } catch (RuntimeException ex) {
            rm = null;
        }
        for (Path f : files) {
            String text;
            try {
                text = Files.readString(f, StandardCharsets.UTF_8);
            } catch (IOException | RuntimeException ex) {
                continue;
            }
            String rel = root.relativize(f).toString().replace('\\', '/');
            out.addAll(scanFile(rel, text, clients));
        }
        if (rm != null) {
            for (Function fn : out) {
                for (RouteMap.Route r : rm.routes) {
                    boolean cls = !r.controllerClass.isEmpty() ? r.controllerClass.equalsIgnoreCase(fn.fullClass) : r.controller.equals(fn.className);
                    if (cls && r.method.equalsIgnoreCase(fn.method)) {
                        fn.routes.add(r.label());
                    }
                }
            }
        }
        return out;
    }

    /** The functions of one file that call an API. */
    public static List<Function> scanFile(String rel, String text, Collection<String> clients) {
        List<Function> out = new ArrayList<>();
        if (!text.contains("Http") && !text.contains("request(") && !text.contains("curl_") && !text.contains("file_get_contents")
                && !text.contains("->send(") && !text.contains("@jrpilot-api") && !mentionsClient(text, clients)) {
            return out;
        }
        String code = PhpSource.code(text);
        String ns = PhpSource.namespace(text);
        String cls = PhpSource.className(text);
        if (cls.isEmpty()) {
            return out;
        }
        String full = ns.isEmpty() ? cls : ns + "\\" + cls;
        boolean isClient = clients.contains(full) || cls.endsWith("Client") && code.contains("protected function send(");
        Map<String, String> strings = PhpSource.strings(text);
        Map<String, String> uses = PhpSource.uses(text);
        for (PhpSource.Method m : PhpSource.methods(text)) {
            String tag = tagOf(text, m);
            String body = code.substring(m.bodyStart, m.bodyEnd + 1);
            int base = m.bodyStart;
            List<Call> calls = new ArrayList<>();
            String kind = "";
            if (isClient) {
                Matcher c = CLIENT_SEND.matcher(body);
                while (c.find()) {
                    List<String> a = PhpSource.args(body, body.indexOf('(', c.start()));
                    calls.add(new Call(c.group(1), a.size() > 1 ? shown(a.get(1), strings) : "", PhpSource.lineOf(text, base + c.start())));
                    kind = "client";
                }
            }
            Matcher h = HTTP.matcher(body);
            while (h.find()) {
                List<String> a = PhpSource.args(body, h.end() - 1);
                calls.add(new Call(h.group(1).toUpperCase(Locale.ROOT), a.isEmpty() ? "" : shown(a.get(0), strings),
                        PhpSource.lineOf(text, base + h.start())));
                kind = kind.isEmpty() ? "http" : kind;
            }
            Matcher hs = HTTP_SEND.matcher(body);
            while (hs.find()) {
                List<String> a = PhpSource.args(body, hs.end() - 1);
                String verb = a.isEmpty() ? "" : String.valueOf(PhpSource.literal(a.get(0))).toUpperCase(Locale.ROOT);
                calls.add(new Call(verb.equals("NULL") ? "" : verb, a.size() > 1 ? shown(a.get(1), strings) : "", PhpSource.lineOf(text, base + hs.start())));
                kind = kind.isEmpty() ? "http" : kind;
            }
            if (!isClient) {
                Matcher g = GUZZLE.matcher(body);
                while (g.find()) {
                    List<String> a = PhpSource.args(body, body.indexOf('(', g.start()));
                    calls.add(new Call(g.group(1), a.size() > 1 ? shown(a.get(1), strings) : "", PhpSource.lineOf(text, base + g.start())));
                    kind = kind.isEmpty() ? "guzzle" : kind;
                }
            }
            Matcher cu = CURL.matcher(body);
            while (cu.find()) {
                String target = "";
                int open = body.indexOf('(', cu.start());
                if (cu.group().startsWith("curl_init") && open >= 0) {
                    List<String> a = PhpSource.args(body, open);
                    target = a.isEmpty() ? "" : shown(a.get(0), strings);
                } else {
                    int end = body.indexOf(')', cu.end());
                    target = end < 0 ? "" : shown(body.substring(cu.end(), end), strings);
                }
                if (!target.isEmpty() || cu.group().startsWith("curl_init")) {
                    calls.add(new Call("", target.isEmpty() ? "(URL set later)" : target, PhpSource.lineOf(text, base + cu.start())));
                    kind = kind.isEmpty() ? "curl" : kind;
                }
            }
            Matcher fu = FILE_URL.matcher(body);
            while (fu.find()) {
                calls.add(new Call("GET", PhpSource.literal(fu.group(1)), PhpSource.lineOf(text, base + fu.start())));
                kind = kind.isEmpty() ? "http" : kind;
            }
            // calls of an API client JR Pilot made ($client->listInvoices(...), $this->billing->listInvoices(...))
            if (!isClient && !clients.isEmpty()) {
                List<String> vars = clientVars(text, m, uses, clients, ns);
                Matcher c = CALL.matcher(body);
                while (c.find()) {
                    String on = c.group(1).replaceAll("\\s+", "");
                    String client = on.startsWith("app(") ? clientOf(on.substring(4, on.indexOf("::class")), uses, clients, ns) : vars.contains(on) ? on : null;
                    if (client != null && !c.group(2).equals("toArray")) {
                        calls.add(new Call("", shortClient(client, text, m, uses, clients, ns) + "->" + c.group(2) + "()", PhpSource.lineOf(text, base + c.start())));
                        kind = kind.isEmpty() ? "uses-client" : kind;
                    }
                }
            }
            if (!tag.isEmpty()) {
                kind = "jrpilot";
            }
            if (!kind.isEmpty()) {
                Function fn = new Function(rel, cls, full, m.name, m.line, kind, tag);
                fn.calls.addAll(calls);
                out.add(fn);
            }
        }
        return out;
    }

    private static boolean mentionsClient(String text, Collection<String> clients) {
        for (String c : clients) {
            if (text.contains(c.substring(c.lastIndexOf('\\') + 1))) {
                return true;
            }
        }
        return false;
    }

    /** The @jrpilot-api tag in the doc comment right above a method, "" when none. */
    static String tagOf(String text, PhpSource.Method m) {
        int docEnd = text.lastIndexOf("*/", m.start);
        if (docEnd < 0 || !text.substring(docEnd + 2, m.start).isBlank()) {
            return "";
        }
        int docStart = text.lastIndexOf("/**", docEnd);
        if (docStart < 0) {
            return "";
        }
        Matcher t = TAG.matcher(text.substring(docStart, docEnd + 2));
        return t.find() ? t.group(1).replaceAll("[ \\t]+", " ") : "";
    }

    /** A target as text: its value when it is made of strings (unknown parts as {…}), else the expression. */
    static String shown(String expr, Map<String, String> strings) {
        String v = PhpSource.value(expr, strings, "{…}");
        String s = v != null ? v : expr.strip().replaceAll("\\s+", " ");
        return s.length() > 90 ? s.substring(0, 87) + "..." : s;
    }

    /** Variables of a method that hold an API client: typed parameters and typed properties ($this->billing). */
    private static List<String> clientVars(String text, PhpSource.Method m, Map<String, String> uses, Collection<String> clients, String ns) {
        List<String> vars = new ArrayList<>();
        Matcher p = Pattern.compile("([\\\\\\w]+)\\s+\\$(\\w+)").matcher(m.params);
        while (p.find()) {
            if (clientOf(p.group(1), uses, clients, ns) != null) {
                vars.add("$" + p.group(2));
            }
        }
        // properties: "protected BillingClient $billing" or promoted constructor parameters
        Matcher prop = Pattern.compile("(?:public|protected|private)\\s+(?:readonly\\s+)?\\??([\\\\\\w]+)\\s+\\$(\\w+)").matcher(PhpSource.code(text));
        while (prop.find()) {
            if (clientOf(prop.group(1), uses, clients, ns) != null) {
                vars.add("$this->" + prop.group(2));
            }
        }
        return vars;
    }

    /** The full client class a type names, or null when it is not one of the clients. */
    private static String clientOf(String type, Map<String, String> uses, Collection<String> clients, String ns) {
        String t = type.replaceFirst("^\\\\", "");
        String full = t.contains("\\") ? t : uses.getOrDefault(t, ns.isEmpty() ? t : ns + "\\" + t);
        for (String c : clients) {
            if (c.equalsIgnoreCase(full)) {
                return c;
            }
        }
        return null;
    }

    private static String shortClient(String on, String text, PhpSource.Method m, Map<String, String> uses, Collection<String> clients, String ns) {
        return on.startsWith("$") ? on : on.substring(on.lastIndexOf('\\') + 1);
    }
}
