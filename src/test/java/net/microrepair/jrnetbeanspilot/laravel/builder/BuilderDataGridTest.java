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

/** 0.22.0: data grids, bound texts and images, lookups, master-detail and fields for a model's columns. */
class BuilderDataGridTest {

    @TempDir
    Path dir;

    private LaravelProfile profile() throws Exception {
        String model = "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass %s extends Model\n{\n}\n";
        new TestProject(dir).laravel(11).file("app/Models/Country.php", String.format(model, "Country"))
                .file("app/Models/State.php", String.format(model, "State"))
                .file("database/migrations/2026_01_01_000000_create_states_table.php", "<?php\n\nuse Illuminate\\Database\\"
                        + "Migrations\\Migration;\nuse Illuminate\\Database\\Schema\\Blueprint;\nuse Illuminate\\Support\\Facades\\Schema;"
                        + "\n\nreturn new class extends Migration\n{\n    public function up(): void\n    {\n        Schema::create('states', "
                        + "function (Blueprint $table) {\n            $table->id();\n            $table->foreignId('country_id')->constrained();"
                        + "\n            $table->string('name');\n            $table->integer('population')->nullable();\n            "
                        + "$table->timestamps();\n        });\n    }\n};\n");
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

    static final String PLACES = "{\"title\": \"Places\", \"name\": \"places\", \"items\": ["
            + "{\"type\": \"datasource\", \"name\": \"countries\", \"model\": \"Country\", \"order\": \"name\"},"
            + "{\"type\": \"form\", \"datasource\": \"countries\", \"children\": [{\"type\": \"navigator\", \"source\": \"countries\"},"
            + "  {\"type\": \"text\", \"label\": \"Name\", \"required\": true}, {\"type\": \"text\", \"label\": \"Flag\", \"name\": \"flag\"},"
            + "  {\"type\": \"submit\", \"text\": \"Save\"}]},"
            + "{\"type\": \"dbtext\", \"source\": \"countries\", \"label\": \"Country\", \"column\": \"name\", \"prefix\": \"> \"},"
            + "{\"type\": \"dbimage\", \"source\": \"countries\", \"label\": \"Flag\", \"column\": \"flag\", \"width\": 120},"
            + "{\"type\": \"datasource\", \"name\": \"states\", \"model\": \"State\", \"master\": \"countries\"},"
            + "{\"type\": \"form\", \"datasource\": \"states\", \"children\": [{\"type\": \"navigator\", \"source\": \"states\"},"
            + "  {\"type\": \"text\", \"label\": \"State\", \"name\": \"name\", \"required\": true},"
            + "  {\"type\": \"number\", \"label\": \"Population\", \"min\": \"0\"}, {\"type\": \"submit\", \"text\": \"Save\"}]},"
            + "{\"type\": \"datagrid\", \"source\": \"states\", \"title\": \"States\", \"edit\": true, \"page_size\": 5, \"columns\": ["
            + "  {\"field\": \"name\", \"label\": \"State\"}, {\"field\": \"population\"}, {\"field\": \"country.name\", \"label\": \"Country\"},"
            + "  {\"field\": \"created_at\"}]}]}";

    @Test
    void normalizeMasterAndParts() {
        Map<String, Object> d = design(PLACES);
        Design.normalize(d);
        Map<String, Object> states = Design.dataSources(d).get(1);
        assertEquals("countries", Json.str(states, "master", ""));
        assertEquals("country_id", Json.str(states, "master_key", ""), "the master model's name + _id");
        assertEquals(List.of("name", "population", "country.name", "created_at"), Design.shownColumns(d, "states"));
        assertEquals(List.of("name", "flag"), Design.shownColumns(d, "countries"));
        Map<String, Object> self = design("{\"items\": [{\"type\": \"datasource\", \"name\": \"a\", \"model\": \"Country\", \"master\": \"a\"}]}");
        List<String> w = Design.normalize(self);
        assertFalse(Design.dataSources(self).get(0).containsKey("master"));
        assertTrue(w.stream().anyMatch(x -> x.contains("is itself")));
        Map<String, Object> lw = design(PLACES);
        lw.put("stack", "livewire");
        Design.normalize(lw);
        assertTrue(Design.all(lw).stream().noneMatch(n -> Design.DATA_PARTS.contains(Design.type(n))), "Blade pages only");
    }

    @Test
    void viewControllerAndRoutes() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(PLACES), "");
        assertFalse(r.blocked, r.message);
        String v = text(r, "resources/views/pages/places.blade.php");
        assertTrue(v.contains("data-jrui-name=\"states\"") && v.contains("data-jrui-master=\"countries\""), v);
        assertTrue(v.contains("data-jrui-image=\"{{ route('places.data.countries.image') }}\""), "the countries can take a picture");
        assertTrue(v.contains("<div data-jrui=\"datagrid\" data-jrui-source=\"states\" data-jrui-list=\"{{ route('places.data.states.list')"
                + " }}\" data-jrui-cell=\"{{ route('places.data.states.cell') }}\" data-jrui-page=\"5\" data-jrui-search=\"1\""), v);
        assertTrue(v.contains("{&quot;f&quot;:&quot;name&quot;,&quot;l&quot;:&quot;State&quot;,&quot;edit&quot;:&quot;name&quot;,"
                + "&quot;type&quot;:&quot;text&quot;}"), "a bound field's column can change in the grid");
        assertTrue(v.contains("{&quot;f&quot;:&quot;country.name&quot;,&quot;l&quot;:&quot;Country&quot;}"), "a related column only shows");
        assertTrue(v.contains("<span class=\"jrui-dbtext-label\">Country</span>") && v.contains("&gt; <span data-jrui-bind=\"countries\" "
                + "data-jrui-field=\"name\" data-jrui-show></span>"), v);
        assertTrue(v.contains("<figure class=\"jrui-dbimage\" data-jrui=\"dbimage\" data-jrui-bind=\"countries\" data-jrui-field=\"flag\" "
                + "data-jrui-base=\"{{ asset('storage') }}\" data-jrui-upload=\"1\" data-jrui-width=\"120\">"), v);
        String c = text(r, "app/Http/Controllers/PlacesController.php");
        assertTrue(c.contains("return JrData::of($this->statesQuery(), ['name' => 'name', 'population' => 'population', 'country.name' => "
                + "'country.name', 'created_at' => 'created_at'], '', 'asc')\n            ->master('country_id', $request->input("
                + "'_jrui_master')); // only the records of the countries record shown\n    }"), c);
        assertTrue(c.contains("public function statesList(Request $request): JsonResponse\n    {\n        return $this->statesData($request)"
                + "->list($request, ['name', 'population', 'country.name', 'created_at']);"), c);
        assertTrue(c.contains("public function statesCell(Request $request): JsonResponse\n    {\n        $rules = [\n"
                + "            'name' => ['required', 'string', 'max:255'],\n            'population' => ['nullable', 'integer', 'min:0'],\n"
                + "        ];"), c);
        assertTrue(c.contains("public function countriesImage(Request $request): JsonResponse") && c.contains("'column' => ['required', "
                + "Rule::in(['flag'])],") && c.contains("'file' => ['required', 'image', 'max:4096'],"), c);
        assertFalse(c.contains("countriesList"), "no grid on the countries: no list");
        String routes = text(r, "routes/web.php");
        assertTrue(routes.contains("Route::post('/pages/places/data/states/list', [PlacesController::class, 'statesList'])"
                + "->name('places.data.states.list');"), routes);
        assertTrue(routes.contains("'statesCell'])->name('places.data.states.cell');"));
        assertTrue(routes.contains("'countriesImage'])->name('places.data.countries.image');"));
        assertFalse(routes.contains("countries.list"));
        assertTrue(r.notes.stream().anyMatch(x -> x.contains("php artisan storage:link")));
        assertTrue(text(r, "app/Support/JrBuilder/JrData.php").contains("public function list(Request $request, array $columns)"));
        assertTrue(text(r, "public/vendor/jrpilot/jrui.js").contains("widgets.datagrid"));
    }

    @Test
    void readBack() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(PLACES), "");
        String v = text(r, "resources/views/pages/places.blade.php");
        int g = v.indexOf("<div data-jrui=\"datagrid\"");
        Map<String, Object> grid = new BladeImporter(p).fragment(v.substring(g, v.indexOf("</div>", g) + 6), false).get(0);
        assertEquals("datagrid", Design.type(grid), Json.write(grid));
        assertEquals("states", Json.str(grid, "source", ""));
        assertTrue(Json.bool(grid, "edit", false));
        assertEquals(5, Json.num(grid, "page_size", 0));
        assertEquals(4, ((List<?>) grid.get("columns")).size());
        int t = v.indexOf("<div class=\"jrui-dbtext\">");
        Map<String, Object> dbt = new BladeImporter(p).fragment(v.substring(t, v.indexOf("</div>", t) + 6), false).get(0);
        assertEquals("dbtext", Design.type(dbt), Json.write(dbt));
        assertEquals("name", Json.str(dbt, "column", ""));
        assertEquals("Country", Json.str(dbt, "label", ""));
        assertEquals(">", Json.str(dbt, "prefix", "").strip(), "the prefix (its space comes from the code");
        int i = v.indexOf("<figure class=\"jrui-dbimage\"");
        Map<String, Object> img = new BladeImporter(p).fragment(v.substring(i, v.indexOf("</figure>", i) + 9), false).get(0);
        assertEquals("dbimage", Design.type(img));
        assertEquals("flag", Json.str(img, "column", ""));
        assertEquals(120, Json.num(img, "width", 0));
        int s = v.indexOf("data-jrui-name=\"states\"");
        int ss = v.lastIndexOf("<div", s);
        Map<String, Object> ds = new BladeImporter(p).fragment(v.substring(ss, v.indexOf("</div>", ss) + 6), false).get(0);
        assertEquals("countries", Json.str(ds, "master", ""));
    }

    @Test
    void fieldsForTheModelsColumns() throws Exception {
        profile();
        BuilderServer s = new BuilderServer(dir, new BuilderServer.Host() {
            @Override
            public net.microrepair.jrnetbeanspilot.laravel.expert.LaravelExpert.Ai ai() {
                return null;
            }

            @Override
            public void review(Path root, String message, List<String> notes, List<Change> changes) {
            }

            @Override
            public void written(Path root, String message, net.microrepair.jrnetbeanspilot.laravel.ChangeJournal.Turn turn) {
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
        Map<String, Object> r = s.api("columns", Json.obj("model", "State"));
        assertEquals("states", r.get("table"), Json.write(r));
        @SuppressWarnings("unchecked")
        List<Map<String, Object>> fields = (List<Map<String, Object>>) r.get("fields");
        Map<String, String> types = new java.util.LinkedHashMap<>();
        fields.forEach(f -> types.put(Json.str(f, "name", ""), Design.type(f)));
        assertEquals("select", types.get("country_id"), "a foreign key is a lookup of its model: " + types);
        assertEquals("text", types.get("name"));
        assertEquals("number", types.get("population"));
        assertFalse(types.containsKey("id") || types.containsKey("created_at"), types.toString());
        Map<String, Object> lookup = fields.stream().filter(f -> Json.str(f, "name", "").equals("country_id")).findFirst().get();
        assertEquals("Country", Json.str(Design.source(lookup), "model", ""));
        assertTrue(s.api("columns", Json.obj("model", "")).containsKey("error"));
    }
}
