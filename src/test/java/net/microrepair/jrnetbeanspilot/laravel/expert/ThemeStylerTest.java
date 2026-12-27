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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.microrepair.jrnetbeanspilot.laravel.ProjectInfo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.11.0: the Style expert (theme settings, stylesheet, the set of files, wrappers, apply again, remove). */
class ThemeStylerTest {

    @TempDir
    Path dir;

    private static final String INDEX = "@extends('layouts.app')\n\n@section('title', 'Orders')\n\n@section('content')\n"
            + "    <div class=\"container py-4\">\n        <h1>Orders</h1>\n        @include('partials.alerts')\n"
            + "        @include('orders.partials.tabs')\n        <table class=\"table\"><tr><td>1</td></tr></table>\n"
            + "    </div>\n@endsection\n\n@push('modals')\n    @include('orders.modals.delete')\n@endpush\n\n"
            + "@push('scripts')\n    @include('orders.partials.scripts')\n@endpush\n";

    private void file(String name, String text) throws Exception {
        Path p = dir.resolve(name);
        Files.createDirectories(p.getParent());
        Files.writeString(p, text, StandardCharsets.UTF_8);
    }

    private String read(String name) throws Exception {
        return Files.readString(dir.resolve(name), StandardCharsets.UTF_8);
    }

    private LaravelProfile project() throws Exception {
        file("artisan", "#!/usr/bin/env php\n");
        file("composer.json", "{\"require\": {\"php\": \"^8.2\", \"laravel/framework\": \"^11.0\"}}");
        file("package.json", "{\"devDependencies\": {\"bootstrap\": \"^5.3\", \"vite\": \"^6\"}}");
        file("resources/views/layouts/app.blade.php", "<html><head>@stack('styles')</head><body>@yield('content')"
                + "@stack('modals')@stack('scripts')</body></html>\n");
        file("resources/views/orders/index.blade.php", INDEX);
        file("resources/views/orders/create.blade.php", "@extends('layouts.app')\n@section('content')\n"
                + "<form method=\"POST\" action=\"{{ route('orders.store') }}\">\n    @csrf\n    @include('orders._form')\n"
                + "    <button type=\"submit\" class=\"btn btn-primary\">Save</button>\n</form>\n@endsection\n");
        file("resources/views/orders/edit.blade.php", "@extends('layouts.app')\n@section('content')\n"
                + "<form method=\"POST\">\n    @csrf @method('PUT')\n    @include('orders._form')\n</form>\n@endsection\n");
        file("resources/views/orders/show.blade.php", "@extends('layouts.app')\n@section('content')\n<dl><dt>Total</dt>"
                + "<dd>{{ $order->total }}</dd></dl>\n@endsection\n");
        file("resources/views/orders/_form.blade.php", "<div class=\"mb-3\">\n    <label class=\"form-label\">Total</label>\n"
                + "    <input class=\"form-control\" name=\"total\">\n</div>\n");
        file("resources/views/orders/partials/tabs.blade.php", "<ul class=\"nav nav-tabs\" role=\"tablist\">\n"
                + "    <li><a class=\"nav-link active\" data-bs-toggle=\"tab\" href=\"#general\">General</a></li>\n"
                + "    <li><a class=\"nav-link\" data-bs-toggle=\"tab\" href=\"#items\">Items</a></li>\n</ul>\n"
                + "<div class=\"tab-content\">\n    <div class=\"tab-pane active\" id=\"general\">@include('orders.tabs.general')"
                + "</div>\n    <div class=\"tab-pane\" id=\"items\">@include('orders.tabs.items')</div>\n</div>\n");
        file("resources/views/orders/tabs/general.blade.php", "<p>General</p>\n");
        file("resources/views/orders/tabs/items.blade.php", "<table class=\"table\"><tr><td>Item</td></tr></table>\n"
                + "<div class=\"modal fade\" id=\"addItem\" tabindex=\"-1\"><div class=\"modal-dialog\"><div "
                + "class=\"modal-content\">Add</div></div></div>\n");
        file("resources/views/orders/modals/delete.blade.php", "<div class=\"modal fade\" id=\"deleteOrder\">\n"
                + "    <div class=\"modal-dialog\"><div class=\"modal-content\">Delete?</div></div>\n</div>\n");
        file("resources/views/orders/partials/scripts.blade.php", "<script>\n    console.log('orders');\n</script>\n");
        file("resources/views/partials/alerts.blade.php", "@if (session('status'))<div class=\"alert alert-success\">"
                + "{{ session('status') }}</div>@endif\n");
        file("resources/views/dashboard.blade.php", "@extends('layouts.app')\n@section('content')\n@include('partials.alerts')\n"
                + "@endsection\n");
        return LaravelProfile.of(dir, ProjectInfo.detect(dir, ""));
    }

    private static Map<String, Change> byPath(List<Change> l) {
        Map<String, Change> m = new LinkedHashMap<>();
        l.forEach(c -> m.put(c.path, c));
        return m;
    }

    private void write(List<Change> changes) throws Exception {
        for (Change c : changes) {
            file(c.path, c.after);
        }
    }

    private static ThemeStyler.Plan plan(String name, ThemeSpec s) {
        ThemeStyler.Plan p = new ThemeStyler.Plan();
        p.name = name;
        p.spec = s;
        return p;
    }

    @Test
    void findsTheWholeModuleFromAnIncludedFile() throws Exception {
        ThemeStyler st = new ThemeStyler(project());
        ThemeStyler.Target t = st.target("resources/views/orders/_form.blade.php");
        assertEquals("module", t.kind);
        assertEquals("orders", t.suggestedName);
        assertEquals("styles", t.stack);
        List<String> pages = t.pages().stream().map(f -> f.view).toList();
        assertTrue(pages.containsAll(List.of("orders.index", "orders.create", "orders.edit", "orders.show")), pages.toString());
        assertEquals("part", t.file("resources/views/orders/tabs/items.blade.php").role);
        assertEquals(1, t.file("resources/views/orders/tabs/items.blade.php").modals);
        assertEquals("shared", t.file("resources/views/partials/alerts.blade.php").role, "the dashboard includes it too");
        assertTrue(t.file("resources/views/orders/modals/delete.blade.php").outside, "included in @push('modals')");
        assertFalse(t.file("resources/views/orders/partials/tabs.blade.php").outside);
        assertTrue(t.file("resources/views/orders/partials/scripts.blade.php").scriptsOnly);
        assertEquals(2, t.file("resources/views/orders/partials/tabs.blade.php").tabs);
    }

    @Test
    void appliesOneThemeToPagesIncludedFilesAndModals() throws Exception {
        ThemeStyler st = new ThemeStyler(project());
        ThemeStyler.Target t = st.target("resources/views/orders/index.blade.php");
        List<String> notes = new ArrayList<>();
        List<Change> ch = st.changes(t, plan("orders", ThemeSpec.preset("royal").spec()), notes);
        Map<String, Change> m = byPath(ch);
        Change css = m.get("public/css/jrtheme-orders.css");
        assertNotNull(css);
        assertTrue(css.create);
        String index = m.get("resources/views/orders/index.blade.php").after;
        assertTrue(index.contains("@section('content')\n    {{-- jrtheme:orders --}}\n    @push('styles')\n"), index);
        assertTrue(index.contains("<div class=\"jrt-orders jrt-page\">\n    <div class=\"container py-4\">"), index);
        assertTrue(index.contains("    </div>\n    </div>{{-- /jrtheme:orders --}}\n@endsection"), index);
        assertTrue(index.contains("{{ asset('css/jrtheme-orders.css') }}?v="), index);
        // every page of the module
        for (String v : List.of("create", "edit", "show")) {
            assertTrue(m.get("resources/views/orders/" + v + ".blade.php").after.contains("jrt-orders jrt-page"), v);
        }
        // the modal shown with @push gets its own wrapper and the class
        String delete = m.get("resources/views/orders/modals/delete.blade.php").after;
        assertTrue(delete.contains("<div class=\"jrt-orders\">"), delete);
        assertTrue(delete.contains("class=\"modal fade jrt-orders\""), delete);
        // a modal inside a tab gets the class only (the page's wrapper is around it)
        String items = m.get("resources/views/orders/tabs/items.blade.php").after;
        assertTrue(items.contains("class=\"modal fade jrt-orders\""), items);
        assertFalse(items.contains("jrtheme:"), items);
        assertFalse(items.contains("class=\"modal-dialog jrt-orders\""), "only the modal root");
        // not changed: a form part inside the wrapper, the shared alerts, the scripts
        assertFalse(m.containsKey("resources/views/orders/_form.blade.php"));
        assertFalse(m.containsKey("resources/views/partials/alerts.blade.php"));
        assertFalse(m.containsKey("resources/views/orders/partials/scripts.blade.php"));
        assertTrue(notes.stream().anyMatch(n -> n.contains("also used by other pages")), notes.toString());
        assertTrue(notes.stream().anyMatch(n -> n.contains("Google Fonts")), notes.toString());
        assertTrue(ThemeStyler.describe(t, plan("orders", ThemeSpec.preset("royal").spec())).contains("2 modals"));
    }

    @Test
    void applyingAgainReplacesAndRemoveGivesTheFilesBack() throws Exception {
        LaravelProfile p = project();
        Map<String, String> original = new LinkedHashMap<>();
        for (String f : List.of("orders/index", "orders/create", "orders/edit", "orders/show", "orders/modals/delete",
                "orders/tabs/items")) {
            original.put(f, read("resources/views/" + f + ".blade.php"));
        }
        ThemeStyler st = new ThemeStyler(p);
        write(st.changes(st.target("resources/views/orders/index.blade.php"), plan("orders",
                ThemeSpec.preset("ocean").spec()), new ArrayList<>()));
        // the same settings again: nothing changes
        st = new ThemeStyler(LaravelProfile.of(dir, ProjectInfo.detect(dir, "")));
        ThemeStyler.Target t = st.target("resources/views/orders/edit.blade.php");
        assertEquals("orders", t.existingName);
        assertNotNull(t.existing, "the settings are read back from the stylesheet");
        assertEquals("ocean", t.existing.preset);
        assertTrue(st.changes(t, plan("orders", t.existing), new ArrayList<>()).isEmpty());
        // other settings: one wrapper still (replaced, not nested)
        ThemeSpec dark = ThemeSpec.preset("midnight").spec();
        write(st.changes(t, plan("orders", dark), new ArrayList<>()));
        String index = read("resources/views/orders/index.blade.php");
        assertEquals(1, count(index, "{{-- jrtheme:orders --}}"), index);
        assertEquals(1, count(index, "{{-- /jrtheme:orders --}}"), index);
        assertEquals(1, count(read("resources/views/orders/tabs/items.blade.php"), "jrt-orders"));
        assertTrue(read("public/css/jrtheme-orders.css").contains("color-scheme: dark"));
        // remove
        st = new ThemeStyler(LaravelProfile.of(dir, ProjectInfo.detect(dir, "")));
        t = st.target("resources/views/orders/index.blade.php");
        ThemeStyler.Plan rm = plan("orders", t.existing);
        rm.remove = true;
        List<String> notes = new ArrayList<>();
        write(st.changes(t, rm, notes));
        for (Map.Entry<String, String> e : original.entrySet()) {
            assertEquals(e.getValue(), read("resources/views/" + e.getKey() + ".blade.php"), e.getKey());
        }
        assertTrue(notes.stream().anyMatch(n -> n.contains("jrtheme-orders.css stays")));
    }

    @Test
    void componentLayoutsAndBodyPages() throws Exception {
        project();
        file("resources/views/layouts/app.blade.php", "<html><body>{{ $slot }}</body></html>\n");
        file("app/View/Components/AppLayout.php", "<?php\n");
        file("resources/views/reports/index.blade.php", "<x-app-layout>\r\n    <x-slot name=\"header\">\r\n"
                + "        <h2>Reports</h2>\r\n    </x-slot>\r\n\r\n    <div class=\"py-12\">\r\n        <p>Body</p>\r\n"
                + "    </div>\r\n</x-app-layout>\r\n");
        file("resources/views/print.blade.php", "<!DOCTYPE html>\n<html>\n<head></head>\n<body class=\"p-4\">\n"
                + "    <h1>Print</h1>\n</body>\n</html>\n");
        ThemeStyler st = new ThemeStyler(LaravelProfile.of(dir, ProjectInfo.detect(dir, "")));
        ThemeStyler.Target t = st.target("resources/views/reports/index.blade.php");
        assertEquals("page", t.kind);
        assertEquals("reports", t.suggestedName);
        String after = byPath(st.changes(t, plan("reports", new ThemeSpec()), new ArrayList<>()))
                .get("resources/views/reports/index.blade.php").after;
        // files are read with \n; the review writes them back with the file's own line endings (CRLF here)
        assertTrue(after.contains("    </x-slot>\n    {{-- jrtheme:reports --}}\n    @once\n"), after);
        assertTrue(after.contains("    </div>\n    </div>{{-- /jrtheme:reports --}}\n</x-app-layout>"), after);
        assertEquals(read("resources/views/reports/index.blade.php").replace("\r\n", "\n"), ThemeStyler.strip(after));
        ThemeStyler.Target pr = st.target("resources/views/print.blade.php");
        String printed = byPath(st.changes(pr, plan("print", new ThemeSpec()), new ArrayList<>()))
                .get("resources/views/print.blade.php").after;
        assertTrue(printed.contains("<body class=\"p-4\">\n    {{-- jrtheme:print --}}"), printed);
        assertTrue(printed.contains("</div>{{-- /jrtheme:print --}}\n</body>"), printed);
    }

    @Test
    void onlyTheFileInTheEditorAndPiecesThatCannotBeWrapped() throws Exception {
        project();
        file("resources/views/orders/row.blade.php", "<tr>\n    <td>{{ $o->id }}</td>\n</tr>\n");
        file("resources/views/orders/lines.blade.php", "@extends('layouts.app')\n@section('content')\n<table>\n"
                + "@foreach ($orders as $o)\n    @include('orders.row')\n@endforeach\n</table>\n@endsection\n");
        ThemeStyler st = new ThemeStyler(LaravelProfile.of(dir, ProjectInfo.detect(dir, "")));
        ThemeStyler.Target t = st.target("resources/views/orders/modals/delete.blade.php");
        ThemeStyler.Plan p = plan("del", new ThemeSpec());
        p.onlySelected = true;
        Map<String, Change> m = byPath(st.changes(t, p, new ArrayList<>()));
        assertEquals(2, m.size(), m.keySet().toString());
        assertTrue(m.get("resources/views/orders/modals/delete.blade.php").after.contains("@once"));
        ThemeStyler.Target row = st.target("resources/views/orders/row.blade.php");
        ThemeStyler.Plan rp = plan("rows", new ThemeSpec());
        rp.onlySelected = true;
        List<String> notes = new ArrayList<>();
        Map<String, Change> rm = byPath(st.changes(row, rp, notes));
        assertFalse(rm.containsKey("resources/views/orders/row.blade.php"));
        assertTrue(notes.stream().anyMatch(n -> n.contains("table row")), notes.toString());
    }

    @Test
    void stylesheetIsScopedBalancedAndReadable() {
        ThemeSpec s = ThemeSpec.preset("sunset").spec();
        String css = ThemeCss.css("orders", s);
        assertTrue(css.startsWith("/* jrtheme:{"));
        int imp = css.indexOf("@import url(\"https://fonts.googleapis.com/css2?family=Poppins");
        assertTrue(imp > 0 && css.indexOf('{', css.indexOf("*/", css.indexOf("*/") + 2)) > imp, "@import before the rules");
        assertEquals(count(css, "{"), count(css, "}"));
        // every rule is inside the theme (no rule for the whole app), except the modal backdrop
        Matcher m = Pattern.compile("(?m)^([^\\s@/*}][^{]*)\\{").matcher(css.replaceAll("(?s)/\\*.*?\\*/", ""));
        while (m.find()) {
            String sel = m.group(1).strip();
            if (sel.equals("from")) {
                continue;
            }
            assertTrue(sel.contains(".jrt-orders"), sel);
        }
        assertTrue(css.contains(".jrt-orders.jrt-orders :is(.btn-primary, button[type=submit]"));
        assertEquals(s.toJson(), ThemeSpec.fromCss(css).toJson());
        // bright main colors get dark text on buttons; every check is readable
        ThemeSpec amber = new ThemeSpec();
        amber.primary = "#fbbf24";
        ThemeCss.Palette p = ThemeCss.palette(amber);
        assertEquals("#0b1220", p.get("on-primary"));
        assertTrue(ThemeCss.contrast(p.get("on-primary"), p.get("btn")) >= 4.5);
        for (ThemeSpec.Preset pr : ThemeSpec.PRESETS) {
            ThemeCss.Palette pp = ThemeCss.palette(pr.spec());
            assertTrue(ThemeCss.contrast(pp.get("on-primary"), pp.get("btn")) >= 4.5, pr.key);
            assertTrue(ThemeCss.contrast(pp.get("link"), pp.get("surface")) >= 4.5, pr.key);
            assertTrue(ThemeCss.contrast(pp.get("text"), pp.get("surface")) >= 7, pr.key);
            assertTrue(ThemeCss.contrast(pp.get("muted"), pp.get("surface")) >= 4.5, pr.key);
            assertEquals(count(ThemeCss.css("x", pr.spec()), "{"), count(ThemeCss.css("x", pr.spec()), "}"), pr.key);
        }
        ThemeSpec sys = new ThemeSpec();
        sys.font = "system";
        assertEquals("", ThemeCss.fontsUrl(sys));
        assertTrue(ThemeCss.preview("orders", s, "the module orders").contains("class=\"jrt-orders jrt-page\""));
    }

    @Test
    void wordsAndRequests() {
        ThemeSpec a = new ThemeSpec();
        ThemeSpec.Words w = a.describe("modern dark purple with round buttons and teal");
        assertTrue(w.any());
        assertEquals("dark", a.mode);
        assertEquals("#9333ea", a.primary);
        assertEquals("#0d9488", a.accent);
        assertEquals("pill", a.radius);
        ThemeSpec b = new ThemeSpec();
        b.describe("algo elegante en azul marino, compacto");
        assertEquals("elegant", b.preset);
        assertEquals("#1e3a8a", b.primary);
        assertEquals("compact", b.density);
        ThemeSpec c = new ThemeSpec();
        c.describe("use #0F766E and Poppins");
        assertEquals("#0f766e", c.primary);
        assertEquals("poppins", c.font);
        assertFalse(new ThemeSpec().describe("hello there").any());
        ThemeSpec d = new ThemeSpec().merge(ThemeSpec.fromAnswer("Sure: {\"primary\": \"#123456\", \"radius\": \"weird\", "
                + "\"buttons\": \"gradient\"}"));
        assertEquals("#123456", d.primary);
        assertEquals("rounded", d.radius, "unknown values are ignored");
        assertEquals("gradient", d.buttons);
        assertNull(ThemeSpec.fromAnswer("no json"));

        assertTrue(ThemeStyler.asked("style this module with a modern blue look"));
        assertTrue(ThemeStyler.asked("/expert cambia los colores del formulario"));
        assertTrue(ThemeStyler.asked("give the modal a new theme"));
        assertFalse(ThemeStyler.asked("crud for products with name, color"));
        assertFalse(ThemeStyler.asked("add a field color to products"));
        assertFalse(ThemeStyler.asked("review this file"));
        assertEquals("orders", ThemeStyler.nameFor("admin.orders.index"));
        assertEquals("t-2024-report", ThemeStyler.slug("2024 Report"));
    }

    private static int count(String s, String part) {
        int n = 0;
        for (int k = s.indexOf(part); k >= 0; k = s.indexOf(part, k + part.length())) {
            n++;
        }
        return n;
    }
}
