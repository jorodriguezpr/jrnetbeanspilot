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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 0.11.0: the Style expert. It finds what belongs to the Blade file in the editor (the pages of its module, every
 * file they include: tabs, forms, modals, 4 levels deep) and gives all of it one theme: a stylesheet made from the
 * wizard's settings ({@link ThemeCss}) and, in the files, a wrapper with the theme's class around each page's
 * content plus the class on each modal (modals are often moved out of the page). Only whole lines are added, between
 * marked comments, so applying again replaces the theme and "remove" gives back the files as they were. Files other
 * pages also include are not changed: they take the theme from the page they are in.
 */
public final class ThemeStyler {

    /** A Blade file of the set. */
    public static final class FileInfo {
        public final String rel;
        public final String view;
        /** "page" (wrapped), "part" (included by the set only), "shared" (other pages include it too: not changed). */
        public final String role;
        /** Included where the page's wrapper does not reach (a @push, another section): it gets its own wrapper. */
        public boolean outside;
        public int modals;
        public int tables;
        public int forms;
        public int tabs;
        public boolean scriptsOnly;
        public String includedBy = "";

        FileInfo(String rel, String view, String role) {
            this.rel = rel;
            this.view = view;
            this.role = role;
        }

        /** "orders/_form (form, 2 modals)". */
        public String label() {
            List<String> f = new ArrayList<>();
            if (forms > 0) {
                f.add(forms == 1 ? "form" : forms + " forms");
            }
            if (tabs > 0) {
                f.add(tabs + " tabs");
            }
            if (tables > 0) {
                f.add(tables == 1 ? "table" : tables + " tables");
            }
            if (modals > 0) {
                f.add(modals == 1 ? "modal" : modals + " modals");
            }
            if (scriptsOnly) {
                f.add("scripts only");
            }
            return rel.replaceFirst("^resources/views/", "") + (f.isEmpty() ? "" : " (" + String.join(", ", f) + ")");
        }
    }

    /** What the Style expert found for the file in the editor. */
    public static final class Target {
        /** "module", "page" or "part" (a file no page includes). */
        public String kind;
        public String selected;
        public String title;
        public String suggestedName;
        public final List<FileInfo> files = new ArrayList<>();
        public final List<String> components = new ArrayList<>();
        /** The theme already in these files ("" = none) and its settings (null = none or unreadable). */
        public String existingName = "";
        public ThemeSpec existing;
        /** The layout's stack for styles ("styles"), or "" when the link goes into the page. */
        public String stack = "";
        public String css = "plain";

        public List<FileInfo> pages() {
            return files.stream().filter(f -> f.role.equals("page")).toList();
        }

        public FileInfo file(String rel) {
            return files.stream().filter(f -> f.rel.equals(rel)).findFirst().orElse(null);
        }

        public int count(java.util.function.ToIntFunction<FileInfo> f) {
            int n = 0;
            for (FileInfo x : files) {
                if (!x.role.equals("shared")) {
                    n += f.applyAsInt(x);
                }
            }
            return n;
        }
    }

    /** What the developer chose in the wizard. */
    public static final class Plan {
        public String name;
        public ThemeSpec spec;
        /** Only the file in the editor, not its module and included files. */
        public boolean onlySelected;
        /** Take the theme away. */
        public boolean remove;
    }

    private static final int MAX_DEPTH = 4;
    private static final int MAX_FILES = 80;
    private static final Pattern INCLUDE = Pattern.compile(
            "@include(?:If|When|Unless|First)?\\s*\\(\\s*(?:\\[\\s*)?(?:[^,()]+,\\s*)?['\"]([\\w./-]+)['\"]");
    private static final Pattern SECTION = Pattern.compile("@section\\s*\\(\\s*['\"]([\\w.-]+)['\"]\\s*\\)");
    private static final Pattern SECTION_END = Pattern.compile("@(?:endsection|stop|show|overwrite|append)\\b");
    private static final Pattern X_LAYOUT = Pattern.compile("<x-((?:[\\w.:-]*layout[\\w.-]*)|(?:layouts?\\.[\\w.-]+))(?=[\\s>/])");
    private static final Pattern PUSH = Pattern.compile("@(push|prepend|pushOnce|prependOnce|section)\\s*\\(\\s*['\"]([\\w.-]+)"
            + "['\"]\\s*\\)");
    private static final Pattern MARK_OPEN = Pattern.compile("(?m)^[ \\t]*\\{\\{-- jrtheme:([a-z0-9-]+) --\\}\\}[ \\t]*\\R"
            + "(?:.*\\R){0,4}?[ \\t]*<div class=\"jrt-\\1(?: jrt-page)?\">[ \\t]*\\R");
    private static final Pattern MARK_CLOSE = Pattern.compile("(?m)^[ \\t]*</div>\\{\\{-- /jrtheme:[a-z0-9-]+ --\\}\\}[ \\t]*(?:\\R|$)");
    private static final Pattern MODAL_TAG = Pattern.compile("<(div|section|aside)\\b[^>]*?\\bclass\\s*=\\s*\"([^\"]*)\"");
    private static final Pattern DIALOG_TAG = Pattern.compile("<dialog\\b");

    private final LaravelProfile p;
    private final Map<String, String> views = new LinkedHashMap<>();

    public ThemeStyler(LaravelProfile p) {
        this.p = p;
        try (Stream<Path> st = Files.walk(p.root.resolve("resources/views"))) {
            for (Path f : (Iterable<Path>) st.filter(x -> x.toString().endsWith(".blade.php")).sorted()::iterator) {
                String rel = p.root.relativize(f).toString().replace('\\', '/');
                views.put(PageDuplicator.viewOf(rel), p.read(rel));
            }
        } catch (IOException ex) {
            // no views
        }
    }

    // ---------------------------------------------------------------- finding the set

    static Set<String> includes(String blade) {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = INCLUDE.matcher(blade);
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    /** A whole page: it has a layout or is an HTML document (not a piece another page includes). */
    static boolean isPage(String t) {
        return t.contains("@extends") || X_LAYOUT.matcher(t).find() || Pattern.compile("(?i)<html\\b|<body\\b").matcher(t)
                .find();
    }

    private List<String> parents(String view) {
        List<String> out = new ArrayList<>();
        for (Map.Entry<String, String> e : views.entrySet()) {
            if (!e.getKey().equals(view) && includes(e.getValue()).contains(view)) {
                out.add(e.getKey());
            }
        }
        return out;
    }

    public static String folder(String view) {
        int k = view.lastIndexOf('.');
        return k < 0 ? "" : view.substring(0, k);
    }

    /** A theme name from a view: "admin.orders.index" -> "orders"; letters, digits and dashes. */
    public static String nameFor(String view) {
        String[] parts = view.split("\\.");
        String n = parts.length > 1 && Set.of("index", "create", "edit", "show", "form", "_form", "list").contains(
                parts[parts.length - 1]) ? parts[parts.length - 2] : parts[parts.length - 1];
        return slug(n);
    }

    public static String slug(String s) {
        String n = SpecParser.plain(s == null ? "" : s).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
        if (n.isEmpty()) {
            n = "page";
        }
        if (Character.isDigit(n.charAt(0))) {
            n = "t-" + n;
        }
        return n.length() > 40 ? n.substring(0, 40).replaceAll("-+$", "") : n;
    }

    /** The set for the Blade file {@code rel} (path from the project root). */
    public Target target(String rel) {
        String view = PageDuplicator.viewOf(rel);
        if (view.isEmpty() || !views.containsKey(view)) {
            throw new IllegalArgumentException("open a Blade view (a .blade.php file in resources/views) first");
        }
        Target t = new Target();
        t.selected = rel;
        t.css = p.css;
        // the pages: the file itself, or the pages that include it (up to 4 levels up)
        List<String> pages = new ArrayList<>();
        if (isPage(views.get(view))) {
            pages.add(view);
        } else {
            Deque<String[]> q = new ArrayDeque<>();
            q.add(new String[] {view, "0"});
            Set<String> seen = new LinkedHashSet<>();
            while (!q.isEmpty()) {
                String[] cur = q.poll();
                for (String par : parents(cur[0])) {
                    if (!seen.add(par)) {
                        continue;
                    }
                    if (isPage(views.get(par))) {
                        pages.add(par);
                    } else if (Integer.parseInt(cur[1]) < MAX_DEPTH) {
                        q.add(new String[] {par, String.valueOf(Integer.parseInt(cur[1]) + 1)});
                    }
                }
            }
        }
        // a module: the folder holds two or more of index/create/edit/show
        String folder = pages.isEmpty() ? folder(view) : folder(pages.get(0));
        List<String> crud = new ArrayList<>();
        for (String k : List.of("index", "create", "edit", "show")) {
            String v = folder.isEmpty() ? k : folder + "." + k;
            if (views.containsKey(v) && isPage(views.get(v))) {
                crud.add(v);
            }
        }
        boolean samePlace = pages.stream().allMatch(x -> folder(x).equals(folder));
        if (crud.size() >= 2 && samePlace) {
            for (String v : crud) {
                if (!pages.contains(v)) {
                    pages.add(v);
                }
            }
            t.kind = "module";
        } else {
            t.kind = pages.isEmpty() ? "part" : "page";
        }
        if (pages.size() > 1 && !t.kind.equals("module")) {
            t.kind = "module";
        }
        List<String> setViews = new ArrayList<>(pages);
        for (String pg : pages) {
            t.files.add(info(pg, "page"));
        }
        if (pages.isEmpty()) {
            t.files.add(info(view, "part"));
            setViews.add(view);
        }
        // every included file, 4 levels deep
        Deque<String[]> q = new ArrayDeque<>();
        for (String v : new ArrayList<>(setViews)) {
            q.add(new String[] {v, "0"});
        }
        List<String> found = new ArrayList<>();
        Map<String, String> by = new LinkedHashMap<>();
        while (!q.isEmpty() && setViews.size() + found.size() < MAX_FILES) {
            String[] cur = q.poll();
            String text = views.getOrDefault(cur[0], "");
            for (String inc : includes(text)) {
                if (!views.containsKey(inc) || setViews.contains(inc) || found.contains(inc)) {
                    continue;
                }
                found.add(inc);
                by.put(inc, cur[0]);
                if (Integer.parseInt(cur[1]) < MAX_DEPTH) {
                    q.add(new String[] {inc, String.valueOf(Integer.parseInt(cur[1]) + 1)});
                }
            }
        }
        Set<String> inSet = new LinkedHashSet<>(setViews);
        inSet.addAll(found);
        for (String inc : found) {
            boolean shared = parents(inc).stream().anyMatch(x -> !inSet.contains(x));
            FileInfo fi = info(inc, shared ? "shared" : "part");
            fi.includedBy = by.get(inc);
            t.files.add(fi);
        }
        // where each part is included: inside the page's wrapper or not
        for (FileInfo fi : t.files) {
            if (!fi.role.equals("part") || fi.includedBy.isEmpty()) {
                continue;
            }
            FileInfo parent = t.file(TabDuplicator.viewFile(fi.includedBy));
            String ptext = strip(views.getOrDefault(fi.includedBy, ""));
            fi.outside = (parent != null && parent.outside) || includedOutside(ptext, fi.view,
                    parent != null && parent.role.equals("page"));
        }
        // components the files use (they take the theme from the page; not changed)
        Matcher cm = Pattern.compile("<x-([\\w.:-]+)").matcher("");
        for (FileInfo fi : t.files) {
            cm.reset(views.getOrDefault(fi.view, ""));
            while (cm.find()) {
                String c = cm.group(1);
                if (!c.startsWith("slot") && !X_LAYOUT.matcher("<x-" + c + " ").find() && !c.startsWith("aire")
                        && !t.components.contains(c)) {
                    t.components.add(c);
                }
            }
        }
        // a theme already there
        Matcher mk = Pattern.compile("\\{\\{-- jrtheme:([a-z0-9-]+) --\\}\\}|class=\"[^\"]*\\bjrt-(?!page\\b)([a-z0-9-]+)")
                .matcher("");
        for (FileInfo fi : t.files) {
            mk.reset(views.getOrDefault(fi.view, ""));
            if (mk.find()) {
                t.existingName = mk.group(1) != null ? mk.group(1) : mk.group(2);
                break;
            }
        }
        if (!t.existingName.isEmpty()) {
            t.existing = ThemeSpec.fromCss(p.read(cssFile(t.existingName)));
        }
        String main = pages.isEmpty() ? view : pages.get(0);
        t.suggestedName = t.existingName.isEmpty() ? nameFor(t.kind.equals("module") ? folder + ".index" : main)
                : t.existingName;
        t.stack = pages.isEmpty() ? "" : stackOf(views.get(pages.get(0)));
        int pagesN = pages.size();
        int partsN = (int) t.files.stream().filter(f -> f.role.equals("part")).count();
        t.title = (t.kind.equals("module") ? "the module " + (folder.isEmpty() ? main : folder) + " (" + pagesN + " pages"
                : t.kind.equals("page") ? "the page " + main + " (" : "the file " + view + " (no page includes it")
                + (partsN > 0 ? (t.kind.equals("part") ? ", " : t.kind.equals("page") ? "" : ", ") + partsN + " included file"
                + (partsN == 1 ? "" : "s") : t.kind.equals("page") ? "no included files" : "") + ")";
        t.title = t.title.replace("( ", "(").replace("(,", "(");
        return t;
    }

    private FileInfo info(String view, String role) {
        FileInfo f = new FileInfo(TabDuplicator.viewFile(view), view, role);
        String t = views.getOrDefault(view, "");
        Matcher m = MODAL_TAG.matcher(t);
        while (m.find()) {
            if (hasToken(m.group(2), "modal")) {
                f.modals++;
            }
        }
        Matcher d = DIALOG_TAG.matcher(t);
        while (d.find()) {
            f.modals++;
        }
        f.tables = count(t, "(?i)<table\\b");
        f.forms = count(t, "(?i)<form\\b(?![^>]*method=\"dialog\")|Aire::open\\(|<x-aire::form\\b");
        int tabs = TabDuplicator.tabs(t).size();
        f.tabs = tabs > 0 ? tabs : count(t, "role=\"tab\"");
        String rest = t.replaceAll("(?is)<script\\b.*?</script>|<style\\b.*?</style>|\\{\\{--.*?--\\}\\}", "");
        f.scriptsOnly = t.contains("<script") && !Pattern.compile("<[a-zA-Z]").matcher(rest).find();
        return f;
    }

    private static int count(String t, String re) {
        Matcher m = Pattern.compile(re).matcher(t);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    static boolean hasToken(String cls, String token) {
        for (String c : cls.trim().split("\\s+")) {
            if (c.equals(token)) {
                return true;
            }
        }
        return false;
    }

    /** True when the @include of {@code view} in {@code text} is where the page's wrapper does not reach. */
    static boolean includedOutside(String text, String view, boolean parentIsPage) {
        Matcher m = Pattern.compile("@include(?:If|When|Unless|First)?\\s*\\(\\s*(?:\\[\\s*)?(?:[^,()]+,\\s*)?['\"]"
                + Pattern.quote(view) + "['\"]").matcher(text);
        if (!m.find()) {
            return false;
        }
        int at = m.start();
        if (parentIsPage) {
            int[] r = region(text);
            if (at < r[0] || at >= r[1]) {
                return true;
            }
        }
        // inside a @push / @prepend (rendered where the layout's @stack is)
        Matcher pu = PUSH.matcher(text);
        while (pu.find()) {
            if (pu.group(1).equals("section")) {
                continue;
            }
            int end = text.indexOf("@end" + (pu.group(1).startsWith("prepend") ? "prepend" : "push"), pu.end());
            if (pu.group(1).endsWith("Once")) {
                end = text.indexOf("@end" + pu.group(1), pu.end());
            }
            if (end > 0 && at > pu.end() && at < end) {
                return true;
            }
        }
        return false;
    }

    /** The layout's stack for styles: "styles", "css", "head" ...; "" when it has none. */
    String stackOf(String page) {
        String layout = "";
        Matcher e = Pattern.compile("@extends\\s*\\(\\s*['\"]([\\w./-]+)['\"]").matcher(page);
        Matcher x = X_LAYOUT.matcher(page);
        if (e.find()) {
            layout = views.getOrDefault(e.group(1), "");
        } else if (x.find()) {
            String n = x.group(1).replace(':', '.');
            String base = n.replaceFirst("-layout$", "");
            for (String v : List.of("components." + n, "layouts." + base, "components.layouts." + base, n)) {
                if (views.containsKey(v)) {
                    layout = views.get(v);
                    break;
                }
            }
        }
        Matcher s = Pattern.compile("@stack\\s*\\(\\s*['\"]((?:page-)?(?:styles?|css|stylesheets|head))['\"]").matcher(layout);
        return s.find() ? s.group(1) : "";
    }

    public static String cssFile(String name) {
        return "public/css/jrtheme-" + name + ".css";
    }

    // ---------------------------------------------------------------- the page's wrapper

    private static int lineStart(String s, int i) {
        return i <= 0 ? 0 : s.lastIndexOf('\n', i - 1) + 1;
    }

    private static int nextLineStart(String s, int i) {
        int k = s.indexOf('\n', i);
        return k < 0 ? s.length() : k + 1;
    }

    /** The index after the '>' of the tag that starts at {@code start} (quotes and {{ }} skipped). */
    static int tagEnd(String s, int start) {
        char q = 0;
        for (int k = start + 1; k < s.length(); k++) {
            char c = s.charAt(k);
            if (q != 0) {
                if (c == q) {
                    q = 0;
                }
            } else if (c == '"' || c == '\'') {
                q = c;
            } else if (c == '{' && s.startsWith("{{", k)) {
                int z = s.indexOf("}}", k);
                k = z < 0 ? s.length() : z + 1;
            } else if (c == '>') {
                return k + 1;
            }
        }
        return s.length();
    }

    /**
     * Where a page's wrapper goes: {open, close} as line starts. The content section of @extends pages, the inside of
     * an &lt;x-...-layout&gt; component (after its named slots), the &lt;body&gt;, or the whole file.
     */
    static int[] region(String t) {
        Matcher m = SECTION.matcher(t);
        Matcher chosen = null;
        int chosenStart = -1;
        int chosenEnd = -1;
        while (m.find()) {
            String n = m.group(1);
            if (n.equals("title") || n.startsWith("meta") || n.equals("scripts") || n.equals("styles") || n.equals("css")
                    || n.equals("js")) {
                continue;
            }
            Matcher end = SECTION_END.matcher(t);
            if (!end.find(m.end())) {
                continue;
            }
            if (chosen == null || n.equals("content")) {
                chosen = m;
                chosenStart = m.end();
                chosenEnd = end.start();
                if (n.equals("content")) {
                    break;
                }
            }
        }
        if (chosen != null) {
            return new int[] {nextLineStart(t, chosenStart), lineStart(t, chosenEnd)};
        }
        Matcher x = X_LAYOUT.matcher(t);
        if (x.find()) {
            int pos = tagEnd(t, x.start());
            int afterTag = pos;
            while (true) {
                int k = pos;
                while (k < t.length() && Character.isWhitespace(t.charAt(k))) {
                    k++;
                }
                if (t.startsWith("<x-slot", k)) {
                    Matcher close = Pattern.compile("</x-slot[^>]*>").matcher(t);
                    if (!close.find(k)) {
                        break;
                    }
                    pos = close.end();
                    afterTag = pos;
                } else {
                    break;
                }
            }
            int closeAt = t.lastIndexOf("</x-" + x.group(1));
            if (closeAt > afterTag) {
                return new int[] {nextLineStart(t, afterTag - 1), lineStart(t, closeAt)};
            }
        }
        Matcher body = Pattern.compile("(?i)<body\\b").matcher(t);
        if (body.find()) {
            int closeAt = t.toLowerCase(Locale.ROOT).lastIndexOf("</body>");
            if (closeAt > body.end()) {
                return new int[] {nextLineStart(t, tagEnd(t, body.start()) - 1), lineStart(t, closeAt)};
            }
        }
        return new int[] {0, t.length()};
    }

    private static String eol(String t) {
        return t.contains("\r\n") ? "\r\n" : "\n";
    }

    private static String indentAt(String t, int from, int to) {
        int k = from;
        while (k < to) {
            int e = t.indexOf('\n', k);
            if (e < 0 || e > to) {
                e = to;
            }
            String line = t.substring(k, e);
            if (!line.isBlank()) {
                int n = 0;
                while (n < line.length() && (line.charAt(n) == ' ' || line.charAt(n) == '\t')) {
                    n++;
                }
                return line.substring(0, n);
            }
            k = e + 1;
        }
        return "";
    }

    /** The file without any theme of the Style expert (wrappers and theme classes taken out). */
    public static String strip(String t) {
        String out = MARK_OPEN.matcher(t).replaceAll("");
        out = MARK_CLOSE.matcher(out).replaceAll("");
        out = out.replaceAll("(<dialog\\b[^>]*?) class=\"jrt-[a-z0-9-]+\"", "$1");
        Pattern tok = Pattern.compile("(class\\s*=\\s*\"[^\"]*?)\\s+jrt-(?!page\\b)[a-z0-9-]+(?=[\\s\"])");
        String prev;
        do {
            prev = out;
            out = tok.matcher(out).replaceAll("$1");
        } while (!out.equals(prev));
        return out;
    }

    /** The theme's class on every modal root (Bootstrap .modal, &lt;dialog&gt;) of the text. */
    static String tagModals(String t, String scope) {
        StringBuilder b = new StringBuilder();
        Matcher m = MODAL_TAG.matcher(t);
        int last = 0;
        while (m.find()) {
            if (hasToken(m.group(2), "modal") && !hasToken(m.group(2), scope)) {
                int clsEnd = m.end(2);
                b.append(t, last, clsEnd).append(' ').append(scope);
                last = clsEnd;
            }
        }
        b.append(t.substring(last));
        String out = b.toString();
        b = new StringBuilder();
        Matcher d = DIALOG_TAG.matcher(out);
        last = 0;
        while (d.find()) {
            int end = tagEnd(out, d.start());
            String tag = out.substring(d.start(), end);
            Matcher c = Pattern.compile("\\bclass\\s*=\\s*\"([^\"]*)\"").matcher(tag);
            if (c.find()) {
                if (!hasToken(c.group(1), scope)) {
                    int at = d.start() + c.end(1);
                    b.append(out, last, at).append(' ').append(scope);
                    last = at;
                }
            } else {
                int at = d.start() + "<dialog".length();
                b.append(out, last, at).append(" class=\"").append(scope).append('"');
                last = at;
            }
        }
        b.append(out.substring(last));
        return b.toString();
    }

    private static String link(String name, String hash, String stack, String ind, String eol) {
        String tag = "<link rel=\"stylesheet\" href=\"{{ asset('css/jrtheme-" + name + ".css') }}?v=" + hash + "\">";
        if (!stack.isEmpty()) {
            return ind + "@push('" + stack + "')" + eol + ind + tag + eol + ind + "@endpush" + eol;
        }
        return ind + "@once" + eol + ind + tag + eol + ind + "@endonce" + eol;
    }

    /** {@code t} (without a theme) with the wrapper of theme {@code name} around {@code [open, close)}. */
    static String wrap(String t, int open, int close, String name, boolean page, String hash, String stack) {
        String eol = eol(t);
        String ind = indentAt(t, open, close);
        StringBuilder b = new StringBuilder();
        b.append(t, 0, open);
        b.append(ind).append("{{-- jrtheme:").append(name).append(" --}}").append(eol);
        b.append(link(name, hash, stack, ind, eol));
        b.append(ind).append("<div class=\"").append(ThemeCss.scope(name)).append(page ? " jrt-page" : "").append("\">")
                .append(eol);
        String mid = t.substring(open, close);
        b.append(mid);
        if (!mid.isEmpty() && !mid.endsWith("\n")) {
            b.append(eol);
        }
        b.append(ind).append("</div>{{-- /jrtheme:").append(name).append(" --}}").append(eol);
        b.append(t.substring(close));
        return b.toString();
    }

    /** A piece whose first element cannot sit inside a &lt;div&gt; (a table row, a list item, an option). */
    static boolean unwrappable(String t) {
        Matcher m = Pattern.compile("<([a-zA-Z][\\w-]*)").matcher(t.replaceAll("(?s)\\{\\{--.*?--\\}\\}", ""));
        return m.find() && Set.of("tr", "td", "th", "tbody", "thead", "tfoot", "li", "option", "optgroup", "dt", "dd",
                "col", "colgroup", "caption").contains(m.group(1).toLowerCase(Locale.ROOT));
    }

    // ---------------------------------------------------------------- the changes

    /** The changes of a plan: the stylesheet and the Blade files (each shown for review). */
    public List<Change> changes(Target t, Plan plan, List<String> notes) {
        List<Change> out = new ArrayList<>();
        String name = slug(plan.name);
        String scope = ThemeCss.scope(name);
        String css = plan.remove ? "" : ThemeCss.css(name, plan.spec);
        String hash = String.format(Locale.ROOT, "%08x", css.hashCode());
        List<FileInfo> files = new ArrayList<>();
        for (FileInfo f : t.files) {
            if (plan.onlySelected ? f.rel.equals(t.selected) : !f.role.equals("shared")) {
                files.add(f);
            }
        }
        for (FileInfo f : files) {
            String before = p.read(f.rel);
            String after = strip(before);
            if (!plan.remove) {
                boolean selectedAlone = plan.onlySelected && f.rel.equals(t.selected);
                if (f.role.equals("page")) {
                    int[] r = region(after);
                    after = wrap(after, r[0], r[1], name, true, hash, plan.onlySelected ? stackOf(after) : t.stack);
                } else if ((f.outside || selectedAlone || t.kind.equals("part")) && !f.scriptsOnly) {
                    if (unwrappable(after)) {
                        notes.add(f.label() + " starts with a table row or list item, so it gets no wrapper: it takes the "
                                + "theme from the page it is in.");
                    } else {
                        after = wrap(after, 0, after.length(), name, false, hash, "");
                    }
                }
                if (!f.scriptsOnly) {
                    after = tagModals(after, scope);
                }
            }
            if (!after.equals(before)) {
                out.add(Change.edit(f.rel, before, after, plan.remove ? "Takes the theme away"
                        : f.role.equals("page") ? "Puts the page's content inside the theme's class and links its stylesheet"
                        : f.modals > 0 ? "Gives its modals the theme's class" : "Wraps it in the theme's class (it is "
                        + "shown outside the page's wrapper)"));
            }
        }
        if (!plan.remove) {
            String rel = cssFile(name);
            String old = p.read(rel);
            if (old.isEmpty() && !p.exists(rel)) {
                out.add(0, Change.create(rel, css, "The theme's stylesheet (made from your settings)"));
            } else if (!old.equals(css)) {
                out.add(0, Change.edit(rel, old, css, "The theme's stylesheet, made again from your settings"));
            }
            if (!t.existingName.isEmpty() && !t.existingName.equals(name)) {
                notes.add("The old theme " + t.existingName + " is taken out of these files. " + cssFile(t.existingName)
                        + " stays; delete it if no other page uses it.");
            }
        } else {
            notes.add(cssFile(name) + " stays; delete it if no other page uses it.");
        }
        long shared = t.files.stream().filter(f -> f.role.equals("shared")).count();
        if (shared > 0 && !plan.onlySelected) {
            notes.add(shared + " included file" + (shared == 1 ? " is" : "s are") + " also used by other pages, so "
                    + (shared == 1 ? "it is" : "they are") + " not changed: inside these pages they take the theme anyway.");
        }
        if (!plan.remove && plan.spec.googleFonts && !ThemeCss.fontsUrl(plan.spec).isEmpty()) {
            notes.add("The font comes from Google Fonts (visitors' browsers download it from fonts.googleapis.com). "
                    + "Choose a system font in the wizard to keep everything on your server.");
        }
        return out;
    }

    /** The message of the result: what the theme is and what changes. */
    public static String describe(Target t, Plan plan) {
        if (plan.remove) {
            return "The theme " + plan.name + " is taken out of " + t.title + ". The files go back to how they were "
                    + "before the theme (only the theme's lines and classes are removed).";
        }
        ThemeSpec s = plan.spec;
        ThemeSpec.Preset pr = ThemeSpec.preset(s.preset);
        StringBuilder b = new StringBuilder();
        b.append("Theme \"").append(plan.name).append("\" for ")
                .append(plan.onlySelected ? "only " + t.selected.replaceFirst("^resources/views/", "") : t.title)
                .append(" (no AI):\n\n");
        b.append("- Look: ").append(pr.label).append(", ").append(s.mode).append(", main color ").append(s.primary)
                .append(", accent ").append(s.accent).append(", ").append(s.neutral).append(" grays\n");
        b.append("- Font: ").append(s.bodyFont().label);
        if (!s.headingFont.equals("same")) {
            b.append(", titles in ").append(s.titleFont().label);
        }
        b.append(", ").append(s.size).append(" px\n");
        b.append("- Shape: ").append(s.radius).append(" corners, ").append(s.density).append(" spacing, ").append(s.shadow)
                .append(" shadows; ").append(s.inputs).append(" inputs, ").append(s.buttons).append(" buttons\n");
        b.append("- Tables: ").append(s.table).append(" rows, ").append(s.header).append(" header; tabs: ").append(s.tabs)
                .append("; modals: ").append(s.modal).append('\n');
        int modals = t.count(f -> f.modals);
        int tables = t.count(f -> f.tables);
        int forms = t.count(f -> f.forms);
        int tabs = t.count(f -> f.tabs);
        if (!plan.onlySelected && modals + tables + forms + tabs > 0) {
            List<String> l = new ArrayList<>();
            if (forms > 0) {
                l.add(forms + " form" + (forms == 1 ? "" : "s"));
            }
            if (tabs > 0) {
                l.add(tabs + " tabs");
            }
            if (tables > 0) {
                l.add(tables + " table" + (tables == 1 ? "" : "s"));
            }
            if (modals > 0) {
                l.add(modals + " modal" + (modals == 1 ? "" : "s"));
            }
            b.append("- Styled the same way: ").append(String.join(", ", l)).append('\n');
        }
        b.append("\nThe stylesheet is ").append(cssFile(plan.name)).append("; only elements inside class=\"")
                .append(ThemeCss.scope(plan.name)).append("\" change, so the rest of the app keeps its look. ")
                .append("Run the wizard again to change the theme (your settings are kept), or choose Remove the theme.");
        return b.toString();
    }

    /** "style this module", "give the form a modern look", "cambia el estilo / los colores": a request for this tool. */
    public static boolean asked(String request) {
        String t = SpecParser.plain(request == null ? "" : request).toLowerCase(Locale.ROOT);
        return Pattern.compile("\\b(style|restyle|theme|re-?skin|skin|look|colou?rs?|fonts?|estilo|estiliza\\w*|tema|"
                + "apariencia|aspecto|colores|fuente|tipografia|look and feel)\\b").matcher(t).find()
                && Pattern.compile("\\b(module|modulo|form|formulario|modal|page|pagina|view|vista|screen|pantalla|this|"
                + "este|esta|blade|dialog|tabs?|apply|aplica\\w*|give|dale|dar|make|haz|change|cambia\\w*|"
                + "modern\\w*|moderno|new|nuevo)\\b").matcher(t).find()
                && !Pattern.compile("\\b(field|campo|column|columna|migration|route|ruta|test|controller|controlador|crud|model|modelo|api|"
                + "relationship|relacion|seeder|factory|policy)\\b")
                .matcher(t).find();
    }
}
