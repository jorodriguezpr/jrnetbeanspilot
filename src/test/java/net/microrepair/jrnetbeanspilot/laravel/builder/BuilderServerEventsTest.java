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

import java.nio.file.Files;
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

/** 0.21.0: server events (PHP through Ajax), data sources, bound fields and navigators of the Visual Builder. */
class BuilderServerEventsTest {

    @TempDir
    Path dir;

    private LaravelProfile profile() throws Exception {
        new TestProject(dir).laravel(11).file("app/Models/Customer.php", "<?php\n\nnamespace App\\Models;\n\nuse "
                + "Illuminate\\Database\\Eloquent\\Model;\n\nclass Customer extends Model\n{\n}\n");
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

    static final String DESK = "{\"title\": \"Customer desk\", \"name\": \"desk\", \"items\": ["
            + "{\"type\": \"datasource\", \"model\": \"Customer\", \"order\": \"name\"},"
            + "{\"type\": \"form\", \"datasource\": \"customers\", \"children\": ["
            + "  {\"type\": \"navigator\"},"
            + "  {\"type\": \"text\", \"label\": \"Name\", \"required\": true},"
            + "  {\"type\": \"email\", \"label\": \"Email\", \"datafield\": \"email_address\"},"
            + "  {\"type\": \"number\", \"label\": \"Score\", \"ui\": \"rating\", \"server\": {\"change\": \"scoreChange\"}},"
            + "  {\"type\": \"text\", \"label\": \"Note\", \"datasource\": \"none\"},"
            + "  {\"type\": \"password\", \"label\": \"Secret\"},"
            + "  {\"type\": \"submit\", \"text\": \"Save\"}]},"
            + "{\"type\": \"button\", \"text\": \"Check\", \"action\": \"button\", \"attrs\": {\"id\": \"check\"}, "
            + "\"server\": {\"click\": \"checkClick\", \"dblclick\": \"nope\"}, \"server_code\": {\"click\": "
            + "\"$page->status->text = 'Checked';\"}},"
            + "{\"type\": \"button\", \"text\": \"Store\", \"action\": \"button\", \"server\": {\"click\": \"store\"}},"
            + "{\"type\": \"paragraph\", \"text\": \"Ready\", \"attrs\": {\"id\": \"status\"}}]}";

    @Test
    void normalizeServerEventsAndBindings() {
        Map<String, Object> d = design(DESK);
        List<String> w = Design.normalize(d);
        Map<String, Object> src = Design.dataSources(d).get(0);
        assertEquals("customers", Json.str(src, "name", ""), "named after the model's table");
        Map<String, Object> nav = Design.all(d).stream().filter(n -> Design.type(n).equals("navigator")).findFirst().get();
        assertEquals("customers", Json.str(nav, "source", ""), "a navigator takes the page's only data source");
        assertEquals(Design.NAV_BUTTONS, nav.get("buttons"));
        Map<String, String> by = new java.util.HashMap<>();
        Design.bindings(d).forEach((f, b) -> by.put(Json.str(f, "name", ""), b[0] + "." + b[1]));
        assertEquals("customers.name", by.get("name"), "fields take their form's data source");
        assertEquals("customers.email_address", by.get("email"), "DataField names the column");
        assertFalse(by.containsKey("note"), "None keeps a field out");
        assertFalse(by.containsKey("secret"), "a password is never bound");
        List<Object[]> evs = Design.serverEvents(d);
        assertEquals(3, evs.size(), "dblclick is not a server event");
        assertTrue(w.stream().anyMatch(x -> x.contains("no server event dblclick")));
        assertTrue(evs.stream().anyMatch(e -> e[2].equals("store2")), "a controller's own method name is taken");
        assertTrue(w.stream().anyMatch(x -> x.contains("'store' was taken")));
    }

    @Test
    void onlyOnBladePagesWithAController() {
        Map<String, Object> d = design(DESK);
        d.put("stack", "livewire");
        List<String> w = Design.normalize(d);
        assertTrue(Design.serverEvents(d).isEmpty());
        assertTrue(Design.dataSources(d).isEmpty());
        assertTrue(w.stream().anyMatch(x -> x.startsWith("Server events and fields bound to a data source need")));
        Map<String, Object> m = design(DESK);
        m.put("kind", "module");
        m.put("save", "new");
        m.put("model", "Customer");
        Design.normalize(m);
        assertTrue(Design.serverEvents(m).isEmpty());
    }

    @Test
    void viewControllerRoutesAndHelpers() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(DESK), "");
        assertFalse(r.blocked, r.message);
        String v = text(r, "resources/views/pages/desk.blade.php");
        assertTrue(v.contains("<div data-jrui=\"datasource\" data-jrui-name=\"customers\" data-jrui-record=\"{{ route('desk.data."
                + "customers.record') }}\" data-jrui-save=\"{{ route('desk.data.customers.save') }}\" data-jrui-delete=\"{{ route("
                + "'desk.data.customers.delete') }}\" hidden></div>"), v);
        assertTrue(v.contains("data-jrui-source=\"customers\""), "the bound form");
        assertTrue(v.contains("<div data-jrui=\"navigator\" data-jrui-source=\"customers\" data-jrui-buttons=\"first,prior,next,"
                + "last,new,save,delete,refresh\">"), v);
        assertTrue(v.contains("name=\"name\"") && v.contains("data-jrui-bind=\"customers\""));
        assertTrue(v.contains("data-jrui-bind=\"customers\" data-jrui-field=\"email_address\""), v);
        assertTrue(v.contains("data-jrui-server=\"change\" data-jrui-server-change=\"{{ route('desk.events.scoreChange') }}\""), v);
        assertTrue(v.contains("id=\"check\" data-jrui-server=\"click\" data-jrui-server-click=\"{{ route('desk.events.checkClick') }}\""), v);
        assertTrue(v.contains("<span hidden data-jrui-token=\"{{ csrf_token() }}\"></span>"), "the token for Ajax");
        String c = text(r, "app/Http/Controllers/DeskController.php");
        assertTrue(c.contains("public function checkClick(Request $request): JsonResponse\n    {\n        $page = JrPage::from($request);\n"
                + "        // @jrpilot-keep event-checkClick begin\n        $page->status->text = 'Checked';\n"
                + "        // @jrpilot-keep event-checkClick end\n\n        return $page->response();\n    }"), c);
        assertTrue(c.contains("// @jrpilot-keep event-scoreChange begin\n        // Read the page's fields"), "a new event's template");
        assertTrue(c.contains("public function store2(Request $request): JsonResponse"));
        assertTrue(c.contains("private function customersQuery(): Builder\n    {\n        // @jrpilot-keep data-customers begin\n"
                + "        return Customer::query();\n        // @jrpilot-keep data-customers end\n    }"), c);
        assertTrue(c.contains("return JrData::of($this->customersQuery(), ['name' => 'name', 'email' => 'email_address', "
                + "'score' => 'score'], 'name', 'asc');"), c);
        assertTrue(c.contains("public function customersSave(Request $request): JsonResponse\n    {\n        $data = $request->validate([\n"
                + "            'name' => ['required', 'string', 'max:255'],"), c);
        assertTrue(c.contains("use App\\Support\\JrBuilder\\JrPage;") && c.contains("use App\\Support\\JrBuilder\\JrData;")
                && c.contains("use Illuminate\\Database\\Eloquent\\Builder;") && c.contains("use App\\Models\\Customer;"));
        String routes = text(r, "routes/web.php");
        assertTrue(routes.contains("Route::post('/pages/desk/events/check-click', [DeskController::class, 'checkClick'])"
                + "->name('desk.events.checkClick');"), routes);
        assertTrue(routes.contains("Route::post('/pages/desk/data/customers/record', [DeskController::class, 'customersRecord'])"
                + "->name('desk.data.customers.record');"), routes);
        assertTrue(routes.contains("'customersDelete'])->name('desk.data.customers.delete');"));
        assertTrue(text(r, "app/Support/JrBuilder/JrPage.php").contains("class JrPage"));
        assertTrue(text(r, "app/Support/JrBuilder/JrData.php").contains("class JrData"));
        assertTrue(text(r, "public/vendor/jrpilot/jrui.js").contains("widgets.navigator"));
        assertTrue(r.notes.stream().anyMatch(x -> x.contains("anyone who opens the page can run them")));
    }

    @Test
    void eventCodeIsKeptWhenThePageIsBuiltAgain() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(DESK), "");
        String c = text(r, "app/Http/Controllers/DeskController.php");
        String mine = c.replace("        $page->status->text = 'Checked';\n", "        $total = 2 + 2;\n        $page->status->text = "
                + "\"Total $total\";\n").replace("        return Customer::query();\n", "        return Customer::query()->where("
                + "'active', true);\n");
        new TestProject(dir).file("app/Http/Controllers/DeskController.php", mine).file("routes/web.php", text(r, "routes/web.php"));
        LaravelProfile p2 = LaravelProfile.of(dir, ProjectInfo.detect(dir, ""));
        Map<String, Object> d = design(DESK);
        PageWriter.Result again = new PageWriter(p2).build(d, "");
        assertTrue(again.changes.stream().noneMatch(ch -> ch.path.endsWith("DeskController.php")), "nothing to change in it");
        Map<String, Object> d2 = design(DESK);
        Design.normalize(d2);
        String c2 = new PageWriter(p2).files(d2, "").get("app/Http/Controllers/DeskController.php").text;
        assertTrue(c2.contains("$page->status->text = \"Total $total\";"), "the event's code is kept: " + c2);
        assertTrue(c2.contains("return Customer::query()->where('active', true);"), "the data source's query is kept");
        // the event is taken away: its code goes, and the review says so
        Map<String, Object> d3 = design(DESK.replace("\"server\": {\"click\": \"checkClick\", \"dblclick\": \"nope\"}, ", ""));
        PageWriter.Result gone = new PageWriter(p2).build(d3, "");
        assertTrue(gone.notes.stream().anyMatch(x -> x.contains("block event-checkClick had code")), gone.notes.toString());
    }

    @Test
    void readBack() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(DESK), "");
        String v = text(r, "resources/views/pages/desk.blade.php");
        BladeImporter imp = new BladeImporter(p);
        List<Map<String, Object>> parts = imp.fragment(v.substring(v.indexOf("<form"), v.indexOf("</form>") + 7), false);
        Map<String, Object> form = parts.get(0);
        assertEquals("customers", Json.str(form, "datasource", ""), Json.write(form));
        Map<String, Map<String, Object>> f = new java.util.HashMap<>();
        Design.all(Json.obj("items", new java.util.ArrayList<Object>(parts))).forEach(x -> f.put(Json.str(x, "name",
                Design.type(x)), x));
        assertEquals("customers", Json.str(f.get("email"), "datasource", ""));
        assertEquals("email_address", Json.str(f.get("email"), "datafield", ""));
        assertEquals("scoreChange", Design.serverOf(f.get("score")).get("change"));
        assertFalse(f.get("score").get("attrs") instanceof Map && ((Map<?, ?>) f.get("score").get("attrs")).keySet().stream()
                .anyMatch(k -> String.valueOf(k).startsWith("data-jrui")), "no jrui attributes kept as attributes");
        assertEquals("navigator", Design.type(f.get("navigator")));
        List<Map<String, Object>> ds = new BladeImporter(p).fragment(v.substring(v.indexOf("<div data-jrui=\"datasource\""),
                v.indexOf("hidden></div>") + 13), false);
        assertEquals("datasource", Design.type(ds.get(0)));
        assertEquals("customers", Json.str(ds.get(0), "name", ""));
        List<Map<String, Object>> btn = new BladeImporter(p).fragment(v.substring(v.indexOf("<button type=\"button\""),
                v.indexOf("</button>", v.indexOf("<button type=\"button\"")) + 9), false);
        assertEquals("checkClick", Design.serverOf(btn.get(0)).get("click"), Json.write(btn));
    }

    @Test
    void serverCodeThroughTheBuilder() throws Exception {
        profile();
        BuilderServer s = new BuilderServer(dir, new BuilderServer.Host() {
            @Override
            public net.microrepair.jrnetbeanspilot.laravel.expert.LaravelExpert.Ai ai() {
                return null;
            }

            @Override
            public void review(Path root, String message, List<String> notes, List<Change> changes) {
                for (Change c : changes) {
                    try {
                        Path f = root.resolve(c.path);
                        Files.createDirectories(f.getParent());
                        Files.writeString(f, c.after);
                    } catch (java.io.IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                }
            }

            @Override
            public void written(Path root, String message, net.microrepair.jrnetbeanspilot.laravel.ChangeJournal.Turn t) {
            }

            @Override
            public String php() {
                return "php";
            }

            @Override
            public Path schemaCache() {
                return dir.resolve("cache");
            }
        });
        Map<String, Object> d = design(DESK);
        Design.normalize(d);
        String scoreId = Design.all(d).stream().filter(n -> Json.str(n, "name", "").equals("score")).findFirst().get().get("id")
                .toString();
        Map<String, Object> before = s.api("servercode", Json.obj("design", d, "id", scoreId, "event", "change"));
        assertEquals(false, before.get("built"));
        assertTrue(Json.str(before, "code", "").startsWith("// Read the page's fields"), Json.write(before));
        Map<String, Object> keep = s.api("serverset", Json.obj("design", d, "id", scoreId, "event", "change", "code",
                "$page->status->text = 'Score ' . $page->score->value;"));
        assertEquals(false, keep.get("written"), "not built yet: the builder keeps it in the design");
        s.api("build", Json.obj("design", d));
        Path ctl = dir.resolve("app/Http/Controllers/DeskController.php");
        assertTrue(Files.isRegularFile(ctl));
        Map<String, Object> after = s.api("servercode", Json.obj("design", d, "id", scoreId, "event", "change"));
        assertEquals(true, after.get("built"));
        assertTrue(Json.num(after, "line", 0) > 0);
        Map<String, Object> w = s.api("serverset", Json.obj("design", d, "id", scoreId, "event", "change", "code",
                "if ($page->score->value > 3) {\n    $page->status->text = 'Great';\n}"));
        assertEquals(true, w.get("written"), Json.write(w));
        String now = Files.readString(ctl);
        assertTrue(now.contains("        if ($page->score->value > 3) {\n            $page->status->text = 'Great';\n        }\n"
                + "        // @jrpilot-keep event-scoreChange end"), now);
        assertNotNull(s.api("servercode", Json.obj("design", d, "id", scoreId, "event", "click")).get("error"));
    }

    @Test
    void aSecondPageSharesTheHelpers() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(DESK), "");
        new TestProject(dir).file("app/Support/JrBuilder/JrPage.php", text(r, "app/Support/JrBuilder/JrPage.php"))
                .file("app/Support/JrBuilder/JrData.php", text(r, "app/Support/JrBuilder/JrData.php"));
        PageWriter.Result other = new PageWriter(LaravelProfile.of(dir, ProjectInfo.detect(dir, ""))).build(design(
                DESK.replace("\"name\": \"desk\"", "\"name\": \"desk-two\"")), "");
        assertFalse(other.blocked, other.message);
    }
}
