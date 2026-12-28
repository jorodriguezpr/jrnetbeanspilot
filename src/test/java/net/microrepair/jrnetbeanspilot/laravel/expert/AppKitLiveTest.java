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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.rad.AppMap;
import net.microrepair.jrnetbeanspilot.laravel.rad.RadProject;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * 0.17.0: Routes &amp; Access, the menu, the audit trail and the app map made in a REAL Laravel app (files written as
 * Apply writes them). Runs only with -Djrpilot.e2e.app=&lt;a scratch copy&gt; -Djrpilot.e2e.kit=access|menu|audit|map
 * (0.18.0: regrid|query|preview|dashboard|lang).
 */
class AppKitLiveTest {

    @Test
    void makeItInARealApp() throws Exception {
        String app = System.getProperty("jrpilot.e2e.app", "");
        String kit = System.getProperty("jrpilot.e2e.kit", "");
        Assumptions.assumeTrue(!app.isEmpty() && !kit.isEmpty(), "live test: set -Djrpilot.e2e.app and -Djrpilot.e2e.kit");
        Path root = Path.of(app);
        LaravelProfile p = LaravelProfile.of(root, null);
        List<Change> changes;
        List<String> notes;
        switch (kit) {
            case "access": {
                AccessConfig c = AccessGenerator.current(p);
                c.policy = "auth";
                c.seeAll.clear();
                c.pages.put("deliveries-grid.*", List.of("editor"));
                c.pages.put("customers-grid.*", List.of("editor", "viewer"));
                c.pages.put("e2e.*", List.of("guest", "editor", "viewer"));
                c.pages.put("eform.show", List.of("guest", "editor", "viewer"));
                AccessGenerator g = new AccessGenerator(p, c);
                changes = g.generate();
                notes = g.notes;
                break;
            }
            case "menu": {
                MenuBuilder.Spec s = MenuBuilder.current(p);
                s.brand = "Shop";
                s.items.clear();
                s.items.add(new MenuBuilder.Item("Home", "eform.show", ""));
                s.items.add(new MenuBuilder.Item("Deliveries", "deliveries-grid.index", "Sales"));
                s.items.add(new MenuBuilder.Item("Customers", "customers-grid.index", "Sales"));
                s.items.add(new MenuBuilder.Item("Users & roles", "jraccess.users", "Admin"));
                s.items.add(new MenuBuilder.Item("Audit trail", "jraudit.index", "Admin"));
                MenuBuilder g = new MenuBuilder(p, s);
                changes = g.generate();
                notes = g.notes;
                break;
            }
            case "audit": {
                AuditGenerator g = AuditGenerator.of(p.withDatabase(null));
                for (AuditGenerator.Choice c : g.models) {
                    if (c.model.equals("Delivery")) {
                        c.audit = true;
                        c.own = true;
                    }
                    if (c.model.equals("Customer")) {
                        c.audit = true;
                    }
                }
                changes = g.generate();
                notes = g.notes;
                break;
            }
            case "regrid": {
                GridGenerator.Spec g = GridGenerator.forModel(p, "Customer", null);
                g.title = "Customers";
                g.url = "/customers/grid";
                g.controller = "CustomerGridController";
                GridGenerator gen = new GridGenerator(p, g);
                changes = gen.generate();
                notes = gen.notes;
                break;
            }
            case "query":
            case "preview": {
                AppData data = AppData.of(p);
                QueryDesigner.Spec s = new QueryDesigner.Spec();
                s.name = "SalesPerCustomer";
                s.description = "Sales per customer: deliveries and their total";
                s.table = "deliveries";
                s.joins.addAll(QueryDesigner.suggestJoins(data, "deliveries", List.of()).subList(0, 1));
                s.cols.add(new QueryDesigner.Col("customers.name", "", "customer"));
                s.cols.add(new QueryDesigner.Col("deliveries.price", "sum", "total"));
                s.cols.add(new QueryDesigner.Col("*", "count", "deliveries"));
                QueryDesigner.Filter st = new QueryDesigner.Filter();
                st.expr = "deliveries.status";
                st.param = "status";
                s.filters.add(st);
                QueryDesigner.Filter nm = new QueryDesigner.Filter();
                nm.expr = "customers.name";
                nm.op = "contains";
                nm.param = "q";
                s.filters.add(nm);
                QueryDesigner.Order o = new QueryDesigner.Order();
                o.expr = "total";
                o.desc = true;
                s.orders.add(o);
                QueryDesigner q = new QueryDesigner(p, data, s);
                if (kit.equals("preview")) {
                    for (Map<String, String> params : List.of(Map.<String, String>of(), Map.of("status", "shipped"), Map.of("q", "x%_'"))) {
                        System.out.println("PREVIEW " + params + " " + net.microrepair.jrnetbeanspilot.laravel.Json.write(
                                q.preview("php", params, 50, new net.microrepair.jrnetbeanspilot.laravel.CommandRunner(), 60)));
                    }
                    s.cols.add(new QueryDesigner.Col("deliveries.nope", "", ""));
                    System.out.println("PREVIEW bad " + net.microrepair.jrnetbeanspilot.laravel.Json.write(
                            q.preview("php", Map.of(), 50, new net.microrepair.jrnetbeanspilot.laravel.CommandRunner(), 60)));
                    return;
                }
                changes = q.generate();
                notes = q.notes;
                break;
            }
            case "dashboard": {
                AppData data = AppData.of(p);
                DashboardGenerator.Spec s = DashboardGenerator.current(p, p.read("routes/web.php"));
                s.widgets.clear();
                s.widgets.addAll(DashboardGenerator.suggest(data));
                DashboardGenerator.Widget paid = new DashboardGenerator.Widget("stat", "Shipped total");
                paid.model = "Delivery";
                paid.measure = "sum";
                paid.column = "price";
                paid.format = "money";
                paid.where.add(new String[]{"status", "=", "shipped"});
                paid.link = "deliveries-grid.index";
                s.widgets.add(1, paid);
                DashboardGenerator.Widget top = new DashboardGenerator.Widget("chart", "Sales per customer");
                top.model = "Delivery";
                top.measure = "sum";
                top.column = "price";
                top.by = "customer_id";
                top.format = "money";
                s.widgets.add(top);
                DashboardGenerator.Widget q = new DashboardGenerator.Widget("query", "Sales per customer (query)");
                q.query = "SalesPerCustomer";
                s.widgets.add(q);
                DashboardGenerator.Widget admins = new DashboardGenerator.Widget("stat", "Users (admins only)");
                admins.model = "User";
                admins.roles.add("admin");
                s.widgets.add(admins);
                s.url = DashboardGenerator.freeUrl(List.of(""));
                DashboardGenerator g = new DashboardGenerator(p, data, s, List.of(""));
                changes = g.generate();
                notes = g.notes;
                break;
            }
            case "lang": {
                LangGenerator.Spec s = LangGenerator.current(p);
                s.locales.put("es", "Español");
                Map<String, Integer> views = LangGenerator.views(p);
                views.forEach((v, n) -> {
                    if (n > 0) {
                        s.wrap.add(v);
                    }
                });
                Map<String, String> es = new java.util.LinkedHashMap<>(s.translations.getOrDefault("es", Map.of()));
                for (String t : LangGenerator.texts(p, s.wrap)) {
                    String x = LangGenerator.suggest("es", t);
                    if (x != null) {
                        es.put(t, x);
                    }
                }
                es.put("Deliveries", "Entregas");
                es.put("Sales per customer", "Ventas por cliente");
                es.put("Shipped total", "Total enviado");
                s.translations.put("es", es);
                LangGenerator g = new LangGenerator(p, s);
                changes = g.generate();
                notes = g.notes;
                System.out.println("WRAPPED " + s.wrap);
                break;
            }
            default: {
                AccessConfig c = AccessGenerator.current(p);
                AppMap m = AppMap.of(new RadProject(p, null), p.exists(AccessConfig.FILE) ? c : null, null);
                System.out.println("SUMMARY " + m.summary);
                for (AppMap.Entry e : m.entries) {
                    System.out.println("MAP " + "  ".repeat(e.depth) + e.kind + " " + e.text + (e.file.isEmpty() ? "" : "  @" + e.file + ":" + e.line));
                }
                return;
            }
        }
        for (Change c : changes) {
            Path f = root.resolve(c.path);
            Files.createDirectories(f.getParent());
            Files.writeString(f, c.after, StandardCharsets.UTF_8);
            System.out.println((c.create ? "CREATE " : "EDIT   ") + c.path);
        }
        for (String n : notes) {
            System.out.println("NOTE " + n);
        }
    }
}
