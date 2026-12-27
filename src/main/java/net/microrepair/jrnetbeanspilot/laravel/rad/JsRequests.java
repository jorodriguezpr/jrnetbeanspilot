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

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.12.0: the requests a piece of JavaScript sends to the application, by rules (no AI): jQuery ajax, $.get/$.post,
 * fetch, axios, a change of location, window.open, a form's action, and URLs given to a helper function. A URL made
 * of strings, Blade echoes ({{ url() }}, {{ route() }}, {{ asset() }}) and variables of the same script is put
 * together; a part only known when the page runs becomes "{}".
 */
public final class JsRequests {

    /** One request. */
    public static final class Request {
        /** GET, POST, PUT, PATCH, DELETE; "" when the code does not say. */
        public final String verb;
        /** The path ("/orders/{}/edit"), or "" when it comes from a route name. */
        public final String url;
        /** The route name of {{ route('name') }}, or "". */
        public final String routeName;
        /** 1-based line in the scanned code where the URL is written. */
        public final int line;
        /** How it is sent: "$.ajax", "fetch", "location", "helper NAME" ... */
        public final String how;

        Request(String verb, String url, String routeName, int line, String how) {
            this.verb = verb;
            this.url = url;
            this.routeName = routeName;
            this.line = line;
            this.how = how;
        }

        public String label() {
            return (verb.isEmpty() ? "" : verb + " ") + (routeName.isEmpty() ? url : "route('" + routeName + "')");
        }
    }

    private JsRequests() {
    }

    private static final Pattern URL_KEY = Pattern.compile("(?<![\\w$])url\\s*:\\s*");
    private static final Pattern CALL = Pattern.compile("(?<![\\w$])(?:(\\$|jQuery)\\s*\\.\\s*(ajax|get|post|getJSON)|(fetch)"
            + "|(axios)(?:\\s*\\.\\s*(get|post|put|patch|delete|request))?|window\\s*\\.\\s*(open)|\\.\\s*(load))\\s*\\(\\s*");
    private static final Pattern LOCATION = Pattern.compile("(?<![\\w$])(?:window\\s*\\.\\s*|document\\s*\\.\\s*)?location"
            + "(?:\\s*\\.\\s*href)?\\s*=(?!=)\\s*|location\\s*\\.\\s*(?:assign|replace)\\s*\\(\\s*");
    private static final Pattern ACTION_ATTR = Pattern.compile("\\.\\s*(?:attr|prop)\\(\\s*['\"](?:action|href)['\"]\\s*,\\s*");
    private static final Pattern VERB_KEY = Pattern.compile("(?<![\\w$])(?:type|method)\\s*:\\s*['\"`](\\w+)['\"`]");
    private static final Pattern METHOD_FIELD = Pattern.compile("_method['\"]?\\s*[:,]\\s*['\"](\\w+)['\"]");

    /**
     * The requests of {@code code} (a listener or function). {@code page}: the whole script or page text, for the
     * variables the code uses. {@code firstLine}: the line of the code's first character. {@code helpers}: functions
     * of the page the code may call with a URL, name -> their code (the verb is read from there).
     */
    public static List<Request> find(String code, String page, int firstLine, java.util.Map<String, String> helpers) {
        List<Request> out = new ArrayList<>();
        List<int[]> taken = new ArrayList<>();
        Matcher u = URL_KEY.matcher(code);
        while (u.find()) {
            String expr = expression(code, u.end());
            String verb = verbAround(code, u.start());
            add(out, taken, code, page, u.end(), expr, verb, firstLine, "ajax");
        }
        Matcher c = CALL.matcher(code);
        while (c.find()) {
            String first = expression(code, c.end());
            if (first.startsWith("{")) {
                continue; // $.ajax({ url: ... }): found above
            }
            String verb;
            String how;
            if (c.group(2) != null) {
                how = "$." + c.group(2);
                verb = c.group(2).equals("post") ? "POST" : c.group(2).equals("ajax") ? verbAround(code, c.end()) : "GET";
            } else if (c.group(3) != null) {
                how = "fetch";
                int close = PhpSource.matching(code, c.end() - 1 - countSpaces(code, c.end()));
                String call = close > 0 ? code.substring(c.end(), close) : first;
                Matcher v = VERB_KEY.matcher(call);
                verb = v.find() ? v.group(1).toUpperCase(Locale.ROOT) : "GET";
            } else if (c.group(4) != null) {
                how = "axios";
                verb = c.group(5) == null || c.group(5).equals("request") ? verbAround(code, c.end()) : c.group(5)
                        .toUpperCase(Locale.ROOT);
            } else if (c.group(6) != null) {
                how = "window.open";
                verb = "GET";
            } else {
                how = ".load";
                verb = "GET";
            }
            add(out, taken, code, page, c.end(), first, verb, firstLine, how);
        }
        Matcher l = LOCATION.matcher(code);
        while (l.find()) {
            add(out, taken, code, page, l.end(), expression(code, l.end()), "GET", firstLine, "location");
        }
        Matcher a = ACTION_ATTR.matcher(code);
        while (a.find()) {
            add(out, taken, code, page, a.end(), expression(code, a.end()), "", firstLine, "action");
        }
        // a URL given to a helper of the page: processDownload('/files/x', ...)
        if (helpers != null) {
            for (java.util.Map.Entry<String, String> h : helpers.entrySet()) {
                Matcher hc = Pattern.compile("(?<![\\w$.])" + Pattern.quote(h.getKey()) + "\\s*\\(\\s*").matcher(code);
                while (hc.find()) {
                    String expr = expression(code, hc.end());
                    String url = resolve(expr, code + "\n" + page, 0);
                    if (url == null || !looksLikeUrl(url)) {
                        continue;
                    }
                    Matcher v = VERB_KEY.matcher(h.getValue());
                    String verb = h.getValue().matches("(?s).*\\$\\s*\\.\\s*post\\s*\\(.*") ? "POST" : v.find() ? v.group(1)
                            .toUpperCase(Locale.ROOT) : "";
                    add(out, taken, code, page, hc.end(), expr, verb, firstLine, "helper " + h.getKey());
                }
            }
        }
        out.sort((x, y) -> x.line - y.line);
        return out;
    }

    private static int countSpaces(String s, int end) {
        int n = 0;
        while (end - 1 - n >= 0 && Character.isWhitespace(s.charAt(end - 1 - n))) {
            n++;
        }
        return n;
    }

    private static void add(List<Request> out, List<int[]> taken, String code, String page, int at, String expr, String verb,
            int firstLine, String how) {
        for (int[] t : taken) {
            if (at >= t[0] && at < t[1]) {
                return;
            }
        }
        taken.add(new int[] {at, at + Math.max(1, expr.length())});
        String url = resolve(expr, code + "\n" + page, 0);
        if (url == null || url.isBlank()) {
            return;
        }
        String method = verb;
        String around = code.substring(Math.max(0, at - 400), Math.min(code.length(), at + 600));
        Matcher mf = METHOD_FIELD.matcher(around);
        if (mf.find()) {
            method = mf.group(1).toUpperCase(Locale.ROOT);
        }
        int line = firstLine + PhpSource.lineOf(code, at) - 1;
        if (url.startsWith("@route:")) {
            out.add(new Request(method, "", url.substring(7).replaceFirst("\\{\\}.*$", ""), line, how));
        } else if (looksLikeUrl(url)) {
            out.add(new Request(method, normal(url), "", line, how));
        }
    }

    static boolean looksLikeUrl(String url) {
        if (url.startsWith("@route:")) {
            return true;
        }
        String u = url.strip();
        if (u.isEmpty() || u.equals("{}") || u.startsWith("#") || u.startsWith("javascript:") || u.startsWith("mailto:")) {
            return false;
        }
        return u.startsWith("/") || u.startsWith("{}/") || u.matches("(?i)https?://.*") || u.matches("[\\w.-]+(?:/[\\w.{}-]*)*");
    }

    /** "{}/orders/{}" -> "/orders/{}"; a host is dropped. */
    static String normal(String url) {
        String u = url.replaceFirst("^(?i)(?:https?:)?//[^/]+", "").replaceFirst("^\\{\\}(?=/)", "");
        u = u.replaceAll("\\{\\}(\\{\\})+", "{}").replaceFirst("[?#].*$", "");
        return u.startsWith("/") ? u : "/" + u;
    }

    /** The verb of the object or call around an offset ({ url: ..., type: 'POST' }). */
    static String verbAround(String code, int at) {
        int open = -1;
        int depth = 0;
        for (int i = at - 1; i >= 0; i--) {
            char ch = code.charAt(i);
            if (ch == '}' || ch == ')') {
                depth++;
            } else if (ch == '{' || ch == '(') {
                if (depth == 0) {
                    open = i;
                    break;
                }
                depth--;
            }
        }
        String obj;
        if (open >= 0) {
            int close = PhpSource.matching(code, open);
            obj = code.substring(open, close < 0 ? Math.min(code.length(), open + 1200) : close);
        } else {
            obj = code.substring(Math.max(0, at - 300), Math.min(code.length(), at + 300));
        }
        Matcher v = VERB_KEY.matcher(obj);
        Matcher mf = METHOD_FIELD.matcher(obj);
        if (mf.find()) {
            return mf.group(1).toUpperCase(Locale.ROOT);
        }
        return v.find() ? v.group(1).toUpperCase(Locale.ROOT) : "GET";
    }

    /** The JavaScript expression starting at {@code at}, up to a top-level ',' ';' ')' '}' or line end. */
    static String expression(String code, int at) {
        int depth = 0;
        int i = at;
        while (i < code.length()) {
            char c = code.charAt(i);
            if (c == '\'' || c == '"' || c == '`') {
                i = PhpSource.stringEnd(code, i) + 1;
                continue;
            }
            if (c == '{' && code.startsWith("{{", i)) {
                int e = code.indexOf("}}", i);
                i = e < 0 ? code.length() : e + 2;
                continue;
            }
            if (c == '(' || c == '[' || c == '{') {
                if (c == '{' && depth == 0 && i == at) {
                    int e = PhpSource.matching(code, i);
                    return code.substring(at, e < 0 ? code.length() : e + 1);
                }
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                if (depth == 0) {
                    break;
                }
                depth--;
            } else if (depth == 0 && (c == ',' || c == ';' || c == '\n')) {
                if (c == '\n' && i > at && code.substring(at, i).strip().endsWith("+")) {
                    i++;
                    continue;
                }
                if (c == '\n' && code.substring(i).stripLeading().startsWith("+")) {
                    i++;
                    continue;
                }
                break;
            }
            i++;
        }
        return code.substring(at, i).strip();
    }

    private static final Pattern BLADE = Pattern.compile("\\{\\{\\s*(url|route|asset|secure_url|secure_asset|action)\\s*\\((.*?)\\)\\s*\\}\\}"
            + "|\\{!!\\s*(url|route|asset)\\s*\\((.*?)\\)\\s*!!\\}|@json\\(\\s*(url|route)\\s*\\((.*?)\\)\\s*\\)");
    private static final Pattern ECHO = Pattern.compile("\\{\\{.*?\\}\\}|\\{!!.*?!!\\}|<\\?=.*?\\?>");

    /**
     * The URL an expression gives: strings joined with '+', template literals, Blade echoes and variables defined in
     * {@code scope} (3 levels); parts known only when the page runs become "{}". Null when nothing of it is known.
     */
    static String resolve(String expr, String scope, int depth) {
        if (expr == null || expr.isBlank() || depth > 3) {
            return null;
        }
        StringBuilder b = new StringBuilder();
        boolean any = false;
        for (String part : plusParts(expr.strip())) {
            String p = part.strip();
            if (p.isEmpty()) {
                continue;
            }
            char q = p.charAt(0);
            if ((q == '\'' || q == '"') && p.length() >= 2 && (PhpSource.stringEnd(p, 0) == p.length() - 1
                    || p.charAt(p.length() - 1) == q && p.contains("{{"))) {
                b.append(blade(p.substring(1, p.length() - 1)));
                any = true;
            } else if (q == '`' && p.endsWith("`")) {
                String inner = p.substring(1, p.length() - 1);
                Matcher t = Pattern.compile("\\$\\{([^}]*)\\}").matcher(inner);
                StringBuilder tb = new StringBuilder();
                int last = 0;
                while (t.find()) {
                    tb.append(blade(inner.substring(last, t.start())));
                    String v = variable(t.group(1).strip(), scope, depth);
                    tb.append(v == null ? "{}" : v);
                    last = t.end();
                }
                tb.append(blade(inner.substring(last)));
                b.append(tb);
                any = true;
            } else if (p.matches("[\\w$.]+")) {
                String v = variable(p, scope, depth);
                if (v != null) {
                    any = true;
                }
                b.append(v == null ? "{}" : v);
            } else if (p.startsWith("{{") || p.startsWith("@json")) {
                b.append(blade(p));
                any = true;
            } else {
                b.append("{}");
            }
        }
        return any ? b.toString() : null;
    }

    private static String variable(String name, String scope, int depth) {
        if (name.matches("(?:window\\.)?location\\.origin|\\w+\\.origin")) {
            return "";
        }
        Matcher d = Pattern.compile("(?:(?:var|let|const)\\s+|window\\s*\\.\\s*)" + Pattern.quote(name.replaceFirst("^window\\.", ""))
                + "\\s*=(?!=)\\s*").matcher(scope);
        if (d.find()) {
            return resolve(expression(scope, d.end()), scope, depth + 1);
        }
        return null;
    }

    /** Text of a string literal with its Blade echoes put as paths: url('x') -> /x; route('n') -> @route:n. */
    static String blade(String s) {
        Matcher m = BLADE.matcher(s);
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            String fn = m.group(1) != null ? m.group(1) : m.group(3) != null ? m.group(3) : m.group(5);
            String args = m.group(2) != null ? m.group(2) : m.group(4) != null ? m.group(4) : m.group(6);
            List<String> a = PhpSource.args("(" + args + ")", 0);
            String first = a.isEmpty() ? null : PhpSource.literal(a.get(0));
            String r;
            if (fn.equals("route")) {
                r = first == null ? "{}" : "@route:" + first;
            } else if (fn.equals("action")) {
                r = "{}";
            } else {
                r = first == null ? "{}" : "/" + first.replaceFirst("^/+", "");
                if (r.equals("/")) {
                    r = "";
                }
            }
            m.appendReplacement(b, Matcher.quoteReplacement(r));
        }
        m.appendTail(b);
        return ECHO.matcher(b.toString()).replaceAll("{}");
    }

    private static List<String> plusParts(String e) {
        List<String> out = new ArrayList<>();
        int depth = 0;
        int from = 0;
        for (int i = 0; i < e.length(); i++) {
            char c = e.charAt(i);
            if (c == '\'' || c == '"' || c == '`') {
                i = PhpSource.stringEnd(e, i);
            } else if (c == '{' && e.startsWith("{{", i)) {
                int end = e.indexOf("}}", i);
                i = end < 0 ? e.length() : end + 1;
            } else if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            } else if (c == '+' && depth == 0) {
                out.add(e.substring(from, i));
                from = i + 1;
            }
        }
        out.add(e.substring(from));
        return out;
    }
}
