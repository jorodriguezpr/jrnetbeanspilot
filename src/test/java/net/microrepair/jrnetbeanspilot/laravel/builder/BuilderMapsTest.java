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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.Json;
import net.microrepair.jrnetbeanspilot.laravel.ProjectInfo;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.29.0: the map widget (places typed or from a model, dragged places saved) and the location field. */
class BuilderMapsTest {

    @TempDir
    Path dir;

    private LaravelProfile profile() throws Exception {
        TestProject t = new TestProject(dir).laravel(11);
        for (String m : new String[] {"Store", "tbl_branch"}) {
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

    static final String PAGE = "{\"title\": \"Stores\", \"name\": \"stores\", \"items\": ["
            + "{\"type\": \"map\", \"title\": \"Our places\", \"lines\": \"18.4655, -66.1057 | Old San Juan | Forts\\n18.01, -66.61 | Ponce\", "
            + "\"center\": \"18.2, -66.5\", \"zoom\": 40, \"tiles\": \"custom\", \"tile_url\": \"javascript:alert(1)/{z}/{x}/{y}\"},"
            + "{\"type\": \"map\", \"data\": \"model\", \"model\": \"Store\", \"lat\": \"lat\", \"lng\": \"lng\", \"ctitle\": \"name\", \"csub\": \"address\", "
            + "\"edit\": true, \"list\": true, \"search\": true, \"link\": \"stores.show\", \"tiles\": \"custom\", "
            + "\"tile_url\": \"https://tiles.example.com/{z}/{x}/{y}.png\", \"attribution\": \"Example <b>maps</b>\"},"
            + "{\"type\": \"map\", \"data\": \"model\", \"model\": \"tbl_branch\", \"line\": true},"
            + "{\"type\": \"form\", \"children\": ["
            + "{\"type\": \"text\", \"name\": \"place\", \"label\": \"Place\", \"ui\": \"location\", \"center\": \"18.4, -66.1\", \"search\": true},"
            + "{\"type\": \"number\", \"name\": \"latitude\", \"label\": \"Where\", \"ui\": \"location\", \"pair\": \"longitude\", \"zoom\": \"17\"},"
            + "{\"type\": \"hidden\", \"name\": \"longitude\", \"label\": \"Longitude\"},"
            + "{\"type\": \"submit\", \"text\": \"Save\"}]}]}";

    @Test
    void checksTheValues() {
        Map<String, Object> d = design(PAGE);
        List<String> warn = Design.normalize(d);
        List<Map<String, Object>> maps = Design.all(d).stream().filter(n -> Design.type(n).equals("map")).toList();
        Map<String, Object> typed = maps.get(0);
        assertEquals("fixed", typed.get("data"));
        assertEquals(19, typed.get("zoom"), "the zoom stays in 1-19");
        assertEquals("18.2, -66.5", typed.get("center"));
        assertEquals("", typed.get("tile_url"), "only an http(s) address or a path is a tiles address");
        assertEquals("osm", typed.get("tiles"), "no tiles address: OpenStreetMap");
        Map<String, Object> stores = maps.get(1);
        assertTrue(Widgets.saves(stores));
        assertEquals(List.of("lat", "lng"), Widgets.changes(stores), "a dragged place changes only its latitude and longitude");
        assertEquals("Example bmaps/b", stores.get("attribution"), "no markup in the credit");
        Map<String, Object> branches = maps.get(2);
        assertEquals("tbl_branch", branches.get("model"), "a model with an underscore keeps its name");
        assertEquals(List.of("latitude", "longitude", "name"), Widgets.columnsOf(branches));
        assertEquals("", Widgets.center("91, 10"), "out of range");
        assertEquals("18.46, -66.1", Widgets.center(" 18.46 ,  -66.10 "));
        Map<String, Object> lat = Design.all(d).stream().filter(n -> "latitude".equals(n.get("name"))).findFirst().get();
        assertEquals("location", lat.get("ui"));
        assertEquals("longitude", lat.get("pair"));
        assertEquals("any", lat.get("step"));
        assertFalse(warn.stream().anyMatch(x -> x.contains("longitude field's name")), warn.toString());
        Map<String, Object> bad = design("{\"items\": [{\"type\": \"number\", \"name\": \"lat\", \"ui\": \"location\"},"
                + "{\"type\": \"email\", \"name\": \"mail\", \"ui\": \"location\"}]}");
        List<String> w2 = Design.normalize(bad);
        assertTrue(w2.stream().anyMatch(x -> x.contains("longitude field's name")), w2.toString());
        assertTrue(w2.stream().anyMatch(x -> x.contains("cannot show as location")), w2.toString());
        assertTrue(Widgets.script().contains("\"type\":\"map\""));
    }

    @Test
    void viewControllerAndRoutes() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(PAGE), "");
        assertFalse(r.blocked, r.message);
        String v = text(r, "resources/views/pages/stores.blade.php");
        assertTrue(v.contains("<div class=\"jrui-w jrui-w-map\" data-jrui=\"map\""), v);
        assertTrue(v.contains("{\"lines\":[\"18.4655, -66.1057 | Old San Juan | Forts\",\"18.01, -66.61 | Ponce\"]}"), v);
        assertFalse(v.contains("javascript:alert"), v);
        assertTrue(v.contains("data-jrui-tile-url=\"https://tiles.example.com/{z}/{x}/{y}.png\""), v);
        assertTrue(v.contains("data-jrui-save=\"{{ route('stores.w.map') }}\""), v);
        assertTrue(v.contains("data-jrui=\"location\" data-jrui-zoom=\"15\" data-jrui-height=\"280\" data-jrui-center=\"18.4, -66.1\" "
                + "data-jrui-search=\"1\" data-jrui-locate=\"1\""), v);
        assertTrue(v.contains("step=\"any\" data-jrui=\"location\" data-jrui-pair=\"longitude\" data-jrui-zoom=\"17\""), v);
        String c = text(r, "app/Http/Controllers/StoresController.php");
        assertTrue(c.contains("JrWidget::rows(Store::query(), ['lat', 'lng', 'name', 'address'], '', 500, 'stores.show')"), c);
        assertTrue(c.contains("JrWidget::rows(tbl_branch::query(), ['latitude', 'longitude', 'name'], '', 500)"), c);
        assertTrue(c.contains("JrWidget::save($request, Store::query(), ['lat', 'lng'], ['create' => false, 'delete' => false, "
                + "'numbers' => ['lat' => [-90, 90], 'lng' => [-180, 180]], 'columns' => ['lat', 'lng', 'name', 'address']]);"), c);
        assertTrue(c.contains("'regex:/^-?\\d{1,2}(\\.\\d+)?,\\s*-?\\d{1,3}(\\.\\d+)?$/'"), c);
        assertTrue(c.contains("'between:-90,90'"), c);
        String helper = text(r, "app/Support/JrBuilder/JrWidget.php");
        assertTrue(helper.contains("'between:'.$lo.','.$hi"), "dragged places are checked as numbers in range");
        String js = text(r, "public/vendor/jrpilot/jrui.js");
        assertTrue(js.contains("widgets.map = function") && js.contains("widgets.location = function"));
        assertTrue(js.contains("tile.openstreetmap.org") && js.contains("openstreetmap.org/copyright"), "the map data's credit");
    }

    @Test
    void readBack() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(PAGE), "");
        String v = text(r, "resources/views/pages/stores.blade.php");
        List<Map<String, Object>> parts = Design.all(Json.obj("type", "box", "children", new ArrayList<Object>(new BladeImporter(p)
                .fragment(v, false))));
        List<Map<String, Object>> maps = parts.stream().filter(n -> Design.type(n).equals("map")).toList();
        assertEquals(3, maps.size(), Json.write(parts));
        assertEquals("18.4655, -66.1057 | Old San Juan | Forts\n18.01, -66.61 | Ponce", maps.get(0).get("lines"));
        assertEquals("Store", maps.get(1).get("model"));
        assertEquals(Boolean.TRUE, maps.get(1).get("list"));
        assertEquals("https://tiles.example.com/{z}/{x}/{y}.png", maps.get(1).get("tile_url"));
        Map<String, Object> lat = parts.stream().filter(n -> "latitude".equals(n.get("name"))).findFirst().get();
        assertEquals("location", lat.get("ui"));
        assertEquals("longitude", lat.get("pair"));
        assertEquals("17", lat.get("zoom"));
        Map<String, Object> place = parts.stream().filter(n -> "place".equals(n.get("name"))).findFirst().get();
        assertEquals(Boolean.TRUE, place.get("search"));
        assertEquals("18.4, -66.1", place.get("center"));
    }
}
