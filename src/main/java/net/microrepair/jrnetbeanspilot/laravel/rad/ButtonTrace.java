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
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.microrepair.jrnetbeanspilot.laravel.builder.JsCode;
import net.microrepair.jrnetbeanspilot.laravel.builder.JsLinks;

/**
 * 0.12.0: the whole path of a button, link or form of a page, by rules (no AI): the element under the cursor (in a
 * Blade view, or in HTML that PHP code builds, such as a DataTables action column), the JavaScript that listens to it
 * (in the page, the views that include it, the scripts they load, or any view that names its id or class), the
 * requests that code sends, the route each URL reaches, and the controller method behind it with what it reads,
 * checks, changes in the database and answers. Gaps are steps too: no listener, a URL that reaches no route, a
 * controller method that does not exist.
 */
public final class ButtonTrace {

    /** An HTML element of a page. */
    public static final class Element {
        public final String tag;
        public final Map<String, String> attrs;
        public final int start;
        public final int end;
        public final int line;
        public final String label;

        Element(String tag, Map<String, String> attrs, int start, int end, int line, String label) {
            this.tag = tag;
            this.attrs = attrs;
            this.start = start;
            this.end = end;
            this.line = line;
            this.label = label;
        }

        public String attr(String name) {
            String v = attrs.get(name);
            return v == null ? "" : v;
        }

        public Set<String> classes() {
            Set<String> out = new LinkedHashSet<>();
            for (String c : attr("class").split("\\s+")) {
                if (!c.isBlank() && c.matches("[\\w-]+")) {
                    out.add(c);
                }
            }
            return out;
        }

        /** {@code <button id="save" class="btn ...">Save</button>} in short. */
        public String describe() {
            StringBuilder b = new StringBuilder("<").append(tag);
            for (String k : new String[] {"id", "name", "type", "class", "href", "action", "onclick", "wire:click", "@click",
                "data-id"}) {
                String v = attrs.get(k);
                if (v != null) {
                    b.append(' ').append(k).append("=\"").append(v.length() > 60 ? v.substring(0, 60) + "..." : v).append('"');
                }
            }
            b.append('>');
            if (!label.isEmpty()) {
                b.append(label.length() > 40 ? label.substring(0, 40) + "..." : label).append("</").append(tag).append('>');
            }
            return b.toString();
        }
    }

    /** One step of the path. */
    public static final class Step {
        /** element, js, request, route, controller, fact, view, gap */
        public final String kind;
        public final String text;
        public final String file;
        public final int line;
        public final int depth;

        Step(String kind, String text, String file, int line, int depth) {
            this.kind = kind;
            this.text = text;
            this.file = file;
            this.line = line;
            this.depth = depth;
        }
    }

    public final List<Step> steps = new ArrayList<>();
    public Element element;
    public final List<RouteMap.Route> routes = new ArrayList<>();
    public final List<ControllerAction> actions = new ArrayList<>();
    private final RadProject p;

    private ButtonTrace(RadProject p) {
        this.p = p;
    }

    private static final Set<String> INLINE = Set.of("i", "span", "img", "svg", "path", "strong", "b", "em", "small", "u", "use",
            "font", "label");
    private static final Set<String> ACTIVE = Set.of("button", "a", "input", "select", "textarea", "form", "option");

    /** The element at {@code caret} in a page or PHP file text, or null. */
    public static Element elementAt(String text, int caret) {
        int at = Math.max(0, Math.min(caret, text.length()));
        Element best = null;
        int from = at;
        for (int tries = 0; tries < 12 && from >= 0; tries++) {
            int lt = text.lastIndexOf('<', from);
            if (lt < 0) {
                break;
            }
            from = lt - 1;
            if (lt + 1 >= text.length() || !Character.isLetter(text.charAt(lt + 1))) {
                continue;
            }
            Element e = tagAt(text, lt);
            if (e == null) {
                continue;
            }
            boolean inside = at >= e.start && at <= e.end;
            if (!inside) {
                // the cursor is after the tag: in its content, unless it was closed before the cursor
                String between = text.substring(e.end, Math.min(text.length(), at)).toLowerCase(Locale.ROOT);
                if (between.contains("</" + e.tag) || e.tag.equals("input") || e.tag.equals("img") || e.tag.equals("br")
                        || text.charAt(e.end - 1 > 0 ? e.end - 2 : 0) == '/') {
                    continue;
                }
            }
            if (best == null) {
                best = e;
                if (!INLINE.contains(e.tag)) {
                    return e;
                }
                continue; // an icon or text inside a button or link: the button or link counts
            }
            if (ACTIVE.contains(e.tag) || e.attrs.containsKey("onclick") || e.attrs.containsKey("id")) {
                return e;
            }
        }
        return best;
    }

    private static final Pattern ATTR = Pattern.compile("([@:\\w][\\w:.@\\-]*)(?:\\s*=\\s*(\"([^\"]*)\"|'([^']*)'|([^\\s>\"']+)))?");

    /** The tag that starts at {@code lt}, or null. */
    static Element tagAt(String text, int lt) {
        Matcher n = Pattern.compile("\\G<([a-zA-Z][\\w:-]*)").matcher(text);
        if (!n.find(lt)) {
            return null;
        }
        int i = n.end();
        int end = -1;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '"' || c == '\'') {
                int q = text.indexOf(c, i + 1);
                if (q < 0) {
                    return null;
                }
                i = q + 1;
                continue;
            }
            if (c == '{' && text.startsWith("{{", i)) {
                int e = text.indexOf("}}", i);
                i = e < 0 ? text.length() : e + 2;
                continue;
            }
            if (c == '>' && i > 0 && (text.charAt(i - 1) == '-' || text.charAt(i - 1) == '=')) {
                i++;
                continue;
            }
            if (c == '>') {
                end = i + 1;
                break;
            }
            if (c == '<' && i > lt + 1) {
                return null;
            }
            i++;
        }
        if (end < 0) {
            return null;
        }
        String inner = text.substring(n.end(), end - 1);
        Map<String, String> attrs = new LinkedHashMap<>();
        Matcher a = ATTR.matcher(inner);
        while (a.find()) {
            String v = a.group(3) != null ? a.group(3) : a.group(4) != null ? a.group(4) : a.group(5) != null ? a.group(5) : "";
            attrs.putIfAbsent(a.group(1).toLowerCase(Locale.ROOT), v);
        }
        String tag = n.group(1).toLowerCase(Locale.ROOT);
        String label = "";
        int close = text.toLowerCase(Locale.ROOT).indexOf("</" + tag, end);
        if (close > 0 && close - end < 400) {
            label = text.substring(end, close).replaceAll("<[^>]*>", " ").replaceAll("\\{\\{.*?\\}\\}", "...").replaceAll("\\s+", " ")
                    .strip();
        }
        return new Element(tag, attrs, lt, end, PhpSource.lineOf(text, lt), label);
    }

    /** The form the element is in (its open tag), or null. */
    static Element formOf(String text, int at) {
        int from = at;
        String low = text.toLowerCase(Locale.ROOT);
        while (from > 0) {
            int f = low.lastIndexOf("<form", from);
            if (f < 0) {
                return null;
            }
            int close = low.indexOf("</form", f);
            if (close < 0 || close > at) {
                return tagAt(text, f);
            }
            from = f - 1;
        }
        return null;
    }

    // ---------------------------------------------------------------- the trace

    /** The trace of the element at {@code caret} of {@code fileRel}. */
    public static ButtonTrace of(RadProject p, String fileRel, int caret) {
        ButtonTrace t = new ButtonTrace(p);
        t.run(fileRel, caret);
        return t;
    }

    private void step(String kind, String text, String file, int line, int depth) {
        steps.add(new Step(kind, text, file, line, depth));
    }

    private void run(String fileRel, int caret) {
        String text = p.text(fileRel);
        element = elementAt(text, caret);
        if (element == null) {
            step("gap", "Put the cursor on a button, link, input or form tag (or the text inside it), then run the trace again.",
                    fileRel, 0, 0);
            return;
        }
        Element e = element;
        step("element", e.describe(), fileRel, e.line, 0);
        boolean blade = fileRel.endsWith(".blade.php");
        Element form = blade ? formOf(text, e.start) : null;
        Set<String> seenUrls = new LinkedHashSet<>();
        // requests the element sends by itself
        String href = e.attr("href");
        if (!href.isEmpty() && JsRequests.looksLikeUrl(JsRequests.blade(href))) {
            request("GET", JsRequests.blade(href), fileRel, e.line, "link", seenUrls, 1);
        }
        for (String k : new String[] {"data-url", "data-href", "data-action", "formaction"}) {
            String v = e.attr(k);
            if (!v.isEmpty() && JsRequests.looksLikeUrl(JsRequests.blade(v))) {
                request(k.equals("formaction") ? formVerb(form, text) : "", JsRequests.blade(v), fileRel, e.line, k, seenUrls, 1);
            }
        }
        Element target = e.tag.equals("form") ? e : null;
        if (target == null && form != null && (e.tag.equals("button") && !e.attr("type").equalsIgnoreCase("button")
                || e.tag.equals("input") && e.attr("type").equalsIgnoreCase("submit"))) {
            target = form;
        }
        if (target != null && !target.attr("action").isEmpty()) {
            request(formVerb(target, text), JsRequests.blade(target.attr("action")), fileRel, target.line, "form submit", seenUrls,
                    1);
        }
        String wire = e.attr("wire:click");
        if (!wire.isEmpty()) {
            step("js", "Livewire: a click runs " + wire.replaceFirst("\\(.*$", "") + "() of the page's Livewire component", fileRel,
                    e.line, 1);
        }
        // the JavaScript that listens to it
        javascript(fileRel, text, e, form, seenUrls);
        if (routes.isEmpty() && steps.stream().noneMatch(s -> s.kind.equals("gap"))) {
            step("gap", "No request to the application was found for this element (its JavaScript may only change the page).",
                    fileRel, e.line, 1);
        }
    }

    private String formVerb(Element form, String text) {
        if (form == null) {
            return "GET";
        }
        int close = text.toLowerCase(Locale.ROOT).indexOf("</form", form.end);
        String body = text.substring(form.end, close < 0 ? text.length() : close);
        Matcher m = Pattern.compile("@method\\(\\s*['\"](\\w+)['\"]\\s*\\)|name=[\"']_method[\"']\\s+value=[\"'](\\w+)[\"']")
                .matcher(body);
        if (m.find()) {
            return (m.group(1) != null ? m.group(1) : m.group(2)).toUpperCase(Locale.ROOT);
        }
        String v = form.attr("method");
        return v.isEmpty() ? "GET" : v.toUpperCase(Locale.ROOT);
    }

    private void javascript(String fileRel, String text, Element e, Element form, Set<String> seenUrls) {
        JsLinks links = new JsLinks(p.root);
        List<String> pages = new ArrayList<>();
        if (fileRel.endsWith(".blade.php")) {
            pages.add(fileRel);
            pages.addAll(parents(p, fileRel, 3));
        }
        for (String page : pages) {
            links.scan(page, p.text(page));
        }
        String id = e.attr("id");
        Set<String> classes = e.classes();
        String type = e.tag.equals("form") ? "form" : e.tag.equals("button") || e.tag.equals("a") ? "button" : e.tag;
        String formId = form == null ? "" : form.attr("id");
        List<JsLinks.Link> found = links.linksOf(id, classes, e.attr("name"), formId, type);
        if (found.isEmpty()) {
            // a button built elsewhere (an action column, a partial): the views and scripts that name its id or classes
            List<String> more = namedIn(id, classes, pages);
            for (String page : more) {
                links.scan(page, p.text(page));
                pages.add(page);
            }
            found = links.linksOf(id, classes, e.attr("name"), formId, type);
        }
        Map<String, String> helpers = helpers(links);
        // inline handlers: onclick="save(1)", @click, x-on:
        for (Map.Entry<String, String> a : e.attrs.entrySet()) {
            String k = a.getKey();
            boolean inline = k.startsWith("on") && k.length() > 2 || k.startsWith("@") && !k.equals("@checked") || k.startsWith("x-on:");
            if (!inline || a.getValue().isBlank()) {
                continue;
            }
            String ev = k.startsWith("on") ? k.substring(2) : k.startsWith("@") ? k.substring(1) : k.substring(5);
            step("js", ev + " runs " + a.getValue().strip(), fileRel, e.line, 1);
            Matcher f = Pattern.compile("([\\w$.]+)\\s*\\(").matcher(a.getValue());
            List<JsRequests.Request> direct = JsRequests.find(a.getValue(), text, e.line, helpers);
            for (JsRequests.Request r : direct) {
                request(r.verb, r.routeName.isEmpty() ? r.url : "@route:" + r.routeName, fileRel, r.line, r.how, seenUrls, 2);
            }
            while (f.find()) {
                function(links, f.group(1), seenUrls, helpers, 2);
            }
        }
        if (found.isEmpty() && steps.stream().noneMatch(s -> s.kind.equals("js"))) {
            step("gap", "No JavaScript listens to this element" + (id.isEmpty() && classes.isEmpty() ? " (it has no id or class "
                    + "to find it by)" : " (looked for " + (id.isEmpty() ? "" : "#" + id + " ") + (classes.isEmpty() ? "" : "."
                    + String.join(" .", classes)) + " in " + pages.size() + " views and the project's scripts)") + ".",
                    fileRel, e.line, 1);
            return;
        }
        for (JsLinks.Link l : found) {
            String code = codeAt(l.file, l.line);
            step("js", l.event + " → " + l.handler + " (listens to " + l.how + ")", l.file, l.line, 1);
            if (l.handler.equals("(inline function)") || l.handler.equals("(delegated listener)")) {
                if (code != null) {
                    requests(code, l.file, startLine(l.file, l.line), seenUrls, helpers, 2);
                    calls(links, code, seenUrls, helpers);
                }
            } else {
                function(links, l.handler, seenUrls, helpers, 2);
            }
        }
    }

    /** Functions of the scanned scripts that the code calls and that send requests (one level). */
    private void calls(JsLinks links, String code, Set<String> seenUrls, Map<String, String> helpers) {
        Matcher f = Pattern.compile("(?<![\\w$.])([A-Za-z_$][\\w$]*)\\s*\\(").matcher(code);
        Set<String> done = new LinkedHashSet<>();
        while (f.find()) {
            String name = f.group(1);
            if (helpers.containsKey(name) || !done.add(name) || done.size() > 8) {
                continue;
            }
            for (Map<String, Object> fn : links.functions()) {
                if (name.equals(fn.get("name"))) {
                    String fcode = codeAt(String.valueOf(fn.get("file")), ((Number) fn.get("line")).intValue());
                    if (fcode != null && !JsRequests.find(fcode, p.text(String.valueOf(fn.get("file"))), 1, Map.of()).isEmpty()) {
                        function(links, name, seenUrls, helpers, 2);
                    }
                    break;
                }
            }
        }
    }

    /** Functions that send a request with a URL they are given (a parameter): name -> their code. */
    private Map<String, String> helpers(JsLinks links) {
        Map<String, String> out = new LinkedHashMap<>();
        for (Map<String, Object> fn : links.functions()) {
            String file = String.valueOf(fn.get("file"));
            String code = codeAt(file, ((Number) fn.get("line")).intValue());
            if (code == null) {
                continue;
            }
            Matcher params = Pattern.compile("\\(([^)]*)\\)").matcher(code);
            if (!params.find()) {
                continue;
            }
            for (String param : params.group(1).split(",")) {
                String name = param.strip().replaceFirst("=.*$", "").strip();
                if (name.matches("[\\w$]+") && Pattern.compile("(?:url\\s*:\\s*|\\$\\s*\\.\\s*(?:get|post|ajax)\\(\\s*|fetch\\(\\s*|"
                        + "axios(?:\\.\\w+)?\\(\\s*|location(?:\\.href)?\\s*=\\s*)" + Pattern.quote(name) + "\\b").matcher(code).find()) {
                    out.put(String.valueOf(fn.get("name")), code);
                    break;
                }
            }
        }
        return out;
    }

    private void function(JsLinks links, String name, Set<String> seenUrls, Map<String, String> helpers, int depth) {
        String n = name.replaceFirst("^window\\.", "");
        for (Map<String, Object> fn : links.functions()) {
            if (n.equals(fn.get("name"))) {
                String file = String.valueOf(fn.get("file"));
                int line = ((Number) fn.get("line")).intValue();
                step("js", "function " + n + "()", file, line, depth);
                String code = codeAt(file, line);
                if (code != null) {
                    requests(code, file, startLine(file, line), seenUrls, helpers, depth + 1);
                }
                return;
            }
        }
    }

    private String codeAt(String file, int line) {
        if (line <= 0) {
            return null;
        }
        Map<String, Object> at = JsCode.at(p.text(file), line);
        return at == null ? null : String.valueOf(at.get("code"));
    }

    private int startLine(String file, int line) {
        Map<String, Object> at = JsCode.at(p.text(file), line);
        return at == null ? line : ((Number) at.get("startLine")).intValue();
    }

    private void requests(String code, String file, int firstLine, Set<String> seenUrls, Map<String, String> helpers, int depth) {
        String page = p.text(file);
        for (JsRequests.Request r : JsRequests.find(code, page, firstLine, helpers)) {
            request(r.verb, r.routeName.isEmpty() ? r.url : "@route:" + r.routeName, file, r.line, r.how, seenUrls, depth);
        }
    }

    private void request(String verb, String url, String file, int line, String how, Set<String> seenUrls, int depth) {
        String key = verb + " " + url;
        if (url == null || url.isBlank() || !seenUrls.add(key)) {
            return;
        }
        List<RouteMap.Route> rs;
        String shown;
        if (url.startsWith("@route:")) {
            String name = url.substring(7).replaceFirst("\\{\\}.*$", "");
            shown = "route('" + name + "')";
            RouteMap.Route r = p.routes().named(name);
            rs = r == null ? List.of() : List.of(r);
        } else {
            String u = JsRequests.normal(url);
            shown = u;
            rs = p.routes().match(u, verb);
        }
        step("request", (verb.isEmpty() ? "" : verb + " ") + shown + " (" + how + ")", file, line, depth);
        if (rs.isEmpty()) {
            List<String> near = url.startsWith("@route:") ? List.of() : p.routes().closest(url, 3);
            step("gap", "No route has this " + (url.startsWith("@route:") ? "name" : "URL") + (near.isEmpty() ? "."
                    : ". Closest routes: " + String.join(", ", near)), file, line, depth + 1);
            return;
        }
        RouteMap.Route r = rs.get(0);
        if (!verb.isEmpty() && !r.allows(verb)) {
            // only routes of other verbs match: Laravel answers 405 Method Not Allowed
            List<String> near = new ArrayList<>();
            for (String c : p.routes().closest(url, 6)) {
                for (RouteMap.Route x : p.routes().match(c, verb)) {
                    if (x.allows(verb) && !near.contains("/" + x.uri)) {
                        near.add("/" + x.uri);
                    }
                }
            }
            step("gap", "No " + verb + " route has this URL (Laravel answers 405 Method Not Allowed). It matches "
                    + rs.stream().limit(3).map(RouteMap.Route::label).reduce((x, y) -> x + ", " + y).orElse("")
                    + (near.isEmpty() ? "." : ". Closest " + verb + " routes: " + String.join(", ", near.subList(0,
                    Math.min(3, near.size())))), r.file, r.line, depth + 1);
            return;
        }
        routes.add(r);
        step("route", r.label() + " → " + r.action() + (r.name.isEmpty() ? "" : "  name: " + r.name)
                + (r.middleware.isEmpty() ? "" : "  middleware: " + String.join(", ", new LinkedHashSet<>(r.middleware))),
                r.file, r.line, depth + 1);
        if (rs.size() > 1) {
            step("fact", "Other routes with a matching URL: " + rs.subList(1, Math.min(rs.size(), 4)).stream()
                    .map(RouteMap.Route::label).reduce((a, b) -> a + ", " + b).orElse(""), r.file, r.line, depth + 2);
        }
        if (r.controller.isEmpty()) {
            if (r.method.startsWith("view ")) {
                step("view", "Shows the view " + r.method.substring(5), RadProject.viewFile(r.method.substring(5)), 0, depth + 2);
            }
            return;
        }
        ControllerAction a = ControllerAction.of(p, r.controller, r.controllerClass, r.method);
        actions.add(a);
        if (a.file.isEmpty()) {
            step("gap", "The controller " + r.controller + " was not found in app/.", r.file, r.line, depth + 2);
            return;
        }
        if (a.line == 0) {
            step("gap", "The controller " + r.controller + " has no method " + r.method + "().", a.file, 0, depth + 2);
            return;
        }
        step("controller", r.controller + "::" + r.method + "()", a.file, a.line, depth + 2);
        for (ControllerAction.Fact f : a.facts) {
            step(f.kind.equals("view") ? "view" : "fact", f.text, f.file, f.line, depth + 3);
        }
    }

    /** The views that @include a view, up to {@code levels} up. */
    static List<String> parents(RadProject p, String viewRel, int levels) {
        List<String> out = new ArrayList<>();
        List<String> wave = List.of(viewRel);
        List<String> all = p.files("resources/views", ".blade.php", 4000);
        for (int l = 0; l < levels && !wave.isEmpty(); l++) {
            List<String> next = new ArrayList<>();
            for (String v : wave) {
                String name = RadProject.viewName(v);
                if (name.isEmpty()) {
                    continue;
                }
                Pattern inc = Pattern.compile("@include(?:If|When|Unless|First)?\\s*\\([^)]*['\"]" + Pattern.quote(name) + "['\"]"
                        + "|@extends\\s*\\(\\s*['\"]" + Pattern.quote(name) + "['\"]|<x-" + Pattern.quote(name.replace("components.", ""))
                        + "[\\s>/]");
                for (String f : all) {
                    if (!out.contains(f) && !f.equals(viewRel) && inc.matcher(p.text(f)).find()) {
                        out.add(f);
                        next.add(f);
                    }
                }
            }
            wave = next;
        }
        return out;
    }

    /** Views and project scripts that name the id or one of the classes in a selector, up to 12. */
    private List<String> namedIn(String id, Set<String> classes, List<String> skip) {
        List<String> tokens = new ArrayList<>();
        if (!id.isEmpty() && !id.contains("{")) {
            tokens.add("#" + id);
        }
        for (String c : classes) {
            if (!c.matches("(?i)btn|btn-\\w+|btn-sm|btn-xs|btn-lg|fa|fas|far|fa-\\w+|text-\\w+|m[lrxytb]?-\\d|p[lrxytb]?-\\d|"
                    + "float-\\w+|pull-\\w+|d-\\w+|w-\\d+|mr-\\d|ml-\\d|edit|delete|show|view|active|disabled")) {
                tokens.add("." + c);
            }
        }
        List<String> out = new ArrayList<>();
        if (tokens.isEmpty()) {
            return out;
        }
        List<String> files = new ArrayList<>(p.files("resources/views", ".blade.php", 4000));
        files.addAll(p.files("resources/js", ".js", 600));
        files.addAll(p.files("public/js", ".js", 600));
        for (String f : files) {
            if (skip.contains(f) || f.endsWith(".min.js") || f.contains("/vendor/")) {
                continue;
            }
            String t = p.text(f);
            for (String tok : tokens) {
                if (Pattern.compile(Pattern.quote(tok) + "(?![\\w-])").matcher(t).find()) {
                    out.add(f);
                    break;
                }
            }
            if (out.size() >= 12) {
                break;
            }
        }
        return out;
    }

    /** The trace as text for the transcript. */
    public String text() {
        StringBuilder b = new StringBuilder();
        for (Step s : steps) {
            b.append("  ".repeat(s.depth)).append(s.kind.equals("gap") ? "(!) " : "").append(s.text);
            if (!s.file.isEmpty()) {
                b.append("    ").append(s.file).append(s.line > 0 ? ":" + s.line : "");
            }
            b.append('\n');
        }
        return b.toString().strip();
    }
}
