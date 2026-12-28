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
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.microrepair.jrnetbeanspilot.laravel.Json;

/**
 * 0.18.0: Languages: the app in more than one language. The visible texts of the views chosen are put in __(), the
 * translations are kept in lang/{locale}.json (edited in a table, the plugin's own words filled in from its word
 * list), and a switcher sets the language of every page (config/jrlang.php, JrLocale middleware).
 */
public final class LangGenerator extends AppKit {

    public static final String FILE = "config/jrlang.php";

    /** Names of the usual languages (in their own language). */
    public static final Map<String, String> NAMES = new LinkedHashMap<>();

    static {
        String[] n = {"en", "English", "es", "Español", "fr", "Français", "pt", "Português", "pt_BR", "Português (Brasil)", "de", "Deutsch",
            "it", "Italiano", "nl", "Nederlands", "ca", "Català", "pl", "Polski", "ro", "Română", "sv", "Svenska", "tr", "Türkçe", "ru", "Русский",
            "uk", "Українська", "ar", "العربية", "he", "עברית", "zh_CN", "中文 (简体)", "ja", "日本語", "ko", "한국어", "hi", "हिन्दी"};
        for (int i = 0; i < n.length; i += 2) {
            NAMES.put(n[i], n[i + 1]);
        }
    }

    public static final class Spec {
        /** code -&gt; name; the first is the app's own language (the language of the texts in the views). */
        public final Map<String, String> locales = new LinkedHashMap<>();
        /** The views whose texts are put in __(). */
        public final List<String> wrap = new ArrayList<>();
        /** locale -&gt; (text -&gt; translation); an empty translation is left out (the text shows as it is). */
        public final Map<String, Map<String, String>> translations = new LinkedHashMap<>();
        public boolean switcher = true;
        public boolean detect = true;
        public boolean tests = true;
    }

    private final Spec s;

    public LangGenerator(LaravelProfile p, Spec s) {
        super(p);
        this.s = s;
    }

    /** lang/ (Laravel 9+) or resources/lang (older apps that have it and no lang/). */
    public static String langDir(LaravelProfile p) {
        if (!Files.isDirectory(p.root.resolve("lang")) && Files.isDirectory(p.root.resolve("resources/lang"))) {
            return "resources/lang";
        }
        return "lang";
    }

    /** The app's own language: config/app.php's locale (env APP_LOCALE's default). */
    public static String appLocale(LaravelProfile p) {
        Object l = map(phpReturn(p.read("config/app.php"))).get("locale");
        String s = l == null ? "en" : String.valueOf(l);
        return s.matches("[a-z]{2}(_[A-Z]{2})?") ? s : "en";
    }

    /** The languages of the app: config/jrlang.php, else its own language. */
    public static Spec current(LaravelProfile p) {
        Spec s = new Spec();
        Map<String, Object> m = map(phpReturn(p.read(FILE)));
        Map<String, Object> l = map(m.get("locales"));
        if (l.isEmpty()) {
            String own = appLocale(p);
            s.locales.put(own, NAMES.getOrDefault(own, own));
        } else {
            l.forEach((k, v) -> s.locales.put(k, String.valueOf(v)));
        }
        s.detect = !Boolean.FALSE.equals(m.get("detect"));
        String dir = langDir(p);
        for (String code : s.locales.keySet()) {
            s.translations.put(code, read(p.read(dir + "/" + code + ".json")));
        }
        return s;
    }

    /** A lang/{locale}.json file's texts (empty when there is none or it cannot be read). */
    @SuppressWarnings("unchecked")
    public static Map<String, String> read(String json) {
        Map<String, String> out = new LinkedHashMap<>();
        Map<String, Object> m = json == null || json.isBlank() ? null : Json.parseObjectOrNull(json);
        if (m != null) {
            m.forEach((k, v) -> {
                if (v instanceof String) {
                    out.put(k, (String) v);
                }
            });
        }
        return out;
    }

    // ---------------------------------------------------------------- the texts of the app

    /** The Blade views of the app (vendor views of packages and mail views left out), with the count of texts not translated. */
    public static Map<String, Integer> views(LaravelProfile p) {
        Map<String, Integer> out = new TreeMap<>();
        Path dir = p.root.resolve("resources/views");
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path f : (Iterable<Path>) files::iterator) {
                String rel = p.root.relativize(f).toString().replace('\\', '/');
                if (!rel.endsWith(".blade.php") || rel.matches(".*/(?:mail|emails|vendor/mail|vendor/notifications|vendor/pagination)/.*")) {
                    continue;
                }
                String text = p.read(rel);
                out.put(rel, Regen.stampOf(text).isEmpty() ? BladeTexts.scan(text).size() : 0);
            }
        } catch (IOException ex) {
            // none
        }
        return out;
    }

    /**
     * Every text of the app to translate: those of the views to wrap, those already in __() in the views and in app/,
     * the labels of the menu, the dashboard and the data grids, and the words of the plugin's own pages.
     */
    public static Set<String> texts(LaravelProfile p, List<String> wrap) {
        Set<String> out = new LinkedHashSet<>();
        for (String v : wrap) {
            for (BladeTexts.Hit h : BladeTexts.scan(p.read(v))) {
                out.add(h.key);
            }
        }
        for (String dir : List.of("resources/views", "app")) {
            Path d = p.root.resolve(dir);
            if (!Files.isDirectory(d)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(d)) {
                for (Path f : (Iterable<Path>) files::iterator) {
                    String rel = p.root.relativize(f).toString().replace('\\', '/');
                    if (!rel.endsWith(".php")) {
                        continue;
                    }
                    String text = p.read(rel);
                    out.addAll(BladeTexts.translated(text));
                    if (text.contains("function texts(): array") && text.contains("JrGrid")) {
                        // a data grid: its column labels, title and words go through __()
                        Matcher m = Pattern.compile("'label' => '((?:[^'\\\\]|\\\\.)*)'").matcher(text);
                        while (m.find()) {
                            out.add(m.group(1).replace("\\'", "'"));
                        }
                        Matcher t = Pattern.compile("protected string \\$title = '((?:[^'\\\\]|\\\\.)*)'").matcher(text);
                        if (t.find()) {
                            out.add(t.group(1).replace("\\'", "'"));
                        }
                        Matcher w = Pattern.compile("(?m)^\\s+'\\w+' => '((?:[^'\\\\]|\\\\.)*)',$").matcher(text.substring(text.indexOf("function texts(): array")));
                        while (w.find()) {
                            out.add(w.group(1).replace("\\'", "'"));
                        }
                    }
                }
            } catch (IOException ex) {
                // none
            }
        }
        for (String cfg : List.of(MenuBuilder.FILE, DashboardGenerator.FILE)) {
            Matcher m = Pattern.compile("'(?:label|title)' => '((?:[^'\\\\]|\\\\.)*)'").matcher(p.read(cfg));
            while (m.find()) {
                String k = m.group(1).replace("\\'", "'");
                if (!k.isBlank()) {
                    out.add(k);
                }
            }
        }
        out.removeIf(k -> k.isBlank() || k.contains("$"));
        return out;
    }

    // ---------------------------------------------------------------- the plugin's word list

    private static Map<String, Map<String, String>> glossary;

    /** The plugin's own words translated: locale (es, fr, pt, de) -&gt; (English -&gt; translation). */
    public static synchronized Map<String, Map<String, String>> glossary() {
        if (glossary != null) {
            return glossary;
        }
        Map<String, Map<String, String>> g = new LinkedHashMap<>();
        String[] langs = {"es", "fr", "pt", "de"};
        for (String l : langs) {
            g.put(l, new LinkedHashMap<>());
        }
        try (InputStream in = LangGenerator.class.getResourceAsStream("/net/microrepair/jrnetbeanspilot/laravel/lang/glossary.tsv")) {
            if (in != null) {
                for (String line : new String(in.readAllBytes(), StandardCharsets.UTF_8).split("\r?\n")) {
                    if (line.startsWith("#") || line.isBlank()) {
                        continue;
                    }
                    String[] c = line.split("\t");
                    for (int i = 0; i < langs.length && i + 1 < c.length; i++) {
                        g.get(langs[i]).put(c[0], c[i + 1]);
                    }
                }
            }
        } catch (IOException ex) {
            // none
        }
        glossary = g;
        return g;
    }

    /** The word list's translation of a text in a language (pt_BR uses pt, es_MX uses es ...); null when it has none. */
    public static String suggest(String locale, String text) {
        Map<String, String> l = glossary().get(locale.replaceFirst("[_-].*$", "").toLowerCase(Locale.ROOT));
        return l == null ? null : l.get(text);
    }

    // ---------------------------------------------------------------- checks and generate

    public String problem() {
        if (s.locales.isEmpty()) {
            return "Add at least one language.";
        }
        for (Map.Entry<String, String> l : s.locales.entrySet()) {
            if (!l.getKey().matches("[a-z]{2,3}(?:[_-][A-Za-z]{2,4})?")) {
                return "\"" + l.getKey() + "\" is not a language code (such as es, fr, pt_BR).";
            }
            if (l.getValue().isBlank()) {
                return l.getKey() + " needs a name (as the switcher shows it).";
            }
        }
        return "";
    }

    public List<Change> generate() {
        String problem = problem();
        if (!problem.isEmpty()) {
            throw new IllegalArgumentException(problem);
        }
        // the views' texts in __()
        int wrapped = 0;
        for (String v : s.wrap) {
            String before = current(v);
            if (!Regen.stampOf(before).isEmpty()) {
                notes.add(v + " is made by the plugin: its texts are translated already (make it again with its tool).");
                continue;
            }
            List<BladeTexts.Hit> hits = BladeTexts.scan(before);
            if (!hits.isEmpty()) {
                edit(v, BladeTexts.wrap(before, hits), hits.size() + (hits.size() == 1 ? " text" : " texts") + " put in __() (translated)");
                wrapped += hits.size();
            }
        }
        // the translations (the app's own language needs none unless one was written)
        String dir = langDir(p);
        String own = s.locales.keySet().iterator().next();
        for (String code : s.locales.keySet()) {
            Map<String, String> t = s.translations.getOrDefault(code, Map.of());
            String path = dir + "/" + code + ".json";
            Map<String, String> before = read(current(path));
            Map<String, String> merged = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
            merged.putAll(before);
            t.forEach((k, v) -> {
                if (v == null || v.isBlank()) {
                    merged.remove(k);
                } else {
                    merged.put(k, v);
                }
            });
            if (code.equals(own) && merged.isEmpty() && !p.exists(path)) {
                continue;
            }
            if (!merged.equals(new TreeMap<>(before)) || !p.exists(path)) {
                StringBuilder b = new StringBuilder("{\n");
                int i = 0;
                for (Map.Entry<String, String> e : merged.entrySet()) {
                    b.append("    ").append(Json.write(e.getKey())).append(": ").append(Json.write(e.getValue())).append(++i < merged.size() ? ",\n" : "\n");
                }
                b.append("}\n");
                put(path, b.toString(), "The texts in " + s.locales.get(code));
            }
        }
        // the switcher and the language of every page
        put(FILE, php(), "The languages of the app");
        if (s.locales.size() > 1) {
            once("app/Http/Middleware/JrLocale.php", "JrLocale.php", "Sets the language of every web page");
            once("app/Providers/JrLangServiceProvider.php", "JrLangServiceProvider.php", "Puts JrLocale on every web page");
            registerProvider("JrLangServiceProvider");
            once("app/Http/Controllers/JrLocaleController.php", "JrLocaleController.php", "Keeps the language chosen");
            routeBlock("lang", "Route::get('/locale/{locale}', \\App\\Http\\Controllers\\JrLocaleController::class)->name('jrlang.switch');\n",
                    "The language switcher's link");
            openForAll();
            if (s.switcher) {
                once("resources/views/vendor/jrlang/switcher.blade.php", "switcher.blade.php", "The language switcher");
                placeSwitcher();
            }
            if (s.tests) {
                made("tests/Feature/JrLangTest.php", tests(), "Feature tests of the languages", false);
            }
        }
        if (wrapped > 0) {
            notes.add(wrapped + " texts are now in __(): a text without a translation shows as it is.");
        }
        notes.add("Laravel's own messages (validation, passwords ...) in other languages: php artisan lang:publish, then copy "
                + dir + "/en to " + dir + "/{code} and translate it (or use the laravel-lang packages).");
        return changes;
    }

    String php() {
        StringBuilder b = new StringBuilder("<?php\n\n");
        b.append("// The languages of the app (made by JR NetBeans Pilot's Languages tool; change it here or with the plugin).\n");
        b.append("// locales: code => name, as the switcher shows it; the texts are in ").append(langDir(p)).append("/{code}.json.\n");
        b.append("// detect: a first visit gets the browser's language when it is one of them.\n");
        b.append("return [\n    'locales' => [\n");
        s.locales.forEach((k, v) -> b.append("        ").append(q(k)).append(" => ").append(q(v.strip())).append(",\n"));
        b.append("    ],\n    'detect' => ").append(s.detect).append(",\n];\n");
        return b.toString();
    }

    /** Routes & Access: the switcher's link is always open. */
    private void openForAll() {
        String text = current(AccessConfig.FILE);
        if (text.isEmpty()) {
            return;
        }
        AccessConfig c = AccessConfig.parse(text);
        if (!c.isOpen("jrlang.switch")) {
            c.open.add("jrlang.*");
            edit(AccessConfig.FILE, text.contains("\r\n") ? c.php().replace("\n", "\r\n") : c.php(), "Routes & Access: the language switcher is open to everyone");
        }
    }

    /** In the menu's bar (Menu Editor) when the app has it, else at the top of the first layout. */
    private void placeSwitcher() {
        String menu = "resources/views/vendor/jrmenu/menu.blade.php";
        String include = "@includeIf('vendor.jrlang.switcher')";
        if (p.exists(menu)) {
            String t = current(menu);
            if (t.contains("vendor.jrlang.switcher")) {
                return;
            }
            Matcher m = Pattern.compile("(?m)^([ \\t]*)@auth\\s*$").matcher(t);
            if (m.find()) {
                edit(menu, t.substring(0, m.start()) + m.group(1) + include + "\n" + t.substring(m.start()), "The language switcher in the menu's bar");
                return;
            }
        }
        for (String l : MenuBuilder.layouts(p)) {
            String t = current(l);
            if (t.contains("vendor.jrlang.switcher") || t.contains("vendor.jrmenu.menu") && p.exists(menu)) {
                return;
            }
            boolean crlf = t.contains("\r\n");
            String lf = t.replace("\r\n", "\n");
            int body = lf.indexOf("<body");
            int end = body < 0 ? -1 : PhpEdit.tagEnd(lf, body);
            if (end > 0) {
                String after = lf.substring(0, end) + "\n    <div style=\"display: flex; justify-content: flex-end; padding: .25rem 1rem\">" + include + "</div>" + lf.substring(end);
                edit(l, crlf ? after.replace("\n", "\r\n") : after, "The language switcher at the top of every page");
                return;
            }
        }
        notes.add("Put @include('vendor.jrlang.switcher') where the language switcher goes (no layout with a <body> was found).");
    }

    String tests() {
        List<String> codes = new ArrayList<>(s.locales.keySet());
        String other = codes.get(1);
        return "<?php\n\nnamespace Tests\\Feature;\n\nuse Illuminate\\Support\\Facades\\Route;\nuse Tests\\TestCase;\n\n"
                + "/** The languages (made by JR NetBeans Pilot). */\nclass JrLangTest extends TestCase\n{\n"
                + "    public function test_the_switcher_keeps_the_language(): void\n    {\n"
                + "        $this->get(route('jrlang.switch', " + q(other) + "))->assertRedirect()->assertSessionHas('jrlocale', " + q(other) + ");\n"
                + "        $this->get(route('jrlang.switch', 'xx-not-a-language'))->assertNotFound();\n    }\n\n"
                + "    public function test_every_page_gets_the_language_chosen(): void\n    {\n"
                + "        Route::middleware('web')->get('/_jrlang-test', fn () => app()->getLocale());\n"
                + "        config(['jraccess.pages' => array_merge((array) config('jraccess.pages', []), ['/_jrlang-test' => ['guest']])]);\n"
                + "        $this->withSession(['jrlocale' => " + q(other) + "])->get('/_jrlang-test')->assertOk()->assertSeeText(" + q(other) + ");\n    }\n"
                + "\n    // @jrpilot-keep tests begin (your own tests: kept when the languages are made again)\n    // @jrpilot-keep tests end\n}\n";
    }
}
