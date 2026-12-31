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

/** 0.23.0: charts and gauges (SVG by jrui), with typed numbers or numbers of a model worked out by the controller. */
class BuilderChartsTest {

    @TempDir
    Path dir;

    private LaravelProfile profile() throws Exception {
        new TestProject(dir).laravel(11).file("app/Models/Order.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\"
                + "Eloquent\\Model;\n\nclass Order extends Model\n{\n}\n");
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

    static final String SALES = "{\"title\": \"Sales\", \"name\": \"sales\", \"items\": ["
            + "{\"type\": \"chart\", \"kind\": \"pie\", \"title\": \"Typed\", \"rows\": [[\"North\", \"42\"], [\"{{ x }}\", \"7.5\"], [\"bad\", \"x\"]]},"
            + "{\"type\": \"chart\", \"kind\": \"bar\", \"data\": \"model\", \"model\": \"Order\", \"group\": \"status\", \"measure\": \"sum\", \"column\": \"total\", \"limit\": 5},"
            + "{\"type\": \"chart\", \"kind\": \"line\", \"data\": \"model\", \"model\": \"Order\", \"period\": \"month\", \"date\": \"issued_on\", \"periods\": 6},"
            + "{\"type\": \"chart\", \"kind\": \"gauge\", \"data\": \"model\", \"model\": \"Order\", \"measure\": \"avg\", \"column\": \"total\", \"min\": \"0\", \"max\": \"500\", \"target\": \"300\"},"
            + "{\"type\": \"chart\", \"kind\": \"sankey\", \"data\": \"model\", \"model\": \"Order\", \"from\": \"channel\", \"to\": \"status\"},"
            + "{\"type\": \"chart\", \"kind\": \"bullet\", \"value\": \"72\", \"max\": \"100\", \"target\": \"85\", \"height\": 90},"
            + "{\"type\": \"chart\", \"kind\": \"marquee\", \"rows\": [[\"a\", \"1\"]]}]}";

    @Test
    void normalizeCharts() {
        Map<String, Object> d = design(SALES);
        Design.normalize(d);
        List<Map<String, Object>> charts = Design.all(d).stream().filter(n -> Design.type(n).equals("chart")).toList();
        assertEquals(2, ((List<?>) charts.get(0).get("rows")).size(), "a row without a number is left out");
        assertEquals("bar", Json.str(charts.get(6), "kind", ""), "an unknown kind is a bar chart");
        assertEquals("72", Json.str(charts.get(5), "value", ""));
        assertTrue(Design.usesJrui(d));
        Map<String, Object> modal = design("{\"kind\": \"modal\", \"items\": [{\"type\": \"chart\", \"data\": \"model\", \"model\": \"Order\"}]}");
        List<String> w = Design.normalize(modal);
        assertEquals("fixed", Json.str(Design.all(modal).get(0), "data", ""), "a modal has no controller for the numbers");
        assertTrue(w.stream().anyMatch(x -> x.contains("need the page's controller")));
    }

    @Test
    void viewAndController() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(SALES), "");
        assertFalse(r.blocked, r.message);
        String v = text(r, "resources/views/pages/sales.blade.php");
        assertTrue(v.contains("<div class=\"jrui-chart\" data-jrui=\"chart\" data-jrui-kind=\"pie\" data-jrui-title=\"Typed\">"), v);
        assertTrue(v.contains("<script type=\"application/json\">{\"labels\":[\"North\",\"@{{ x }}\"],\"values\":[42,7.5]}</script>"),
                "typed values, Blade kept as text: " + v);
        assertTrue(v.contains("data-jrui-kind=\"bar\"") && v.contains("@json($orderChart)"), v);
        assertTrue(v.contains("@json($orderChart2)") && v.contains("@json($orderChart3)") && v.contains("@json($orderChart4)"));
        assertTrue(v.contains("data-jrui-kind=\"gauge\"") && v.contains("data-jrui-min=\"0\" data-jrui-max=\"500\" data-jrui-target=\"300\""));
        assertTrue(v.contains("data-jrui-kind=\"bullet\" data-jrui-height=\"90\" data-jrui-max=\"100\" data-jrui-target=\"85\""), v);
        String c = text(r, "app/Http/Controllers/SalesController.php");
        assertTrue(c.contains("'orderChart' => \\App\\Support\\JrBuilder\\JrChart::by(Order::query(), 'status', 'sum', 'total', 5),"), c);
        assertTrue(c.contains("'orderChart2' => \\App\\Support\\JrBuilder\\JrChart::over(Order::query(), 'issued_on', 'month', 6, 'count', ''),"), c);
        assertTrue(c.contains("'orderChart3' => \\App\\Support\\JrBuilder\\JrChart::value(Order::query(), 'avg', 'total'),"), c);
        assertTrue(c.contains("'orderChart4' => \\App\\Support\\JrBuilder\\JrChart::links(Order::query(), 'channel', 'status', 'count', '', 48),"), c);
        assertTrue(c.contains("use App\\Models\\Order;"));
        assertTrue(text(r, "app/Support/JrBuilder/JrChart.php").contains("class JrChart"));
        assertTrue(text(r, "public/vendor/jrpilot/jrui.js").contains("widgets.chart"));
        // only typed charts: no helper
        PageWriter.Result typed = new PageWriter(p).build(design("{\"title\": \"T\", \"name\": \"t\", \"items\": [{\"type\": \"chart\", "
                + "\"rows\": [[\"a\", \"1\"]]}]}"), "");
        assertTrue(typed.changes.stream().noneMatch(ch -> ch.path.endsWith("JrChart.php")));
    }

    @Test
    void readBack() throws Exception {
        LaravelProfile p = profile();
        PageWriter.Result r = new PageWriter(p).build(design(SALES), "");
        String v = text(r, "resources/views/pages/sales.blade.php");
        int a = v.indexOf("<div class=\"jrui-chart\" data-jrui=\"chart\" data-jrui-kind=\"pie\"");
        Map<String, Object> pie = new BladeImporter(p).fragment(v.substring(a, v.indexOf("</div>\n", v.indexOf("</script>", a)) + 7), false).get(0);
        assertEquals("chart", Design.type(pie), Json.write(pie));
        assertEquals("pie", Json.str(pie, "kind", ""));
        assertEquals("Typed", Json.str(pie, "title", ""));
        assertEquals("fixed", Json.str(pie, "data", ""));
        assertEquals("{{ x }}", ((List<?>) ((List<?>) pie.get("rows")).get(1)).get(0), "the label comes back as typed");
        int g = v.indexOf("data-jrui-kind=\"gauge\"");
        int gs = v.lastIndexOf("<div", g);
        Map<String, Object> gauge = new BladeImporter(p).fragment(v.substring(gs, v.indexOf("</div>\n", v.indexOf("</script>", gs)) + 7), false).get(0);
        assertEquals("model", Json.str(gauge, "data", ""));
        assertEquals("300", Json.str(gauge, "target", ""));
    }
}
