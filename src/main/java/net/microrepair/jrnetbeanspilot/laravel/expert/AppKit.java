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
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.17.0: what Routes &amp; Access, the Menu Editor and the Audit trail share: their templates, files written once,
 * route blocks replaced on rerun, the service provider list, migration names, and a reader of the PHP arrays of the
 * config files they write.
 */
public class AppKit {

    protected final LaravelProfile p;
    public final List<String> notes = new ArrayList<>();
    protected final List<Change> changes = new ArrayList<>();
    protected LocalDateTime clock = LocalDateTime.now();

    protected AppKit(LaravelProfile p) {
        this.p = p;
    }

    /** For tests: the time the migration names are made from. */
    public AppKit at(LocalDateTime t) {
        this.clock = t;
        return this;
    }

    static String resource(String name) {
        try (InputStream in = AppKit.class.getResourceAsStream("/net/microrepair/jrnetbeanspilot/laravel/appkit/" + name + ".tpl")) {
            if (in == null) {
                throw new IllegalStateException("Missing template " + name);
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r\n", "\n");
        } catch (IOException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** The file as it is on disk (the profile's text when it cannot be read). */
    protected String raw(String rel) {
        Path f = p.root.resolve(rel);
        try {
            return Files.isRegularFile(f) ? Files.readString(f, StandardCharsets.UTF_8) : "";
        } catch (IOException | RuntimeException ex) {
            return p.read(rel);
        }
    }

    protected boolean exists(String rel) {
        return p.exists(rel) || changes.stream().anyMatch(c -> c.path.equals(rel));
    }

    /** A file this tool makes again on every run: created, or changed when it differs. */
    protected void put(String path, String made, String why) {
        String before = raw(path);
        String text = before.contains("\r\n") ? made.replace("\r\n", "\n").replace("\n", "\r\n") : made;
        if (p.exists(path)) {
            if (!before.equals(text)) {
                changes.add(Change.edit(path, before, text, why + " (made again: the review shows what changes)"));
            }
        } else {
            changes.add(Change.create(path, text, why));
        }
    }

    /**
     * 0.18.0: a file made again with its stamp and keep blocks (Regen): what is inside its keep blocks is kept, and a
     * file changed by hand elsewhere is kept as it is (a note says so) unless {@code force}. False when it was kept.
     */
    protected boolean made(String path, String text, String why, boolean force) {
        Regen.Result r = Regen.apply(path, p.exists(path) ? raw(path) : "", text, force);
        if (r.text == null) {
            notes.add(r.note);
            return false;
        }
        put(path, r.text, why);
        return true;
    }

    /**
     * 0.18.0: gives the pages of a route pattern ("jrquery.*") to the super role in config/jraccess.php when Routes
     * &amp; Access is there and no rule names them; without it, {@code without} is said in a note.
     */
    protected void accessRule(String pattern, String route, String path, String what, String without) {
        String text = current(AccessConfig.FILE);
        AccessConfig c = text.isEmpty() ? null : AccessConfig.parse(text);
        if (c == null) {
            notes.add(without + " Run Routes & Access to choose who opens them.");
            return;
        }
        if (c.rule(route, path) == null) {
            c.pages.put(pattern, new ArrayList<>());
            edit(AccessConfig.FILE, text.contains("\r\n") ? c.php().replace("\n", "\r\n") : c.php(),
                    "Routes & Access: " + what + " are for the " + (c.superRole.isEmpty() ? "super" : c.superRole) + " role");
        }
    }

    /** A file written once from a template: kept when it is there (it may have been changed by hand). */
    protected void once(String path, String resource, String why) {
        once(path, resource(resource), why, true);
    }

    protected void once(String path, String text, String why, boolean note) {
        if (exists(path)) {
            if (note && !raw(path).replace("\r\n", "\n").equals(text)) {
                notes.add(path + " is already there, so it was kept (it may have been changed by hand). To get this version's "
                        + "copy, move it aside and run the tool again.");
            }
            return;
        }
        changes.add(Change.create(path, text, why + " (written once; change it freely)"));
    }

    /** The text of a changed file (or of a file this run already changes). */
    protected String current(String path) {
        for (int i = changes.size() - 1; i >= 0; i--) {
            if (changes.get(i).path.equals(path)) {
                return changes.get(i).after;
            }
        }
        return raw(path);
    }

    /** Records an edit of a file (merging with an earlier change of the same file in this run). */
    protected void edit(String path, String after, String why) {
        for (int i = 0; i < changes.size(); i++) {
            Change c = changes.get(i);
            if (c.path.equals(path)) {
                changes.set(i, new Change(path, c.before, after, c.create, c.why + "; " + why));
                return;
            }
        }
        String before = raw(path);
        if (!before.equals(after)) {
            changes.add(before.isEmpty() && !p.exists(path) ? Change.create(path, after, why) : Change.edit(path, before, after, why));
        }
    }

    /**
     * The routes/web.php block between "// @jrpilot-{kind} begin" and "... end": replaced when there, else added at
     * the end. {@code block}: the lines inside (without the markers).
     */
    protected void routeBlock(String kind, String block, String why) {
        String file = "routes/web.php";
        String before = current(file);
        String text = before.isEmpty() ? "<?php\n\nuse Illuminate\\Support\\Facades\\Route;\n" : before;
        boolean crlf = text.contains("\r\n");
        text = text.replace("\r\n", "\n");
        String r = "// @jrpilot-" + kind + " begin (made by JR NetBeans Pilot; made again, this block is replaced)\n" + block
                + (block.endsWith("\n") ? "" : "\n") + "// @jrpilot-" + kind + " end\n";
        Matcher old = Pattern.compile("(?s)// @jrpilot-" + Pattern.quote(kind) + " begin[^\\n]*\\n.*?// @jrpilot-" + Pattern.quote(kind)
                + " end\\n?").matcher(text);
        if (old.find()) {
            text = text.substring(0, old.start()) + r + text.substring(old.end());
        } else {
            text = (text.endsWith("\n") ? text : text + "\n") + "\n" + r;
        }
        edit(file, crlf ? text.replace("\n", "\r\n") : text, why);
    }

    /** Adds the service provider to bootstrap/providers.php (Laravel 11+) or to config/app.php's providers. */
    protected void registerProvider(String cls) {
        String entry = "App\\Providers\\" + cls + "::class";
        if (p.exists("bootstrap/providers.php")) {
            String t = current("bootstrap/providers.php");
            if (t.contains(cls + "::class")) {
                return;
            }
            int open = PhpEdit.arrayAfter(t, "return\\s*\\[");
            String after = open < 0 ? null : PhpEdit.addEntry(t, open, entry + ",");
            if (after != null) {
                edit("bootstrap/providers.php", after, "Turns on " + cls);
                return;
            }
        } else if (p.exists("config/app.php")) {
            String t = current("config/app.php");
            if (t.contains(cls + "::class")) {
                return;
            }
            int open = PhpEdit.arrayAfter(t, "'providers'\\s*=>\\s*(?:ServiceProvider::defaultProviders\\(\\)\\s*->\\s*merge\\(\\s*)?\\[");
            String after = open < 0 ? null : PhpEdit.addEntry(t, open, entry + ",");
            if (after != null) {
                edit("config/app.php", after, "Turns on " + cls);
                return;
            }
        }
        notes.add("Add " + entry + " to the service providers of the app (bootstrap/providers.php or config/app.php): "
                + "it was not found where it is usually listed.");
    }

    /** A page in the app's layout (a simple layout is made first when the app has none). */
    protected String page(String title, String body) {
        if (p.layout.equals("none") && !exists("resources/views/layouts/app.blade.php")) {
            changes.add(CrudGenerator.layoutChange(p, notes));
        }
        return CrudGenerator.wrapPage(p, title, body);
    }

    /**
     * A migration name's time: now, or just after the newest migration of the app when that one is named later (so a
     * change of a table never runs before the migration that creates it).
     */
    protected String stamp(int plusSeconds) {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy_MM_dd_HHmmss");
        LocalDateTime base = clock;
        Path dir = p.root.resolve("database/migrations");
        if (Files.isDirectory(dir)) {
            try (var files = Files.list(dir)) {
                for (Path x : (Iterable<Path>) files::iterator) {
                    Matcher m = Pattern.compile("^(\\d{4}_\\d{2}_\\d{2}_\\d{6})_").matcher(x.getFileName().toString());
                    if (m.find()) {
                        try {
                            LocalDateTime t = LocalDateTime.parse(m.group(1), f);
                            if (!t.isBefore(base)) {
                                base = t.plusSeconds(1);
                            }
                        } catch (java.time.format.DateTimeParseException ex) {
                            // not a time
                        }
                    }
                }
            } catch (IOException ex) {
                // now
            }
        }
        return base.plusSeconds(plusSeconds).format(f);
    }

    /** True when a migration whose file name ends with {@code suffix} (such as "_create_audit_logs_table.php") is there. */
    protected boolean migrationThere(String suffix) {
        Path dir = p.root.resolve("database/migrations");
        if (changes.stream().anyMatch(c -> c.path.startsWith("database/migrations/") && c.path.endsWith(suffix))) {
            return true;
        }
        if (!Files.isDirectory(dir)) {
            return false;
        }
        try (var s = Files.list(dir)) {
            return s.anyMatch(f -> f.getFileName().toString().endsWith(suffix));
        } catch (IOException ex) {
            return false;
        }
    }

    /** True when the table has the column (the database when known, else the migrations). */
    protected boolean hasColumn(String table, String column) {
        DbSchema db = p.database();
        if (db != null) {
            for (DbSchema.Table t : db.tables) {
                if (t.name.equalsIgnoreCase(table)) {
                    return t.columns.stream().anyMatch(c -> c.name.equalsIgnoreCase(column));
                }
            }
        }
        Map<String, String> cols = p.tables.get(table);
        if (cols != null && cols.containsKey(column)) {
            return true;
        }
        // a later migration that adds it
        Path dir = p.root.resolve("database/migrations");
        if (Files.isDirectory(dir)) {
            try (var s = Files.list(dir)) {
                Pattern add = Pattern.compile("Schema::table\\(\\s*['\"]" + Pattern.quote(table) + "['\"](?s).{0,2000}?\\$table->\\w+\\(\\s*['\"]"
                        + Pattern.quote(column) + "['\"]");
                for (Path f : (Iterable<Path>) s::iterator) {
                    if (f.toString().endsWith(".php") && add.matcher(Files.readString(f, StandardCharsets.UTF_8)).find()) {
                        return true;
                    }
                }
            } catch (IOException | RuntimeException ex) {
                return false;
            }
        }
        return false;
    }

    /** The changes to review (after generate). */
    public List<Change> changes() {
        return changes;
    }

    static String q(String s) {
        return "'" + s.replace("\\", "\\\\").replace("'", "\\'") + "'";
    }

    // ---------------------------------------------------------------- PHP arrays

    /**
     * The value a PHP file returns ("return [...];") as Java values: an array with keys becomes a LinkedHashMap, one
     * without keys a List; strings, true/false/null and numbers as String, Boolean, null and the number's text.
     * Calls such as env('X', 'y') are read as their last argument. Null when the file returns no array.
     */
    public static Object phpReturn(String php) {
        if (php == null) {
            return null;
        }
        Matcher m = Pattern.compile("(?m)^\\s*return\\s*\\[").matcher(php);
        if (!m.find()) {
            return null;
        }
        try {
            return new PhpReader(php, m.end() - 1).value();
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static final class PhpReader {
        final String s;
        int i;

        PhpReader(String s, int i) {
            this.s = s;
            this.i = i;
        }

        void skip() {
            while (i < s.length()) {
                char c = s.charAt(i);
                if (Character.isWhitespace(c)) {
                    i++;
                } else if (c == '/' && i + 1 < s.length() && s.charAt(i + 1) == '/' || c == '#') {
                    int nl = s.indexOf('\n', i);
                    i = nl < 0 ? s.length() : nl + 1;
                } else if (c == '/' && i + 1 < s.length() && s.charAt(i + 1) == '*') {
                    int e = s.indexOf("*/", i + 2);
                    i = e < 0 ? s.length() : e + 2;
                } else {
                    return;
                }
            }
        }

        Object value() {
            skip();
            char c = s.charAt(i);
            if (c == '[') {
                return array();
            }
            if (c == '\'' || c == '"') {
                return string();
            }
            Matcher w = Pattern.compile("\\G[\\w\\\\:]+").matcher(s);
            w.region(i, s.length());
            if (!w.find()) {
                throw new IllegalStateException("unexpected " + c);
            }
            String word = w.group();
            i = w.end();
            skip();
            if (i < s.length() && s.charAt(i) == '(') {
                // a call: its last argument
                i++;
                Object last = null;
                skip();
                while (s.charAt(i) != ')') {
                    last = value();
                    skip();
                    if (s.charAt(i) == ',') {
                        i++;
                        skip();
                    }
                }
                i++;
                return last;
            }
            switch (word.toLowerCase(java.util.Locale.ROOT)) {
                case "true": return Boolean.TRUE;
                case "false": return Boolean.FALSE;
                case "null": return null;
                default: return word;
            }
        }

        String string() {
            char q = s.charAt(i++);
            StringBuilder b = new StringBuilder();
            while (s.charAt(i) != q) {
                char c = s.charAt(i++);
                if (c == '\\' && (s.charAt(i) == q || s.charAt(i) == '\\')) {
                    c = s.charAt(i++);
                }
                b.append(c);
            }
            i++;
            return b.toString();
        }

        Object array() {
            i++;
            Map<String, Object> map = new LinkedHashMap<>();
            List<Object> list = new ArrayList<>();
            boolean keyed = false;
            skip();
            while (s.charAt(i) != ']') {
                Object first = value();
                skip();
                if (s.startsWith("=>", i)) {
                    i += 2;
                    keyed = true;
                    map.put(String.valueOf(first), value());
                    skip();
                } else {
                    list.add(first);
                    map.put(String.valueOf(list.size() - 1), first);
                }
                if (s.charAt(i) == ',') {
                    i++;
                }
                skip();
            }
            i++;
            return keyed ? map : list;
        }
    }

    @SuppressWarnings("unchecked")
    static Map<String, Object> map(Object o) {
        return o instanceof Map ? (Map<String, Object>) o : new LinkedHashMap<>();
    }

    static List<Object> list(Object o) {
        if (o instanceof List) {
            return new ArrayList<>((List<?>) o);
        }
        if (o instanceof Map) {
            return new ArrayList<>(((Map<?, ?>) o).values());
        }
        return new ArrayList<>();
    }

    static String str(Object o, String dflt) {
        return o == null ? dflt : String.valueOf(o);
    }

    /** Laravel's Str::is: * matches anything. */
    public static boolean strIs(String pattern, String value) {
        if (value == null) {
            return false;
        }
        if (pattern.equals(value)) {
            return true;
        }
        StringBuilder r = new StringBuilder();
        for (String part : pattern.split("\\*", -1)) {
            r.append(part.isEmpty() ? "" : Pattern.quote(part)).append(".*");
        }
        String rx = r.substring(0, r.length() - 2);
        return value.matches("(?s)" + rx);
    }
}
