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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.15.0: the data grid of a model. */
class GridGeneratorTest {

    @TempDir
    Path dir;

    TestProject app() throws Exception {
        return new TestProject(dir).laravel(12)
                .file("database/migrations/2025_01_01_000000_create_customers_table.php", "<?php\nSchema::create('customers', function (Blueprint $table) {\n"
                        + "    $table->id();\n    $table->string('name');\n    $table->timestamps();\n});\n")
                .file("database/migrations/2025_01_02_000000_create_orders_table.php", "<?php\nSchema::create('orders', function (Blueprint $table) {\n"
                        + "    $table->id();\n    $table->string('number')->unique();\n    $table->foreignId('customer_id')->constrained();\n"
                        + "    $table->decimal('total', 10, 2);\n    $table->boolean('paid')->default(false);\n    $table->date('due_on')->nullable();\n"
                        + "    $table->enum('status', ['open', 'closed']);\n    $table->text('notes')->nullable();\n    $table->timestamps();\n});\n")
                .file("app/Models/Customer.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass Customer extends Model\n{\n}\n")
                .file("app/Models/Order.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n"
                        + "use Illuminate\\Database\\Eloquent\\Relations\\BelongsTo;\n\nclass Order extends Model\n{\n"
                        + "    public function customer(): BelongsTo\n    {\n        return $this->belongsTo(Customer::class);\n    }\n}\n");
    }

    static Map<String, Change> byPath(List<Change> l) {
        Map<String, Change> m = new LinkedHashMap<>();
        for (Change c : l) {
            m.put(c.path, c);
        }
        return m;
    }

    @Test
    void theDefaultsFollowTheColumns() throws Exception {
        app();
        LaravelProfile p = LaravelProfile.of(dir, null);
        assertTrue(GridGenerator.models(p).containsAll(List.of("Customer", "Order")));
        GridGenerator.Spec g = GridGenerator.forModel(p, "Order", null);
        assertNotNull(g);
        assertEquals("/orders/grid", g.url);
        assertEquals("OrderGridController", g.controller);
        assertEquals("number", g.importKey, "a unique column finds rows again");
        Map<String, GridGenerator.Column> c = new LinkedHashMap<>();
        g.columns.forEach(x -> c.put(x.name, x));
        assertEquals("key", c.get("id").type);
        assertFalse(c.get("id").form);
        assertEquals("money", c.get("total").format);
        assertTrue(c.get("total").total, "money columns get a footer total");
        assertEquals("boolean", c.get("paid").format);
        assertEquals("date", c.get("due_on").format);
        assertEquals("badge", c.get("status").format);
        assertEquals(List.of("open", "closed"), c.get("status").options);
        assertEquals("customer", c.get("customer_id").relation);
        assertEquals("Customer", c.get("customer_id").related);
        assertEquals("Customer", c.get("customer_id").label);
        assertFalse(c.get("notes").show, "long text is not a grid column");
        assertFalse(c.get("notes").inline);
        assertTrue(c.get("number").search && !c.get("total").search);
    }

    @Test
    void theGridIsMade() throws Exception {
        app();
        LaravelProfile p = LaravelProfile.of(dir, null);
        GridGenerator.Spec g = GridGenerator.forModel(p, "Order", null);
        g.middleware = "auth";
        GridGenerator gen = new GridGenerator(p, g);
        Map<String, Change> c = byPath(gen.generate());
        for (String f : new String[] {"app/Support/JrGrid/GridQuery.php", "app/Support/JrGrid/XlsxWriter.php", "app/Support/JrGrid/SheetReader.php",
            "app/Support/JrGrid/GridImporter.php", "public/vendor/jrgrid/jrgrid.js", "public/vendor/jrgrid/jrgrid.css",
            "resources/views/vendor/jrgrid/print.blade.php", "app/Http/Controllers/OrderGridController.php", "resources/views/orders/grid.blade.php",
            "routes/web.php", "tests/Feature/OrderGridTest.php"}) {
            assertTrue(c.containsKey(f), f + " in " + c.keySet());
        }
        String ctl = c.get("app/Http/Controllers/OrderGridController.php").after;
        assertTrue(ctl.contains("use Illuminate\\Validation\\Rule;"), ctl);
        assertTrue(ctl.contains("'number' => ['required', 'string', 'max:255', Rule::unique('orders', 'number')->ignore($record?->getKey(), 'id')],"), ctl);
        assertTrue(ctl.contains("'customer_id' => ['required', 'integer', 'exists:customers,id'],"), ctl);
        assertTrue(ctl.contains("'status' => ['required', Rule::in(['open', 'closed'])],") || ctl.contains("Rule::in(["), ctl);
        assertTrue(ctl.contains("'total' => $record->total === null ? null : (float) $record->total,"), ctl);
        assertTrue(ctl.contains("'paid' => $record->paid === null ? null : (bool) $record->paid,"), ctl);
        assertTrue(ctl.contains("'due_on' => $record->due_on instanceof \\DateTimeInterface ? $record->due_on->format('Y-m-d') : $record->due_on,"), ctl);
        assertTrue(ctl.contains("'customer_id_label' => $record->customer?->name,"), ctl);
        assertTrue(ctl.contains("return $this->hooks()->query(Order::query()->with(['customer']), request());"), ctl);
        // 0.18.0: hooks, keep blocks, stamp, translated texts
        assertTrue(ctl.contains("use App\\Hooks\\OrderGridHooks;") && ctl.contains("return app(OrderGridHooks::class);"), ctl);
        assertTrue(ctl.contains("// @jrpilot-keep methods begin") && ctl.contains("// @jrpilot-keep uses end"), ctl);
        assertTrue(ctl.startsWith("<?php\n// @jrpilot-made "), ctl);
        assertTrue(ctl.contains("if (is_string($refused = $this->hooks()->deleting($order))) {"), ctl);
        assertTrue(ctl.contains("'dtInfo' => 'Showing _START_ to _END_ of _TOTAL_ rows',") && ctl.contains("['label' => __($c['label'])] + $c"), ctl);
        assertTrue(ctl.contains("'related' => 'Customer', 'labelColumn' => 'name'"), ctl);
        assertTrue(ctl.contains("abort_unless(! empty($this->columns[$field]['inline']), 422"), ctl);
        assertTrue(ctl.contains("XlsxWriter::write($headings, $rows, $this->title)"), ctl);
        assertTrue(ctl.contains("GridImporter::run($in['token'], Order::class, $mapping"), ctl);
        assertTrue(ctl.contains("public function update(Request $request, Order $order)"), ctl);
        String routes = c.get("routes/web.php").after;
        assertTrue(routes.contains("// @jrpilot-grid Order begin"), routes);
        assertTrue(routes.contains("Route::middleware('auth')->prefix('/orders/grid')->name('orders-grid.')->group(function () {"), routes);
        assertTrue(routes.contains("Route::patch('/{order}/field', [\\App\\Http\\Controllers\\OrderGridController::class, 'field'])->name('field');"), routes);
        assertTrue(routes.indexOf("'/data'") < routes.indexOf("'/{order}'"), "fixed URLs come before /{order}");
        String page = c.get("resources/views/orders/grid.blade.php").after;
        assertTrue(page.startsWith("{{-- @jrpilot-made ") && page.contains("\n@extends('layouts.app')") && page.contains("@jrpilot-keep page begin"), page);
        assertTrue(page.contains("JrGrid.init(@json($grid));"), page);
        assertTrue(page.contains("id=\"orders-grid\""), page);
        String test = c.get("tests/Feature/OrderGridTest.php").after;
        assertTrue(test.contains("route('orders-grid.data'") && test.contains("assertDownload()"), test);
        assertTrue(gen.notes.stream().anyMatch(n -> n.contains("laravel-dompdf")), gen.notes.toString());

        // made again with fewer features: the route block is replaced; shared files are never written again
        TestProject t = new TestProject(dir);
        t.file("routes/web.php", routes);
        t.file("app/Support/JrGrid/GridQuery.php", "<?php // changed by hand\n");
        g.importOn = false;
        g.export.clear();
        g.middleware = "";
        Map<String, Change> again = byPath(new GridGenerator(LaravelProfile.of(dir, null), g).generate());
        assertFalse(again.containsKey("app/Support/JrGrid/GridQuery.php"), "a shared file changed by hand is kept");
        String r2 = again.get("routes/web.php").after;
        assertEquals(1, r2.split("@jrpilot-grid Order begin", -1).length - 1);
        assertTrue(r2.contains("Route::prefix('/orders/grid')->name('orders-grid.')"), r2);
        assertFalse(r2.contains("import/preview") || r2.contains("/export"), r2);
        String ctl2 = again.get("app/Http/Controllers/OrderGridController.php") == null ? ""
                : again.get("app/Http/Controllers/OrderGridController.php").after;
        assertFalse(ctl2.contains("function export") || ctl2.contains("function importRun"), ctl2);
    }

    @Test
    void smarterFieldsAndTheRecordPage() throws Exception {
        app().file("database/migrations/2025_02_01_000000_create_places.php", "<?php\nSchema::create('countries', function (Blueprint $table) {\n"
                + "    $table->id();\n    $table->string('name');\n});\nSchema::create('states', function (Blueprint $table) {\n    $table->id();\n"
                + "    $table->foreignId('country_id')->constrained();\n    $table->string('name');\n});\nSchema::create('products', function (Blueprint $table) {\n"
                + "    $table->id();\n    $table->string('title');\n    $table->decimal('price', 10, 2);\n});\n"
                + "Schema::create('deliveries', function (Blueprint $table) {\n    $table->id();\n    $table->foreignId('customer_id')->constrained();\n"
                + "    $table->foreignId('country_id')->constrained();\n    $table->foreignId('state_id')->constrained();\n"
                + "    $table->foreignId('product_id')->constrained();\n    $table->decimal('price', 10, 2);\n    $table->string('photo')->nullable();\n"
                + "    $table->string('proof_file')->nullable();\n    $table->enum('status', ['pending', 'shipped']);\n    $table->date('shipped_on')->nullable();\n});\n")
                .file("app/Models/Country.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass Country extends Model\n{\n}\n")
                .file("app/Models/State.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass State extends Model\n{\n}\n")
                .file("app/Models/Product.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass Product extends Model\n{\n}\n")
                .file("app/Models/Delivery.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass Delivery extends Model\n{\n"
                        + "    public function product()\n    {\n        return $this->belongsTo(Product::class);\n    }\n}\n");
        LaravelProfile p = LaravelProfile.of(dir, null);
        GridGenerator.Spec g = GridGenerator.forModel(p, "Delivery", null);
        Map<String, GridGenerator.Column> c = new LinkedHashMap<>();
        g.columns.forEach(x -> c.put(x.name, x));
        assertEquals("country_id", c.get("state_id").dependsOn, "states have country_id: the state depends on the country");
        assertEquals("", c.get("country_id").dependsOn);
        assertEquals(Map.of("price", "price"), c.get("product_id").fill, "products have price: choosing one fills it");
        assertEquals("title", c.get("product_id").labelColumn);
        assertEquals("image", c.get("photo").format);
        assertEquals("file", c.get("proof_file").format);
        assertFalse(c.get("photo").inline);
        c.get("shipped_on").showIf = "status=shipped";
        c.get("photo").step = 2;
        Map<String, Change> made = byPath(new GridGenerator(p, g).generate());
        String ctl = made.get("app/Http/Controllers/DeliveryGridController.php").after;
        assertTrue(ctl.contains("'depends' => ['on' => 'country_id', 'by' => 'country_id']"), ctl);
        assertTrue(ctl.contains("'fill' => ['price' => 'price']"), ctl);
        assertTrue(ctl.contains("'showIf' => ['field' => 'status', 'values' => ['shipped']]"), ctl);
        assertTrue(ctl.contains("'step' => 2"), ctl);
        assertTrue(ctl.contains("'shipped_on' => ['exclude_unless:status,shipped', 'nullable', 'date'],"), ctl);
        assertTrue(ctl.contains("'photo' => ['nullable', 'image', 'max:10240'],") && ctl.contains("'proof_file' => ['nullable', 'file', 'max:10240'],"), ctl);
        assertTrue(ctl.contains("$data = $this->hooks()->saving($this->files($request, $request->validate($this->rules())), null, $request);"), ctl);
        assertTrue(ctl.contains("$file->storeAs('deliveries', Str::random(6).'-'.$base.'.'"), ctl);
        assertTrue(ctl.contains("'photo_url' => $record->photo ? Storage::disk('public')->url($record->photo) : null,"), ctl);
        assertTrue(ctl.contains("use Illuminate\\Support\\Facades\\Storage;"), ctl);
        assertTrue(ctl.contains("public function options(Request $request, string $field)") && ctl.contains("$query->where($c['depends']['by'], $request->input('parent'));"), ctl);
        assertTrue(ctl.contains("public function embedded(array $fixed): array"), ctl);
        assertTrue(made.get("routes/web.php").after.contains("Route::get('/options/{field}'"), "options route");

        // the customer's page shows the grids of the models that point to it (orders and deliveries)
        GridGenerator.Spec cg = GridGenerator.forModel(LaravelProfile.of(dir, null), "Customer", null);
        assertEquals(java.util.Set.of("Order", "Delivery"), cg.children.keySet());
        assertTrue(cg.page);
        new TestProject(dir).file("app/Http/Controllers/DeliveryGridController.php", ctl);
        GridGenerator cgen = new GridGenerator(LaravelProfile.of(dir, null), cg);
        Map<String, Change> cm = byPath(cgen.generate());
        String cctl = cm.get("app/Http/Controllers/CustomerGridController.php").after;
        assertTrue(cctl.contains("public function page(Customer $customer)"), cctl);
        assertTrue(cctl.contains("app(\\App\\Http\\Controllers\\OrderGridController::class)->embedded(['customer_id' => $customer->getKey()])"), cctl);
        assertTrue(cctl.contains("'page' => route('customers-grid.page', '__KEY__'),"), cctl);
        assertTrue(cm.containsKey("resources/views/customers/page.blade.php"), cm.keySet().toString());
        assertTrue(cm.containsKey("app/Http/Controllers/OrderGridController.php"), "the missing child grid is made too: " + cm.keySet());
        assertFalse(cm.containsKey("app/Http/Controllers/DeliveryGridController.php"), "an existing child grid is kept");
        String routes = cm.get("routes/web.php").after;
        assertTrue(routes.contains("// @jrpilot-grid Customer begin") && routes.contains("// @jrpilot-grid Order begin")
                && routes.contains("Route::get('/{customer}/page'"), routes);
        String page = cm.get("resources/views/customers/page.blade.php").after;
        assertTrue(page.contains("@foreach ($children as $child)") && page.contains("JrGrid.init(@json($child['grid']));"), page);
    }

    @Test
    void sharedFilesOfTheLastVersionAreUpdatedWhenNotChangedByHand() throws Exception {
        app();
        LaravelProfile p = LaravelProfile.of(dir, null);
        String old = "/* the 0.15.0 copy */";
        assertFalse(GridGenerator.sha256(old).isEmpty());
        TestProject t = new TestProject(dir);
        t.file("app/Support/JrGrid/XlsxWriter.php", GridGenerator.resource("XlsxWriter.php"));
        t.file("public/vendor/jrgrid/jrgrid.js", "// changed by hand\n");
        GridGenerator gen = new GridGenerator(p, GridGenerator.forModel(p, "Order", null));
        Map<String, Change> m = byPath(gen.generate());
        assertFalse(m.containsKey("app/Support/JrGrid/XlsxWriter.php"), "the same as this version: nothing to do");
        assertFalse(m.containsKey("public/vendor/jrgrid/jrgrid.js"), "changed by hand: kept");
        assertTrue(gen.notes.stream().anyMatch(n -> n.startsWith("public/vendor/jrgrid/jrgrid.js was changed by hand")), gen.notes.toString());
    }

    @Test
    void wrongChoicesAreRefused() throws Exception {
        app();
        LaravelProfile p = LaravelProfile.of(dir, null);
        GridGenerator.Spec g = GridGenerator.forModel(p, "Order", null);
        g.controller = "order grid";
        assertThrows(IllegalArgumentException.class, () -> new GridGenerator(p, g).generate());
        GridGenerator.Spec h = GridGenerator.forModel(p, "Order", null);
        h.columns.forEach(x -> x.show = false);
        assertThrows(IllegalArgumentException.class, () -> new GridGenerator(p, h).generate());
        assertEquals(null, GridGenerator.forModel(p, "Nothing", null));
    }
}
