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
package net.microrepair.jrnetbeanspilot.laravel.rad;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import net.microrepair.jrnetbeanspilot.laravel.expert.AccessConfig;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.17.0: the App map. */
class AppMapTest {

    @TempDir
    Path dir;

    RadProject app() throws Exception {
        new TestProject(dir).laravel(12)
                .file("routes/web.php", "<?php\n\nuse App\\Http\\Controllers\\OrderController;\nuse App\\Http\\Controllers\\ReportController;\n"
                        + "use Illuminate\\Support\\Facades\\Route;\n\n"
                        + "Route::get('/', function () {\n    return view('welcome');\n})->name('home');\n"
                        + "Route::get('/orders', [OrderController::class, 'index'])->name('orders.index');\n"
                        + "Route::get('/orders/data', [OrderController::class, 'index'])->name('orders.data');\n"
                        + "Route::post('/orders', [OrderController::class, 'store'])->name('orders.store');\n"
                        + "Route::middleware('auth')->group(function () {\n"
                        + "    Route::delete('/orders/{order}', [OrderController::class, 'destroy'])->name('orders.destroy');\n});\n"
                        + "Route::get('/reports', [ReportController::class, 'index'])->name('reports.index');\n")
                .file("app/Http/Controllers/OrderController.php", "<?php\n\nnamespace App\\Http\\Controllers;\n\nuse App\\Models\\Order;\n\n"
                        + "class OrderController extends Controller\n{\n    public function index()\n    {\n"
                        + "        return view('orders.index', ['orders' => Order::latest()->get()]);\n    }\n\n"
                        + "    public function destroy(Order $order)\n    {\n        $order->delete();\n\n        return back();\n    }\n}\n")
                .file("app/Models/Order.php", "<?php\n\nnamespace App\\Models;\n\nuse App\\Models\\Concerns\\Audited;\nuse Illuminate\\Database\\Eloquent\\Model;\n\n"
                        + "class Order extends Model\n{\n    use Audited;\n}\n")
                .file("resources/views/orders/index.blade.php", "@extends('layouts.app')\n@section('content') @include('orders.row') @endsection\n")
                .file("resources/views/orders/row.blade.php", "<tr></tr>\n")
                .file("resources/views/orders/old.blade.php", "<p>old</p>\n");
        return new RadProject(LaravelProfile.of(dir, null), null);
    }

    @Test
    void theMapOfAnApp() throws Exception {
        RadProject rp = app();
        AppMap m = AppMap.of(rp, null, null);
        String all = m.entries.stream().map(e -> e.kind + " " + e.text).collect(Collectors.joining("\n"));
        assertTrue(all.contains("route GET /orders  ->  OrderController@index  [orders.index]  ·  view orders.index  ·  Order"), all);
        assertTrue(all.contains("warning OrderController has no method store"), all);
        assertTrue(all.contains("error the controller ReportController is not in app/"), all);
        assertTrue(all.contains("warning guests (no login) can send this POST"), all);
        assertFalse(all.contains("can send this DELETE"), all);
        assertTrue(all.contains("model Order  ·  table orders  ·  audited  ·  used by OrderController"), all);
        assertTrue(all.contains("info orders.old  (not opened"), all);
        assertFalse(all.contains("info orders.row"), all);
        assertFalse(all.contains("info welcome"), all);
        assertTrue(m.summary.startsWith("3 pages, 6 routes, 2 models"), m.summary);
        assertTrue(m.markdown("shop").contains("- WARNING: OrderController has no method store"), m.markdown("shop"));

        List<String> pages = AppMap.menuPages(rp.routes()).stream().map(r -> r.name).collect(Collectors.toList());
        assertEquals(List.of("home", "orders.index", "reports.index"), pages);
    }

    @Test
    void whoOpensEachPageAndTheMatrixRows() throws Exception {
        RadProject rp = app();
        AccessConfig c = AccessConfig.defaults();
        c.pages.put("orders.*", List.of("editor", "guest"));
        AppMap m = AppMap.of(rp, c, Set.of("orders.index", "gone.page"));
        String all = m.entries.stream().map(e -> e.kind + " " + e.text).collect(Collectors.joining("\n"));
        assertTrue(all.contains("[orders.index]") && all.contains("opens: admin, editor, guest  ·  in the menu"), all);
        assertTrue(all.contains("[reports.index]  ·  opens: everyone (no rule)"), all);
        assertTrue(all.contains("warning guests (no login) can send this POST"), all); // guest is in orders.*
        assertTrue(all.contains("warning the menu links to gone.page"), all);
        assertTrue(all.contains("pages not in it: home, reports.index"), all);
        List<String> rows = AppMap.accessPages(rp.routes(), c).stream().map(p -> p.pattern).collect(Collectors.toList());
        assertEquals(List.of("jraccess.*", "orders.*", "home", "reports.index"), rows);
    }
}
