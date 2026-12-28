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
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * 0.17.0: the Menu Editor: the app's menu in config/jrmenu.php (pages by route name, links, groups that open a
 * list), shown by one Blade partial put into the layout. Pages the user may not open (Routes &amp; Access) and routes
 * that are gone are left out when the menu is shown.
 */
public final class MenuBuilder extends AppKit {

    public static final String FILE = "config/jrmenu.php";
    public static final String MARK = "{{-- @jrpilot-menu --}}";

    /** One link of the menu. */
    public static final class Item {
        public String label = "";
        /** A route name ("" when the link is a URL). */
        public String route = "";
        public String url = "";
        /** The group it is listed in ("" = on the bar). */
        public String group = "";

        public Item() {
        }

        public Item(String label, String route, String group) {
            this.label = label;
            this.route = route;
            this.group = group;
        }
    }

    /** What the menu holds and where it goes. */
    public static final class Spec {
        public String brand = "";
        public final List<Item> items = new ArrayList<>();
        /** The layout file it is put in ("" = not put in a layout). */
        public String layout = "";
        /** Use it in place of the layout's @include('layouts.navigation'). */
        public boolean replaceNav;
        public boolean tests = true;
    }

    private final Spec s;

    public MenuBuilder(LaravelProfile p, Spec s) {
        super(p);
        this.s = s;
    }

    /** The menu of config/jrmenu.php (an empty one when there is none), with the layout it is in. */
    public static Spec current(LaravelProfile p) {
        Spec s = new Spec();
        Map<String, Object> m = map(phpReturn(p.read(FILE)));
        s.brand = str(m.get("brand"), "");
        for (Object o : list(m.get("items"))) {
            Map<String, Object> x = map(o);
            if (x.get("children") != null) {
                // a nested group (written by hand): its links go into the group
                for (Object c : list(x.get("children"))) {
                    Map<String, Object> y = map(c);
                    Item i = item(y);
                    i.group = str(x.get("label"), "");
                    s.items.add(i);
                }
                continue;
            }
            s.items.add(item(x));
        }
        List<String> layouts = layouts(p);
        s.layout = "";
        for (String l : layouts) {
            if (p.read(l).contains("vendor.jrmenu.menu")) {
                s.layout = l;
            }
        }
        if (s.layout.isEmpty() && !layouts.isEmpty()) {
            s.layout = layouts.get(0);
        }
        return s;
    }

    private static Item item(Map<String, Object> x) {
        Item i = new Item();
        i.label = str(x.get("label"), "");
        i.route = str(x.get("route"), "");
        i.url = str(x.get("url"), "");
        i.group = str(x.get("group"), "");
        return i;
    }

    /** The Blade files that hold the page's &lt;body&gt; (the layouts), the most usual first. */
    public static List<String> layouts(LaravelProfile p) {
        List<String> out = new ArrayList<>();
        for (String c : List.of("resources/views/layouts/app.blade.php", "resources/views/components/layouts/app.blade.php",
                "resources/views/components/layouts/app/sidebar.blade.php", "resources/views/components/layouts/app/header.blade.php")) {
            if (p.read(c).contains("<body")) {
                out.add(c);
            }
        }
        for (String dir : List.of("resources/views/layouts", "resources/views/components/layouts")) {
            Path d = p.root.resolve(dir);
            if (!Files.isDirectory(d)) {
                continue;
            }
            try (Stream<Path> files = Files.walk(d, 3)) {
                for (Path f : (Iterable<Path>) files.sorted()::iterator) {
                    String rel = p.root.relativize(f).toString().replace('\\', '/');
                    if (rel.endsWith(".blade.php") && !out.contains(rel) && p.read(rel).contains("<body")) {
                        out.add(rel);
                    }
                }
            } catch (IOException ex) {
                // none
            }
        }
        return out;
    }

    /** A label for a page from its route name: "orders.index" -> "Orders", "deliveries-grid.index" -> "Deliveries". */
    public static String labelOf(String route) {
        String n = route.replaceAll("\\.index$", "");
        int dot = n.lastIndexOf('.');
        String last = dot >= 0 ? n.substring(dot + 1) : n;
        if (last.matches("(?i)(grid|page|list|home)") && dot > 0) {
            String before = n.substring(0, dot);
            last = before.substring(before.lastIndexOf('.') + 1) + (last.equalsIgnoreCase("grid") ? "" : " " + last);
        }
        last = last.replaceAll("[-_]+(grid|list)$", "").replaceAll("[-_.]+", " ").strip();
        if (last.isEmpty()) {
            return route;
        }
        return last.substring(0, 1).toUpperCase(Locale.ROOT) + last.substring(1);
    }

    public String problem() {
        for (Item i : s.items) {
            if (i.label.isBlank()) {
                return "Every link needs a label.";
            }
            if (i.route.isBlank() && i.url.isBlank()) {
                return "\"" + i.label + "\" needs a page (route name) or a URL.";
            }
            if (!i.route.isBlank() && !i.route.matches("[\\w.\\-:]+")) {
                return "\"" + i.route + "\" is not a route name.";
            }
        }
        if (!s.layout.isEmpty() && !p.exists(s.layout)) {
            return "The layout " + s.layout + " is not there.";
        }
        return "";
    }

    public List<Change> generate() {
        String problem = problem();
        if (!problem.isEmpty()) {
            throw new IllegalArgumentException(problem);
        }
        once("app/Support/JrMenu/Menu.php", "Menu.php", "The menu as each user sees it (pages they may not open are left out)");
        once("resources/views/vendor/jrmenu/menu.blade.php", "menu.blade.php", "The menu's partial");
        once("public/vendor/jrpilot/jrpilot.css", "jrpilot.css", "The look of the menu, Users & roles and the Audit trail");
        put(FILE, php(), "The menu's links and groups");
        if (!s.layout.isEmpty()) {
            layout();
        } else if (layouts(p).isEmpty()) {
            notes.add("No layout with a <body> was found: put @include('vendor.jrmenu.menu') where the menu goes.");
        }
        if (s.tests) {
            put("tests/Feature/JrMenuTest.php", tests(), "Feature tests of the menu");
        }
        notes.add("Links to pages the user may not open (Routes & Access) and to routes that are gone are left out of the menu; "
                + "a page that needs a value in its URL (such as /orders/{order}) cannot be a menu link.");
        return changes;
    }

    String php() {
        StringBuilder b = new StringBuilder("<?php\n\n");
        b.append("// The app's menu (made by JR NetBeans Pilot's Menu Editor; change it here or with the plugin).\n");
        b.append("// route: a route name; url: a link. group: the menu of the bar it is listed in (\"\" = on the bar).\n");
        b.append("return [\n    'brand' => ").append(q(s.brand)).append(",\n    'items' => [\n");
        for (Item i : s.items) {
            b.append("        ['label' => ").append(q(i.label.strip()));
            if (!i.route.isBlank()) {
                b.append(", 'route' => ").append(q(i.route.strip()));
            } else {
                b.append(", 'url' => ").append(q(i.url.strip()));
            }
            if (!i.group.isBlank()) {
                b.append(", 'group' => ").append(q(i.group.strip()));
            }
            b.append("],\n");
        }
        b.append("    ],\n];\n");
        return b.toString();
    }

    private void layout() {
        String before = current(s.layout);
        boolean crlf = before.contains("\r\n");
        String t = before.replace("\r\n", "\n");
        if (t.contains("vendor.jrmenu.menu")) {
            return;
        }
        String include = MARK + "\n    @include('vendor.jrmenu.menu')";
        Matcher nav = Pattern.compile("(?m)^([ \\t]*)@include\\(\\s*['\"]layouts\\.navigation['\"]\\s*\\)").matcher(t);
        String after;
        if (s.replaceNav && nav.find()) {
            String ind = nav.group(1);
            after = t.substring(0, nav.start()) + ind + "{{-- " + nav.group().strip() + " --}}\n" + ind + MARK + "\n" + ind
                    + "@include('vendor.jrmenu.menu')" + t.substring(nav.end());
        } else {
            int body = t.indexOf("<body");
            int end = body < 0 ? -1 : PhpEdit.tagEnd(t, body);
            if (end < 0) {
                notes.add(s.layout + " has no <body>: put @include('vendor.jrmenu.menu') where the menu goes.");
                return;
            }
            after = t.substring(0, end) + "\n    " + include + t.substring(end);
        }
        edit(s.layout, crlf ? after.replace("\n", "\r\n") : after, "The menu at the top of every page of this layout");
        if (!s.replaceNav && nav.reset().find()) {
            notes.add(s.layout + " keeps its own navigation (layouts.navigation) under the new menu: choose \"Use it in place of the "
                    + "layout's navigation\" to have only the new one.");
        }
    }

    String tests() {
        return "<?php\n\nnamespace Tests\\Feature;\n\nuse App\\Support\\JrMenu\\Menu;\nuse Illuminate\\Support\\Facades\\Route;\nuse Tests\\TestCase;\n\n"
                + "/** The menu (made by JR NetBeans Pilot). */\nclass JrMenuTest extends TestCase\n{\n"
                + "    public function test_links_groups_and_routes_that_are_gone(): void\n    {\n"
                + "        Route::get('/_jrmenu-test', fn () => 'ok')->name('jrmenu.test');\n"
                + "        Route::getRoutes()->refreshNameLookups();\n"
                + "        config(['jraccess.pages' => array_merge((array) config('jraccess.pages', []), ['jrmenu.test' => ['guest']])]);\n"
                + "        config(['jrmenu.items' => [\n"
                + "            ['label' => 'Test', 'route' => 'jrmenu.test'],\n"
                + "            ['label' => 'Gone', 'route' => 'no.such.route'],\n"
                + "            ['label' => 'Inside', 'route' => 'jrmenu.test', 'group' => 'Group'],\n"
                + "            ['label' => 'Empty', 'route' => 'no.such.route', 'group' => 'Nothing'],\n"
                + "            ['label' => 'Site', 'url' => 'https://example.com'],\n"
                + "        ]]);\n"
                + "        $items = Menu::items();\n"
                + "        $this->assertSame(['Test', 'Group', 'Site'], array_column($items, 'label'));\n"
                + "        $this->assertSame('Inside', $items[1]['children'][0]['label']);\n"
                + "        $this->assertStringEndsWith('/_jrmenu-test', $items[0]['href']);\n"
                + "    }\n}\n";
    }
}
