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
package net.microrepair.jrnetbeanspilot.laravel.builder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.Json;
import net.microrepair.jrnetbeanspilot.laravel.ProjectInfo;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.24.0-0.26.0: the jrui widgets (data management, scheduling and chat, buttons, popups, navigation, layout, editors). */
class BuilderWidgetsTest {

    @TempDir
    Path dir;

    private LaravelProfile profile() throws Exception {
        TestProject t = new TestProject(dir).laravel(11);
        for (String m : new String[] {"Task", "Visit", "Message", "Folder"}) {
            t.file("app/Models/" + m + ".php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass " + m
                    + " extends Model\n{\n}\n");
        }
        return LaravelProfile.of(dir, ProjectInfo.detect(dir, ""));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> design(String json) {
        return (Map<String, Object>) Json.parse(json);
    }

    private static String text(PageWriter.Result r, String path) {
        for (Change c : r.changes) {
            if (c.path.equals(path)) {
                return c.after;
            }
        }
        throw new AssertionError(path + " not in " + r.changes.stream().map(c -> c.path).toList());
    }

    static final String PAGE = "{\"title\": \"Plan\", \"name\": \"plan\", \"items\": ["
            + "{\"type\": \"treelist\", \"title\": \"Folders\", \"lines\": \"Docs | 2\\n  A.pdf | 1\", \"labels\": \"Name, Files\"},"
            + "{\"type\": \"scheduler\", \"data\": \"model\", \"model\": \"Visit\", \"ctitle\": \"title\", \"start\": \"starts_at\", \"end\": \"ends_at\", \"edit\": true, \"view\": \"month\"},"
            + "{\"type\": \"gantt\", \"data\": \"model\", \"model\": \"Task\", \"ctitle\": \"name\", \"start\": \"starts_on\", \"end\": \"ends_on\", \"progress\": \"done\", \"parent\": \"parent_id\"},"
            + "{\"type\": \"chat\", \"data\": \"model\", \"model\": \"Message\", \"text\": \"body\", \"author\": \"author\", \"user\": \"user_id\"},"
            + "{\"type\": \"treelist\", \"data\": \"model\", \"model\": \"Folder\", \"columns\": \"name, size, DROP TABLE\", \"parent\": \"parent_id\", \"edit\": true},"
            + "{\"type\": \"popup\", \"trigger\": \"Details\", \"title\": \"More\", \"children\": [{\"type\": \"paragraph\", \"text\": \"Inside the popup\"}]},"
            + "{\"type\": \"splitter\", \"children\": [{\"type\": \"card\", \"title\": \"Left\", \"children\": []}, {\"type\": \"paragraph\", \"text\": \"Right\"}]},"
            + "{\"type\": \"menu\", \"lines\": \"Home = /\\nSales\\n  Orders = /orders\", \"orient\": \"sideways\"},"
            + "{\"type\": \"buttongroup\", \"mode\": \"choice\", \"name\": \"period\", \"lines\": \"Day\\nWeek\"},"
            + "{\"type\": \"validation\"},"
            + "{\"type\": \"fab\", \"icon\": \"+\", \"lines\": \"</script><script>alert(1)</script> = #\"}]}";

    @Test
    void checksTheValues() {
        Map<String, Object> d = design(PAGE);
        Design.normalize(d);
        List<Map<String, Object>> all = Design.all(d);
        Map<String, Object> menu = all.stream().filter(n -> Design.type(n).equals("menu")).findFirst().get();
        assertEquals("horizontal", menu.get("orient"), "an unknown choice is the first one");
        Map<String, Object> folders = all.stream().filter(n -> "Folder".equals(n.get("model"))).findFirst().get();
        assertEquals("name,size,drop_table", folders.get("columns"), "column names are made safe");
        assertEquals("treelist", folders.get("wname"));
        Map<String, Object> visits = all.stream().filter(n -> "Visit".equals(n.get("model"))).findFirst().get();
        assertEquals("scheduler", visits.get("wname"));
        assertEquals(520, visits.get("height"), "the default height");
        assertTrue(Widgets.saves(visits));
        Map<String, Object> typed = all.get(0);
        assertEquals("fixed", typed.get("data"));
        assertFalse(Widgets.saves(typed));
        assertTrue(Design.usesJrui(d));
        // a modal has no controller: typed rows, no saving
        Map<String, Object> modal = design("{\"kind\": \"modal\", \"items\": [{\"type\": \"list\", \"data\": \"model\", \"model\": \"Task\", "
                + "\"edit\": true}]}");
        List<String> w = Design.normalize(modal);
        assertEquals("fixed", Design.all(modal).get(0).get("data"));
        assertTrue(w.stream().anyMatch(x -> x.contains("need the page's controller")), w.toString());
        // the builder's description
        String js = Widgets.script();
        assertTrue(js.startsWith("window.JR_WIDGETS = [") && js.contains("\"type\":\"scheduler\"") && js.contains("\"container\":true"));
        assertEquals(28, Widgets.ALL.size());
    }

    @Test
    void viewControllerAndRoutes() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(PAGE), "");
        assertFalse(r.blocked, r.message);
        String v = text(r, "resources/views/pages/plan.blade.php");
        assertTrue(v.contains("<div class=\"jrui-w jrui-w-treelist\" data-jrui=\"treelist\" data-jrui-data=\"fixed\" data-jrui-title=\"Folders\""
                + " data-jrui-labels=\"Name, Files\""), v);
        assertTrue(v.contains("<script type=\"application/json\">{\"lines\":[\"Docs | 2\",\"  A.pdf | 1\"]}</script>"), v);
        assertTrue(v.contains("data-jrui-save=\"{{ route('plan.w.scheduler') }}\"") && v.contains("@json($visitRows)"), v);
        assertTrue(v.contains("data-jrui-me=\"{{ optional(auth()->user())->name }}\""), "the chat knows the user's messages");
        assertTrue(v.contains("data-jrui-value=\"{{ old('period') }}\""), v);
        assertTrue(v.contains("<div class=\"jrui-w-body\">") && v.contains("Inside the popup"), v);
        assertTrue(v.contains("<div class=\"jrui-pane\">"), "each part of a splitter is a pane");
        assertTrue(v.contains("@foreach ($errors->all() as $message)"), "the validation summary lists the server's errors");
        assertFalse(v.contains("</script><script>alert(1)"), "typed rows cannot close the script: " + v);
        assertTrue(v.contains("<\\/script>"), v);
        String c = text(r, "app/Http/Controllers/PlanController.php");
        assertTrue(c.contains("'visitRows' => \\App\\Support\\JrBuilder\\JrWidget::rows(Visit::query(), ['title', 'starts_at', 'ends_at'], '', 500),"), c);
        assertTrue(c.contains("JrWidget::rows(Task::query(), ['name', 'starts_on', 'ends_on', 'done', 'parent_id'], '', 500)"), c);
        assertTrue(c.contains("public function wScheduler(Request $request): JsonResponse"), c);
        assertTrue(c.contains("// @jrpilot-keep w-scheduler begin"), c);
        assertTrue(c.contains("JrWidget::save($request, Visit::query(), ['title', 'starts_at', 'ends_at'], ['create' => true, 'delete' => true, "
                + "'dates' => ['starts_at', 'ends_at'], 'columns' => ['title', 'starts_at', 'ends_at']]);"), c);
        assertTrue(c.contains("JrWidget::save($request, Message::query(), ['body', 'author', 'user_id'], ['create' => true, 'update' => false, "
                + "'text' => 'body', 'author' => 'author', 'user' => 'user_id', 'columns' => ['body', 'author', 'user_id', 'created_at']]);"), c);
        assertTrue(c.contains("JrWidget::save($request, Folder::query(), ['name', 'size', 'drop_table'], ['create' => true, 'delete' => true, "
                + "'parent' => 'parent_id'"), c);
        assertFalse(c.contains("public function wGantt("), "the Gantt chart does not save (Changes are saved is off)");
        String routes = text(r, "routes/web.php");
        assertTrue(routes.contains("Route::post('/pages/plan/w/scheduler', [PlanController::class, 'wScheduler'])->name('plan.w.scheduler');"), routes);
        assertTrue(routes.contains("->name('plan.w.chat');") && routes.contains("->name('plan.w.treelist');"), routes);
        String helper = text(r, "app/Support/JrBuilder/JrWidget.php");
        assertTrue(helper.contains("public static function save(") && helper.contains("array_intersect_key"), "only allowed columns");
        assertTrue(text(r, "public/vendor/jrpilot/jrui.js").contains("widgets.scheduler"));
    }

    @Test
    void readBack() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(PAGE), "");
        String v = text(r, "resources/views/pages/plan.blade.php");
        List<Map<String, Object>> parts = Design.all(Json.obj("type", "box", "children", new java.util.ArrayList<Object>(new BladeImporter(p).fragment(v, false))));
        Map<String, Object> tree = parts.stream().filter(n -> Design.type(n).equals("treelist")).findFirst().get();
        assertEquals("Docs | 2\n  A.pdf | 1", tree.get("lines"));
        assertEquals("Name, Files", tree.get("labels"));
        Map<String, Object> sched = parts.stream().filter(n -> Design.type(n).equals("scheduler")).findFirst().get();
        assertEquals("model", sched.get("data"));
        assertEquals("Visit", sched.get("model"));
        assertEquals("month", sched.get("view"));
        assertEquals(Boolean.TRUE, sched.get("edit"));
        Map<String, Object> popup = parts.stream().filter(n -> Design.type(n).equals("popup")).findFirst().get();
        assertEquals("Details", popup.get("trigger"));
        assertEquals("paragraph", Design.type(Design.children(popup).get(0)));
        Map<String, Object> split = parts.stream().filter(n -> Design.type(n).equals("splitter")).findFirst().get();
        assertEquals(2, Design.children(split).size(), Json.write(split));
        Map<String, Object> fab = parts.stream().filter(n -> Design.type(n).equals("fab")).findFirst().get();
        assertTrue(Json.str(fab, "lines", "").startsWith("</script>"), "typed rows come back as typed: " + fab.get("lines"));
        assertNotNull(parts.stream().filter(n -> Design.type(n).equals("validation")).findFirst().orElse(null));
    }

    @Test
    void dataGridFilterAndFieldEditors() throws Exception {
        LaravelProfile p = profile();
        Map<String, Object> d = design("{\"title\": \"F\", \"name\": \"f\", \"items\": [{\"type\": \"datasource\", \"name\": \"tasks\", \"model\": \"Task\"},"
                + "{\"type\": \"datagrid\", \"source\": \"tasks\", \"filter\": true, \"columns\": [{\"field\": \"name\", \"label\": \"Name\"}]},"
                + "{\"type\": \"form\", \"children\": [{\"type\": \"textarea\", \"name\": \"bio\", \"label\": \"Bio\", \"ui\": \"wysiwyg\"},"
                + "{\"type\": \"text\", \"name\": \"price\", \"label\": \"Price\", \"ui\": \"range\", \"min\": \"0\", \"max\": \"500\"},"
                + "{\"type\": \"text\", \"name\": \"fruit\", \"label\": \"Fruit\", \"ui\": \"autocomplete\", \"suggest\": \"Apple\\nPear\"},"
                + "{\"type\": \"text\", \"name\": \"note\", \"label\": \"Note\", \"ui\": \"speech\", \"lang\": \"es-PR\"},"
                + "{\"type\": \"select\", \"name\": \"color\", \"label\": \"Color\", \"ui\": \"dropdownbox\", \"options\": [{\"value\": \"r\", \"label\": \"Red\"}]},"
                + "{\"type\": \"text\", \"name\": \"dates\", \"label\": \"Dates\", \"ui\": \"daterange\"}]}]}");
        PageWriter.Result r = new PageWriter(p).build(d, "");
        String v = text(r, "resources/views/pages/f.blade.php");
        assertTrue(v.contains("data-jrui-filter=\"1\""), v);
        assertTrue(v.contains("data-jrui=\"wysiwyg\""), v);
        assertTrue(v.contains("data-jrui=\"range\" data-jrui-min=\"0\" data-jrui-max=\"500\""), v);
        assertTrue(v.contains("data-jrui=\"autocomplete\" data-jrui-list=\"Apple&#10;Pear\""), v);
        assertTrue(v.contains("data-jrui=\"speech\" data-jrui-lang=\"es-PR\""), v);
        assertTrue(v.contains("data-jrui=\"dropdownbox\""), v);
        assertTrue(v.contains("data-jrui=\"daterange\""), v);
        String data = text(r, "app/Support/JrBuilder/JrData.php");
        assertTrue(data.contains("private function rules(Builder $w, array $group, array $plain, int $depth)"), "the filter builder's conditions");
        int i = v.indexOf("data-jrui=\"datagrid\"");
        Map<String, Object> g = new BladeImporter(p).fragment(v.substring(v.lastIndexOf("<div", i), v.indexOf("</div>", i) + 6), false).get(0);
        assertEquals(Boolean.TRUE, g.get("filter"));
    }
}
