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
import static org.junit.jupiter.api.Assertions.assertNull;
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

/** 0.27.0: parts placed in 12 columns (width, offset, space below): forms laid out where each field goes. */
class BuilderGridLayoutTest {

    @TempDir
    Path dir;

    static final String FORM = "{\"title\": \"Client\", \"name\": \"client\", \"items\": [{\"type\": \"form\", \"children\": ["
            + "{\"type\": \"text\", \"name\": \"first_name\", \"label\": \"First name\", \"cols\": 6},"
            + "{\"type\": \"text\", \"name\": \"last_name\", \"label\": \"Last name\", \"cols\": \"6\"},"
            + "{\"type\": \"text\", \"name\": \"city\", \"label\": \"City\", \"cols\": 5, \"below\": 3},"
            + "{\"type\": \"text\", \"name\": \"zip\", \"label\": \"Zip\", \"cols\": 3, \"skip\": 1},"
            + "{\"type\": \"textarea\", \"name\": \"notes\", \"label\": \"Notes\"},"
            + "{\"type\": \"submit\", \"text\": \"Save\", \"cols\": 4},"
            + "{\"type\": \"button\", \"text\": \"Cancel\"}]}]}";

    @SuppressWarnings("unchecked")
    private static Map<String, Object> design(String json) {
        return (Map<String, Object>) Json.parse(json);
    }

    private String view(String css) throws Exception {
        new TestProject(dir).laravel(11);
        LaravelProfile p = LaravelProfile.of(dir, ProjectInfo.detect(dir, ""));
        PageWriter.Result r = new PageWriter(p).build(design(FORM), css);
        assertFalse(r.blocked, r.message);
        for (Change c : r.changes) {
            if (c.path.equals("resources/views/pages/client.blade.php")) {
                return c.after;
            }
        }
        throw new AssertionError("no view");
    }

    @Test
    void checksTheValues() {
        Map<String, Object> d = design("{\"items\": [{\"type\": \"text\", \"name\": \"a\", \"cols\": 40, \"skip\": 9, \"below\": \"7\"},"
                + "{\"type\": \"text\", \"name\": \"b\", \"cols\": 12, \"skip\": 0, \"below\": \"2\"},"
                + "{\"type\": \"row\", \"children\": [{\"type\": \"col\", \"span\": 6, \"cols\": 3, \"children\": []}]}]}");
        Design.normalize(d);
        List<Map<String, Object>> all = Design.all(d);
        assertNull(all.get(0).get("cols"), "40 columns is the whole row (not kept)");
        assertNull(all.get(0).get("skip"), "no empty columns after a whole row");
        assertNull(all.get(0).get("below"), "7 is not a space: as the part has it");
        assertEquals(2, all.get(1).get("below"));
        assertNull(all.get(3).get("cols"), "a column of a row keeps its own span");
        assertTrue(Design.gridded(Design.children(d)));
    }

    @Test
    void bootstrapColumns() throws Exception {
        String v = view("bootstrap");
        assertTrue(v.contains("<div class=\"row jr-grid\">"), v);
        assertTrue(v.contains("<div class=\"col-md-6 jr-cell\">"), v);
        assertTrue(v.contains("<div class=\"col-md-5 mb-3 jr-cell\">"), v);
        assertTrue(v.contains("<div class=\"col-md-3 offset-md-1 jr-cell\">"), v);
        assertTrue(v.contains("<div class=\"col-md-12 jr-cell\">"), "a part without a width takes the whole row");
        int cell = v.indexOf("<div class=\"col-md-4 jr-cell\">");
        String rest = v.substring(cell + 32);
        assertTrue(cell > 0 && rest.indexOf(">Save</button>") < rest.indexOf(">Cancel</button>")
                && !rest.substring(0, rest.indexOf(">Cancel</button>")).contains("jr-cell"), "the two buttons share the first one's cell: " + v);
    }

    @Test
    void tailwindAndPlain() throws Exception {
        String tw = view("tailwind");
        assertTrue(tw.contains("<style>.jr-grid{display:grid;"), "the grid works before the app's CSS is built: " + tw);
        assertTrue(tw.indexOf("<style>.jr-grid") == tw.lastIndexOf("<style>.jr-grid") || tw.contains("@once"), tw);
        assertTrue(tw.contains("<div class=\"grid grid-cols-12 gap-x-4 jr-grid\">"), tw);
        assertTrue(tw.contains("<div class=\"col-span-12 md:col-span-6 jr-cell jr-w-6\">"), tw);
        assertTrue(tw.contains("<div class=\"col-span-12 md:col-span-5 mb-4 jr-cell jr-w-5 jr-mb-3\">"), tw);
        assertTrue(tw.contains("<div class=\"hidden md:block md:col-span-1 jr-gap jr-w-1\"></div>"), tw);
        String plain = view("plain");
        assertTrue(plain.contains("<div class=\"jr-grid\">") && plain.contains("<div class=\"jr-cell jr-w-5 jr-mb-3\">"), plain);
        assertTrue(plain.contains("@media (min-width:768px){.jr-grid>.jr-w-1{grid-column:span 1}"), plain);
        assertFalse(view("bootstrap").contains("<style>.jr-grid"), "Bootstrap has its own grid");
    }

    @Test
    void readBackKeepsTheLayout() throws Exception {
        for (String css : new String[] {"bootstrap", "tailwind", "plain"}) {
            String v = view(css);
            LaravelProfile p = LaravelProfile.of(dir, ProjectInfo.detect(dir, ""));
            List<Map<String, Object>> all = Design.all(Json.obj("type", "box", "children", new ArrayList<Object>(
                    new BladeImporter(p).fragment(v, false))));
            Map<String, Object> city = all.stream().filter(n -> "city".equals(n.get("name"))).findFirst().get();
            Map<String, Object> zip = all.stream().filter(n -> "zip".equals(n.get("name"))).findFirst().get();
            Map<String, Object> notes = all.stream().filter(n -> "notes".equals(n.get("name"))).findFirst().get();
            assertTrue(all.stream().noneMatch(n -> Json.str(n, "html", "").contains("jr-grid")), css + ": the grid's style is not a part");
            assertEquals(5, city.get("cols"), css + ": " + Json.write(city));
            assertEquals(3, city.get("below"), css);
            assertEquals(3, zip.get("cols"), css);
            assertEquals(1, zip.get("skip"), css + ": " + Json.write(zip));
            assertNull(notes.get("cols"), css);
        }
    }
}
