// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com>
// Website: https://microrepair.net | GitHub: https://github.com/jorodriguezpr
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
package net.microrepair.jrnetbeanspilot;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finds the project files related to the file being edited (for a Laravel view: the controllers that
 * render it, the views that extend or include it, its components, the models those controllers use, the
 * routes...), a compact file list of the project, and packs it all into a size budget.
 * Plain java.nio, no NetBeans API (unit tested in ProjectContextTest).
 */
public final class ProjectContext {

    /** Folders never scanned or listed. */
    static final Set<String> SKIP_DIRS = Set.of("vendor", "node_modules", ".git", ".svn", ".idea", "nbproject",
            "storage", "bootstrap", "target", "build", "dist", ".cache", "coverage", ".vscode", "public/build",
            "public/vendor", "public/hot");
    /** Files larger than this are not read for relations. */
    static final long MAX_SCAN_BYTES = 300_000;

    /** A related file. */
    public static final class Item {
        /** Project-relative, '/' separators. */
        public final String path;
        public final String reason;
        /** 1 = directly related, 2 = related through another related file. */
        public final int hop;
        public final long size;

        Item(String path, String reason, int hop, long size) {
            this.path = path;
            this.reason = reason;
            this.hop = hop;
            this.size = size;
        }

        @Override
        public String toString() {
            return path + " (" + reason + ")";
        }
    }

    /** What goes into one question. */
    public static final class Packed {
        public final List<AgentProtocol.SentFile> files = new ArrayList<>();
        public final List<String> omitted = new ArrayList<>();
        public int chars;
    }

    private final Path root;
    private final boolean laravel;
    private List<String> allFiles;
    private final Map<String, String> textCache = new HashMap<>();

    public ProjectContext(Path root) {
        this.root = root.toAbsolutePath().normalize();
        this.laravel = isLaravel(this.root);
    }

    public Path root() {
        return root;
    }

    public boolean isLaravel() {
        return laravel;
    }

    /** "Laravel" or "". */
    public String framework() {
        return laravel ? "Laravel" : "";
    }

    // ------------------------------------------------------------------ root / framework

    /** The nearest folder above {@code file} that looks like a project root, or the file's folder. */
    public static Path findRoot(Path file) {
        Path start = Files.isDirectory(file) ? file : file.getParent();
        Path best = null;
        for (Path d = start; d != null; d = d.getParent()) {
            if (Files.isRegularFile(d.resolve("artisan")) || Files.isDirectory(d.resolve("nbproject"))
                    || Files.isDirectory(d.resolve(".git"))) {
                return d;
            }
            if (best == null && (Files.isRegularFile(d.resolve("composer.json")) || Files.isRegularFile(d.resolve("package.json"))
                    || Files.isRegularFile(d.resolve("pom.xml")))) {
                best = d;
            }
        }
        return best != null ? best : start;
    }

    public static boolean isLaravel(Path root) {
        Path composer = root.resolve("composer.json");
        if (!Files.isRegularFile(root.resolve("artisan")) || !Files.isRegularFile(composer)) {
            return false;
        }
        try {
            return Files.readString(composer, StandardCharsets.UTF_8).contains("laravel/framework");
        } catch (IOException e) {
            return false;
        }
    }

    /** Project-relative '/' path of an absolute file, or null when outside the project. */
    public String relative(Path file) {
        Path f = file.toAbsolutePath().normalize();
        if (!f.startsWith(root)) {
            return null;
        }
        return root.relativize(f).toString().replace('\\', '/');
    }

    // ------------------------------------------------------------------ file list

    /** Every project file (relative paths, sorted), skipping vendor, node_modules, storage... */
    public synchronized List<String> files() {
        if (allFiles != null) {
            return allFiles;
        }
        List<String> out = new ArrayList<>();
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                    if (dir.equals(root)) {
                        return FileVisitResult.CONTINUE;
                    }
                    String rel = root.relativize(dir).toString().replace('\\', '/');
                    String name = dir.getFileName().toString();
                    if (SKIP_DIRS.contains(rel) || SKIP_DIRS.contains(name) || (name.startsWith(".") && !name.equals(".github"))) {
                        return FileVisitResult.SKIP_SUBTREE;
                    }
                    return out.size() > 20000 ? FileVisitResult.TERMINATE : FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    out.add(root.relativize(file).toString().replace('\\', '/'));
                    return FileVisitResult.CONTINUE;
                }

                @Override
                public FileVisitResult visitFileFailed(Path file, IOException exc) {
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) {
        }
        out.sort(null);
        allFiles = out;
        return out;
    }

    public boolean exists(String rel) {
        return rel != null && Files.isRegularFile(root.resolve(rel));
    }

    /** The file's text (cached), or "" when missing / too big / unreadable. */
    public String read(String rel) {
        return textCache.computeIfAbsent(rel, r -> {
            Path p = root.resolve(r);
            try {
                if (!Files.isRegularFile(p) || Files.size(p) > MAX_SCAN_BYTES) {
                    return "";
                }
                return Files.readString(p, StandardCharsets.UTF_8).replace("\r\n", "\n");
            } catch (IOException | RuntimeException e) {
                return "";
            }
        });
    }

    public long size(String rel) {
        try {
            return Files.size(root.resolve(rel));
        } catch (IOException e) {
            return 0;
        }
    }

    /**
     * A compact list of the project's files, grouped by folder ("folder: a.php, b.php"), at most
     * {@code maxChars} characters. Laravel: the app, routes, views, migrations, config, tests folders.
     */
    public String tree(int maxChars) {
        Map<String, List<String>> byDir = new TreeMap<>();
        for (String f : files()) {
            if (!treeWorthy(f)) {
                continue;
            }
            int slash = f.lastIndexOf('/');
            String dir = slash < 0 ? "." : f.substring(0, slash);
            byDir.computeIfAbsent(dir, k -> new ArrayList<>()).add(slash < 0 ? f : f.substring(slash + 1));
        }
        StringBuilder b = new StringBuilder();
        int dirsLeft = byDir.size();
        for (Map.Entry<String, List<String>> e : byDir.entrySet()) {
            String line = e.getKey() + "/: " + String.join(", ", e.getValue());
            if (line.length() > 400) {
                line = line.substring(0, 380) + "... (" + e.getValue().size() + " files)";
            }
            if (b.length() + line.length() + 1 > maxChars) {
                b.append("... (").append(dirsLeft).append(" more folders)\n");
                break;
            }
            b.append(line).append('\n');
            dirsLeft--;
        }
        return b.toString();
    }

    private boolean treeWorthy(String f) {
        String l = f.toLowerCase(Locale.ROOT);
        if (l.endsWith(".lock") || l.endsWith(".map") || l.endsWith(".min.js") || l.endsWith(".min.css") || l.endsWith(".log")
                || l.matches(".*\\.(png|jpe?g|gif|svg|ico|webp|woff2?|ttf|eot|pdf|zip|gz|jar|class|exe|dll|mp4|mp3)$")) {
            return false;
        }
        if (!laravel) {
            return true;
        }
        return l.startsWith("app/") || l.startsWith("routes/") || l.startsWith("resources/views/")
                || l.startsWith("resources/js/") || l.startsWith("resources/css/") || l.startsWith("database/migrations/")
                || l.startsWith("database/seeders/") || l.startsWith("database/factories/") || l.startsWith("config/")
                || l.startsWith("tests/") || !l.contains("/");
    }

    // ------------------------------------------------------------------ relations

    private static final Pattern VIEW_CALL = Pattern.compile(
            "(?:\\bview|View::make|View::first|->view|Route::view|@extends|@include(?:If|When|Unless|First)?|@component|@each|@livewire)"
            + "\\s*\\(\\s*(?:(?:['\"][^'\"]*['\"]|[^'\"()]*?)\\s*,\\s*)?['\"]([\\w.:-]+)['\"]");
    private static final Pattern X_COMPONENT = Pattern.compile("<x-([\\w.:-]+)");
    private static final Pattern LIVEWIRE_TAG = Pattern.compile("<livewire:([\\w.-]+)");
    private static final Pattern USE_CLASS = Pattern.compile("(?m)^\\s*use\\s+([A-Z][\\w\\\\]+)(?:\\s+as\\s+\\w+)?\\s*;");
    private static final Pattern CONTROLLER_REF = Pattern.compile("([A-Z]\\w*Controller)::class|['\"]([A-Z]\\w*Controller)@");
    private static final Pattern TABLE_PROP = Pattern.compile("protected\\s+\\$table\\s*=\\s*['\"](\\w+)['\"]");
    private static final Pattern REL_INCLUDE = Pattern.compile("(?:require|include)(?:_once)?\\s*\\(?\\s*(?:__DIR__\\s*\\.\\s*)?['\"]([^'\"]+\\.php)['\"]");
    private static final Pattern JS_IMPORT = Pattern.compile("(?:import\\s[^'\"]*?from\\s*|import\\s*\\(\\s*|require\\s*\\(\\s*)['\"](\\.{1,2}/[^'\"]+)['\"]");

    /**
     * Files related to {@code current} (project-relative), most relevant first, at most {@code max}.
     */
    public List<Item> related(String current, int max) {
        Map<String, Item> out = new LinkedHashMap<>();
        if (current == null) {
            return new ArrayList<>();
        }
        if (laravel) {
            laravelRelated(current, out);
        }
        genericRelated(current, out, 1);
        out.remove(current);
        List<Item> list = new ArrayList<>(out.values());
        list.sort((a, b) -> Integer.compare(a.hop, b.hop));
        return list.size() > max ? new ArrayList<>(list.subList(0, max)) : list;
    }

    private void add(Map<String, Item> out, String path, String reason, int hop) {
        if (path == null || out.containsKey(path) || !exists(path)) {
            return;
        }
        out.put(path, new Item(path, reason, hop, size(path)));
    }

    private void laravelRelated(String cur, Map<String, Item> out) {
        String text = read(cur);
        if (cur.startsWith("resources/views/") && cur.endsWith(".blade.php")) {
            String name = viewName(cur);
            // who uses this view
            Pattern quoted = Pattern.compile("['\"]" + Pattern.quote(name) + "['\"]");
            Pattern component = name.startsWith("components.")
                    ? Pattern.compile("<x-" + Pattern.quote(name.substring("components.".length())) + "[\\s/>]") : null;
            for (String f : files()) {
                if (f.equals(cur) || !f.endsWith(".php")) {
                    continue;
                }
                boolean isCtl = f.startsWith("app/Http/Controllers/") || f.startsWith("app/Livewire/") || f.startsWith("app/View/");
                boolean isRoute = f.startsWith("routes/");
                boolean isView = f.startsWith("resources/views/");
                if (!isCtl && !isRoute && !isView && !f.startsWith("app/")) {
                    continue;
                }
                String t = read(f);
                boolean hit = quoted.matcher(t).find();
                if (!hit && component != null && isView) {
                    hit = component.matcher(t).find();
                }
                if (!hit) {
                    continue;
                }
                if (isCtl) {
                    add(out, f, "renders this view", 1);
                } else if (isRoute) {
                    add(out, f, "route for this view", 1);
                } else if (isView) {
                    if (t.matches("(?s).*@extends\\s*\\(\\s*['\"]" + Pattern.quote(name) + "['\"].*")) {
                        add(out, f, "extends this layout", 1);
                    } else if (component != null && component.matcher(t).find()) {
                        add(out, f, "uses this component", 1);
                    } else {
                        add(out, f, "includes this view", 1);
                    }
                } else {
                    add(out, f, "refers to this view", 1);
                }
            }
            // what this view uses
            viewRefs(text, out, 1);
            // models of the controllers that render it
            for (Item it : new ArrayList<>(out.values())) {
                if ("renders this view".equals(it.reason)) {
                    phpUses(it.path, out, 2, "used by " + baseName(it.path));
                }
            }
        } else if (cur.startsWith("app/Http/Controllers/")) {
            Matcher m = VIEW_CALL.matcher(text);
            while (m.find()) {
                add(out, viewPath(m.group(1)), "view it renders", 1);
            }
            phpUses(cur, out, 1, null);
            String cls = baseName(cur);
            for (String f : files()) {
                if (f.startsWith("routes/") && read(f).contains(cls)) {
                    add(out, f, "routes to this controller", 1);
                }
            }
        } else if (cur.startsWith("app/Models/")) {
            String cls = baseName(cur);
            String fqcn = "App\\Models\\" + cls;
            for (String f : files()) {
                if (f.startsWith("app/Http/Controllers/") && read(f).contains(fqcn)) {
                    add(out, f, "uses this model", 1);
                }
            }
            String table = tableOf(text, cls);
            Pattern schema = Pattern.compile("Schema::(?:create|table)\\s*\\(\\s*['\"]" + Pattern.quote(table) + "['\"]");
            for (String f : files()) {
                if (f.startsWith("database/migrations/") && schema.matcher(read(f)).find()) {
                    add(out, f, "migration for table " + table, 1);
                }
            }
            add(out, "database/factories/" + cls + "Factory.php", "factory", 1);
            add(out, "app/Policies/" + cls + "Policy.php", "policy", 1);
            phpUses(cur, out, 2, null);
        } else if (cur.startsWith("routes/")) {
            Matcher m = CONTROLLER_REF.matcher(text);
            while (m.find()) {
                String cls = m.group(1) != null ? m.group(1) : m.group(2);
                for (String f : files()) {
                    if (f.startsWith("app/Http/Controllers/") && f.endsWith("/" + cls + ".php")) {
                        add(out, f, "controller in these routes", 1);
                    }
                }
            }
            Matcher v = VIEW_CALL.matcher(text);
            while (v.find()) {
                add(out, viewPath(v.group(1)), "view in these routes", 1);
            }
        } else if (cur.startsWith("app/Livewire/") || cur.startsWith("app/View/Components/")) {
            Matcher m = VIEW_CALL.matcher(text);
            while (m.find()) {
                add(out, viewPath(m.group(1)), "view it renders", 1);
            }
            phpUses(cur, out, 1, null);
        } else if (cur.endsWith(".php")) {
            phpUses(cur, out, 1, null);
        }
    }

    /** Views and components a blade file uses. */
    private void viewRefs(String text, Map<String, Item> out, int hop) {
        Matcher m = VIEW_CALL.matcher(text);
        while (m.find()) {
            String ref = m.group(1);
            String p = viewPath(ref);
            if (p != null) {
                String reason = m.group(0).contains("@extends") ? "layout this view extends" : "view used here";
                add(out, p, reason, hop);
            } else {
                add(out, "app/Livewire/" + studly(ref) + ".php", "Livewire component used here", hop);
            }
        }
        Matcher x = X_COMPONENT.matcher(text);
        while (x.find()) {
            String n = x.group(1);
            if (n.contains("::")) {
                continue; // package component
            }
            add(out, "resources/views/components/" + n.replace('.', '/') + ".blade.php", "component used here", hop);
            add(out, "app/View/Components/" + studly(n) + ".php", "component class used here", hop);
        }
        Matcher l = LIVEWIRE_TAG.matcher(text);
        while (l.find()) {
            add(out, "app/Livewire/" + studly(l.group(1)) + ".php", "Livewire component used here", hop);
        }
    }

    /** App\... classes a PHP file imports (PSR-4 "App\" = app/). */
    private void phpUses(String file, Map<String, Item> out, int hop, String reasonOverride) {
        Matcher m = USE_CLASS.matcher(read(file));
        while (m.find()) {
            String p = psr4(m.group(1));
            if (p == null) {
                continue;
            }
            String reason = reasonOverride;
            if (reason == null) {
                reason = p.startsWith("app/Models/") ? "model it uses" : p.startsWith("app/Http/Requests/") ? "form request it uses"
                        : "class it uses";
            } else if (p.startsWith("app/Models/")) {
                reason = "model " + reasonOverride;
            } else {
                continue; // second hop: only models
            }
            add(out, p, reason, hop);
        }
    }

    /** Relative includes (PHP) and relative imports (JS/TS) of any project. */
    private void genericRelated(String cur, Map<String, Item> out, int hop) {
        String text = read(cur);
        Path dir = root.resolve(cur).getParent();
        Matcher m = REL_INCLUDE.matcher(text);
        while (m.find()) {
            String rel = relative(dir.resolve(m.group(1)));
            add(out, rel, "included here", hop);
        }
        if (cur.matches(".*\\.(js|mjs|ts|tsx|jsx|vue)$")) {
            Matcher j = JS_IMPORT.matcher(text);
            while (j.find()) {
                String base = relative(dir.resolve(j.group(1)));
                if (base == null) {
                    continue;
                }
                for (String ext : new String[]{"", ".js", ".ts", ".vue", ".jsx", ".tsx", "/index.js", "/index.ts"}) {
                    if (exists(base + ext)) {
                        add(out, base + ext, "imported here", hop);
                        break;
                    }
                }
            }
        }
        if (!laravel && cur.endsWith(".php")) {
            Matcher u = USE_CLASS.matcher(text);
            Map<String, String> map = psr4Map();
            while (u.find()) {
                String cls = u.group(1);
                for (Map.Entry<String, String> e : map.entrySet()) {
                    if (cls.startsWith(e.getKey())) {
                        add(out, e.getValue() + cls.substring(e.getKey().length()).replace('\\', '/') + ".php", "class it uses", hop);
                    }
                }
            }
        }
    }

    /** composer.json autoload psr-4 prefixes ("App\" -> "app/"). */
    private Map<String, String> psr4Map() {
        Map<String, String> map = new LinkedHashMap<>();
        String c = read("composer.json");
        Matcher block = Pattern.compile("\"psr-4\"\\s*:\\s*\\{([^}]*)\\}").matcher(c);
        while (block.find()) {
            Matcher e = Pattern.compile("\"([^\"]+)\"\\s*:\\s*\"([^\"]*)\"").matcher(block.group(1));
            while (e.find()) {
                String prefix = e.group(1).replace("\\\\", "\\");
                String dir = e.group(2);
                map.put(prefix, dir.isEmpty() || dir.endsWith("/") ? dir : dir + "/");
            }
        }
        return map;
    }

    // ------------------------------------------------------------------ @mentions, notes, error paths

    /**
     * The project file an "@name" in a question means: a project path, a Laravel view name
     * (layouts.app), or a file name with or without extension (ProductController, web.php).
     * Null when nothing or more than one file matches.
     */
    public String resolveMention(String token) {
        String t = token.replaceAll("^@+", "").replaceAll("[.,;:!?)]+$", "");
        if (t.isEmpty()) {
            return null;
        }
        String safe = AgentProtocol.safePath(t);
        if (safe != null && exists(safe)) {
            return safe;
        }
        if (laravel && t.matches("[\\w-]+(\\.[\\w-]+)+") && !t.matches(".*\\.(php|js|ts|css|json|vue|md|xml|sql|env)$")) {
            String v = viewPath(t);
            if (exists(v)) {
                return v;
            }
        }
        String lower = t.toLowerCase(Locale.ROOT);
        List<String> hits = new ArrayList<>();
        for (String f : files()) {
            String name = f.substring(f.lastIndexOf('/') + 1).toLowerCase(Locale.ROOT);
            String bare = name.endsWith(".blade.php") ? name.substring(0, name.length() - 10)
                    : name.contains(".") ? name.substring(0, name.lastIndexOf('.')) : name;
            if (name.equals(lower) || bare.equals(lower) || f.toLowerCase(Locale.ROOT).endsWith("/" + lower)) {
                hits.add(f);
            }
        }
        if (hits.size() > 1) {
            // prefer app/ over tests/ and others
            List<String> app = hits.stream().filter(h -> h.startsWith("app/") || h.startsWith("resources/") || h.startsWith("routes/")).toList();
            if (app.size() == 1) {
                return app.get(0);
            }
        }
        return hits.size() == 1 ? hits.get(0) : null;
    }

    /** "@tokens" of a question (everything after '@' up to a space). */
    public static List<String> mentions(String request) {
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("(?<![\\w@])@([\\w./-]+)").matcher(request);
        while (m.find()) {
            String t = m.group(1).replaceAll("[.,;:!?)]+$", "");
            if (!t.isEmpty()) {
                out.add(t);
            }
        }
        return out;
    }

    public static final String NOTES = ".jrpilot/notes.md";

    /** The project notes (.jrpilot/notes.md), "" when there are none. */
    public String notes() {
        return exists(NOTES) ? readFull(NOTES) : "";
    }

    /**
     * Project files named in an error message or stack trace ("/full/path/app/X.php:12",
     * "app/X.php on line 3", "resources/views/a.blade.php").
     */
    public List<String> pathsInText(String text) {
        Set<String> out = new java.util.LinkedHashSet<>();
        String rootFwd = root.toString().replace('\\', '/');
        Matcher m = Pattern.compile("([A-Za-z]:)?[\\w./\\\\-]+\\.(?:php|js|ts|vue|css|json)").matcher(text);
        while (m.find()) {
            String p = m.group().replace('\\', '/');
            int at = p.toLowerCase(Locale.ROOT).indexOf(rootFwd.toLowerCase(Locale.ROOT));
            if (at >= 0) {
                p = p.substring(at + rootFwd.length()).replaceAll("^/+", "");
            }
            String safe = AgentProtocol.safePath(p);
            if (safe != null && exists(safe)) {
                out.add(safe);
            } else {
                // compiled blade views and absolute paths of another checkout: match by the tail
                for (String f : files()) {
                    if (p.endsWith("/" + f)) {
                        out.add(f);
                        break;
                    }
                }
            }
        }
        return new ArrayList<>(out);
    }

    // ------------------------------------------------------------------ Laravel facts

    private static final Pattern SCHEMA = Pattern.compile("Schema::(create|table)\\s*\\(\\s*['\"](\\w+)['\"]");
    private static final Pattern COLUMN = Pattern.compile("\\$table->(\\w+)\\(\\s*(?:['\"](\\w+)['\"])?");
    private static final Pattern DROP = Pattern.compile("\\$table->dropColumn\\(\\s*\\[?([^)\\]]*)");
    private static final Pattern RENAME = Pattern.compile("\\$table->renameColumn\\(\\s*['\"](\\w+)['\"]\\s*,\\s*['\"](\\w+)['\"]");

    /** Table -> columns ("name string"), built from the migrations' up() methods in date order. */
    public Map<String, Map<String, String>> tables() {
        Map<String, Map<String, String>> tables = new TreeMap<>();
        for (String f : files()) {
            if (!f.startsWith("database/migrations/") || !f.endsWith(".php")) {
                continue;
            }
            String t = read(f);
            int down = t.indexOf("function down");
            if (down > 0) {
                t = t.substring(0, down);
            }
            Matcher s = SCHEMA.matcher(t);
            List<int[]> starts = new ArrayList<>();
            List<String> names = new ArrayList<>();
            List<Boolean> creates = new ArrayList<>();
            while (s.find()) {
                starts.add(new int[]{s.start(), s.end()});
                names.add(s.group(2));
                creates.add(s.group(1).equals("create"));
            }
            for (int k = 0; k < starts.size(); k++) {
                String body = t.substring(starts.get(k)[1], k + 1 < starts.size() ? starts.get(k + 1)[0] : t.length());
                Map<String, String> cols = creates.get(k) ? new LinkedHashMap<>()
                        : tables.computeIfAbsent(names.get(k), x -> new LinkedHashMap<>());
                if (creates.get(k)) {
                    tables.put(names.get(k), cols);
                }
                Matcher d = DROP.matcher(body);
                while (d.find()) {
                    for (String c : d.group(1).split(",")) {
                        cols.remove(c.replaceAll("['\"\\s]", ""));
                    }
                }
                Matcher rn = RENAME.matcher(body);
                while (rn.find()) {
                    // keep the column's position
                    Map<String, String> renamed = new LinkedHashMap<>();
                    for (Map.Entry<String, String> e : cols.entrySet()) {
                        renamed.put(e.getKey().equals(rn.group(1)) ? rn.group(2) : e.getKey(), e.getValue());
                    }
                    cols.clear();
                    cols.putAll(renamed);
                }
                Matcher c = COLUMN.matcher(body);
                while (c.find()) {
                    String type = c.group(1);
                    String col = c.group(2);
                    switch (type) {
                        case "id": cols.put(col == null ? "id" : col, "id"); break;
                        case "timestamps": case "timestampsTz": case "nullableTimestamps":
                            cols.put("created_at", "timestamp");
                            cols.put("updated_at", "timestamp");
                            break;
                        case "softDeletes": case "softDeletesTz": cols.put("deleted_at", "timestamp"); break;
                        case "rememberToken": cols.put("remember_token", "string"); break;
                        case "morphs": case "nullableMorphs":
                            if (col != null) {
                                cols.put(col + "_id", "bigint");
                                cols.put(col + "_type", "string");
                            }
                            break;
                        case "dropColumn": case "renameColumn": case "index": case "unique": case "primary": case "foreign":
                        case "dropForeign": case "dropIndex": case "dropUnique": case "dropTimestamps": case "engine": case "charset":
                        case "collation": case "comment": case "after":
                            break;
                        default:
                            if (col != null) {
                                cols.put(col, type);
                            }
                    }
                }
            }
        }
        return tables;
    }

    /** Names of the .env settings (never their values); .env.example when there is no .env. */
    public List<String> envNames() {
        String t = exists(".env") ? readFull(".env") : exists(".env.example") ? readFull(".env.example") : "";
        List<String> out = new ArrayList<>();
        Matcher m = Pattern.compile("(?m)^\\s*(?:export\\s+)?([A-Z][A-Z0-9_]*)\\s*=").matcher(t);
        while (m.find()) {
            out.add(m.group(1));
        }
        return out;
    }

    /**
     * Laravel facts for the prompt: table columns (tables of the {@code focus} files first) and .env names,
     * at most {@code maxChars}. "" for other projects.
     */
    public String laravelFacts(List<String> focus, boolean columns, boolean env, String routes, int maxChars) {
        if (!laravel) {
            return "";
        }
        StringBuilder b = new StringBuilder();
        if (columns) {
            Map<String, Map<String, String>> tables = tables();
            if (!tables.isEmpty()) {
                List<String> order = new ArrayList<>();
                for (String f : focus) {
                    if (f.startsWith("app/Models/")) {
                        String tb = tableOf(read(f), baseName(f));
                        if (tables.containsKey(tb) && !order.contains(tb)) {
                            order.add(tb);
                        }
                    }
                }
                for (String tb : tables.keySet()) {
                    if (!order.contains(tb)) {
                        order.add(tb);
                    }
                }
                b.append("DATABASE TABLES (from the migrations):\n");
                for (String tb : order) {
                    StringBuilder line = new StringBuilder(tb).append(": ");
                    List<String> cols = new ArrayList<>();
                    tables.get(tb).forEach((c, ty) -> cols.add(ty.isEmpty() || ty.equals("id") ? c : c + " " + ty));
                    line.append(String.join(", ", cols)).append('\n');
                    if (b.length() + line.length() > maxChars * 2 / 3) {
                        b.append("... (").append(order.size() - order.indexOf(tb)).append(" more tables)\n");
                        break;
                    }
                    b.append(line);
                }
                b.append('\n');
            }
        }
        if (routes != null && !routes.isBlank()) {
            String r = routes.strip();
            int room = Math.max(0, maxChars - b.length() - 300);
            if (r.length() > room) {
                r = r.substring(0, room) + "\n... (more routes)";
            }
            b.append("ROUTES (php artisan route:list):\n").append(r).append("\n\n");
        }
        if (env) {
            List<String> names = envNames();
            if (!names.isEmpty()) {
                b.append(".ENV SETTINGS (names only): ").append(String.join(", ", names)).append("\n");
            }
        }
        String s = b.toString();
        return s.length() > maxChars ? s.substring(0, maxChars) : s;
    }

    // ------------------------------------------------------------------ packing

    /**
     * The files that fit into {@code budget} characters: the working file first (cut when longer than
     * half the budget), then {@code chosen} in order; the rest is listed as omitted.
     */
    public Packed pack(String current, List<Item> chosen, int budget) {
        Packed p = new Packed();
        int left = budget;
        if (current != null && exists(current)) {
            String t = readFull(current);
            boolean cut = false;
            int cap = Math.max(2000, budget / 2);
            if (t.length() > cap) {
                t = t.substring(0, cap);
                cut = true;
            }
            p.files.add(new AgentProtocol.SentFile(current, "the file I am working on", t, cut));
            left -= t.length() + current.length() + 40;
        }
        for (Item it : chosen) {
            if (it.path.equals(current)) {
                continue;
            }
            String t = readFull(it.path);
            int cost = t.length() + it.path.length() + it.reason.length() + 40;
            if (cost <= left) {
                p.files.add(new AgentProtocol.SentFile(it.path, it.reason, t, false));
                left -= cost;
            } else {
                p.omitted.add(it.path);
            }
        }
        p.chars = budget - left;
        return p;
    }

    /** Whole file (any size up to 2 MB), "" when unreadable. */
    public String readFull(String rel) {
        Path f = root.resolve(rel);
        try {
            if (Files.size(f) > 2_000_000) {
                return "";
            }
            return Files.readString(f, StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException | RuntimeException e) {
            return "";
        }
    }

    // ------------------------------------------------------------------ names

    /** resources/views/layouts/app.blade.php -> layouts.app */
    static String viewName(String rel) {
        String s = rel.substring("resources/views/".length());
        s = s.substring(0, s.length() - ".blade.php".length());
        return s.replace('/', '.');
    }

    /** layouts.app (or layouts/app) -> resources/views/layouts/app.blade.php; null for namespaced (pkg::x). */
    static String viewPath(String name) {
        if (name == null || name.contains("::") || name.isEmpty()) {
            return null;
        }
        return "resources/views/" + name.replace('.', '/') + ".blade.php";
    }

    /** App\Models\User -> app/Models/User.php (null for other namespaces). */
    static String psr4(String fqcn) {
        if (!fqcn.startsWith("App\\")) {
            return null;
        }
        return "app/" + fqcn.substring(4).replace('\\', '/') + ".php";
    }

    static String baseName(String rel) {
        String n = rel.substring(rel.lastIndexOf('/') + 1);
        int dot = n.indexOf('.');
        return dot < 0 ? n : n.substring(0, dot);
    }

    /** user-profile.card -> UserProfile/Card */
    static String studly(String name) {
        StringBuilder b = new StringBuilder();
        for (String part : name.split("\\.")) {
            if (b.length() > 0) {
                b.append('/');
            }
            for (String w : part.split("[-_]")) {
                if (!w.isEmpty()) {
                    b.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
                }
            }
        }
        return b.toString();
    }

    /** The model's table: its $table, else snake_case plural of the class name. */
    static String tableOf(String modelText, String cls) {
        Matcher m = TABLE_PROP.matcher(modelText);
        if (m.find()) {
            return m.group(1);
        }
        String snake = cls.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT);
        if (snake.endsWith("y") && !snake.matches(".*[aeiou]y$")) {
            return snake.substring(0, snake.length() - 1) + "ies";
        }
        if (snake.matches(".*(s|x|z|ch|sh)$")) {
            return snake + "es";
        }
        return snake + "s";
    }
}
