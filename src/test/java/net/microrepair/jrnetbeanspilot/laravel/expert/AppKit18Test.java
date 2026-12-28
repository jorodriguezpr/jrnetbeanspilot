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
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.18.0: regeneration-safe files, the Query builder, the Dashboard builder, Languages. */
class AppKit18Test {

    @TempDir
    Path dir;

    static Map<String, Change> byPath(List<Change> l) {
        Map<String, Change> m = new LinkedHashMap<>();
        for (Change c : l) {
            m.put(c.path, c);
        }
        return m;
    }

    private LaravelProfile shop() throws Exception {
        new TestProject(dir).laravel(12)
                .file("bootstrap/providers.php", "<?php\n\nreturn [\n    App\\Providers\\AppServiceProvider::class,\n];\n")
                .file("database/factories/UserFactory.php", "<?php\n")
                .file("app/Models/Customer.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass Customer extends Model\n{\n    protected $fillable = ['name', 'email'];\n}\n")
                .file("app/Models/Order.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass Order extends Model\n{\n    protected $fillable = ['number', 'customer_id', 'status', 'total'];\n\n"
                        + "    public function customer()\n    {\n        return $this->belongsTo(Customer::class);\n    }\n}\n")
                .file("database/migrations/2025_01_01_000000_create_customers_table.php", "<?php\nSchema::create('customers', function (Blueprint $table) {\n"
                        + "    $table->id();\n    $table->string('name');\n    $table->string('email')->nullable();\n    $table->timestamps();\n});\n")
                .file("database/migrations/2025_01_01_000001_create_orders_table.php", "<?php\nSchema::create('orders', function (Blueprint $table) {\n"
                        + "    $table->id();\n    $table->string('number')->unique();\n    $table->foreignId('customer_id')->constrained();\n"
                        + "    $table->enum('status', ['open', 'paid', 'void']);\n    $table->decimal('total', 10, 2);\n    $table->timestamps();\n});\n")
                .file("resources/views/layouts/app.blade.php", "<!DOCTYPE html>\n<html>\n<head><title>Shop</title></head>\n<body class=\"x\">\n    @yield('content')\n</body>\n</html>\n")
                .file("routes/web.php", "<?php\n\nuse Illuminate\\Support\\Facades\\Route;\n\nRoute::get('/', fn () => view('welcome'));\n");
        return LaravelProfile.of(dir, null);
    }

    // ---------------------------------------------------------------- regeneration-safe files

    @Test
    void keepBlocksSurviveAndHandChangesAreRespected() {
        String made = "<?php\n\nclass A\n{\n    public function a() {}\n\n    // @jrpilot-keep methods begin\n    // @jrpilot-keep methods end\n}\n";
        Regen.Result first = Regen.apply("app/A.php", "", made, false);
        assertTrue(first.text.startsWith("<?php\n// @jrpilot-made "), first.text);
        assertFalse(Regen.changedByHand(first.text));
        // code written in the keep block, then the file is made again in a new version
        String mine = first.text.replace("    // @jrpilot-keep methods begin\n", "    // @jrpilot-keep methods begin\n    public function mine() { return 42; }\n");
        assertFalse(Regen.changedByHand(mine), "code in a keep block is not a change by hand");
        String v2 = made.replace("public function a() {}", "public function a() { return 1; }");
        Regen.Result again = Regen.apply("app/A.php", mine.replace("\n", "\r\n"), v2, false);
        assertNotNull(again.text, again.note);
        assertTrue(again.text.contains("public function mine() { return 42; }") && again.text.contains("return 1;"), again.text);
        assertFalse(Regen.changedByHand(again.text));
        // a change outside the keep blocks: kept, unless forced
        String edited = mine.replace("public function a() {}", "public function a() { return 'mine'; }");
        assertTrue(Regen.changedByHand(edited));
        Regen.Result kept = Regen.apply("app/A.php", edited, v2, false);
        assertNull(kept.text);
        assertTrue(kept.note.contains("changed by hand outside its @jrpilot-keep blocks"), kept.note);
        assertTrue(Regen.apply("app/A.php", edited, v2, true).text.contains("return 1;"));
        // a keep block the new version has no place for
        Regen.Result lost = Regen.apply("app/A.php", mine, "<?php\n\nclass A\n{\n}\n", false);
        assertNull(lost.text);
        assertTrue(lost.note.contains("methods"), lost.note);
        // Blade: a comment as first line; trailing spaces and line ends do not count
        String blade = Regen.stamp("resources/views/x.blade.php", "<div>\n{{-- @jrpilot-keep page begin --}}\n{{-- @jrpilot-keep page end --}}\n</div>\n");
        assertTrue(blade.startsWith("{{-- @jrpilot-made "), blade);
        assertFalse(Regen.changedByHand(blade.replace("<div>", "<div>   ").replace("\n", "\r\n")));
        // a file of an older version (no stamp) is made again as before
        assertNotNull(Regen.apply("app/A.php", "<?php\nold", made, false).text);
    }

    @Test
    void theGridGetsItsHooksOnceAndKeepsItsBlocks() throws Exception {
        LaravelProfile p = shop();
        GridGenerator.Spec g = GridGenerator.forModel(p, "Order", null);
        List<Change> c = new GridGenerator(p, g).generate();
        Map<String, Change> m = byPath(c);
        Change hooks = m.get("app/Hooks/OrderGridHooks.php");
        assertNotNull(hooks, m.keySet().toString());
        assertTrue(hooks.after.contains("public function deleting(Order $record): ?string") && hooks.after.contains("public function query(Builder $query"), hooks.after);
        String ctl = m.get("app/Http/Controllers/OrderGridController.php").after;
        assertTrue(ctl.contains("$this->hooks()->saved($record, true, $request);"), ctl);
        assertTrue(ctl.contains("return $this->hooks()->row(["), ctl);
        assertTrue(ctl.contains("if (is_string($this->hooks()->deleting($record))) {"), ctl);
        // written: the hooks file is not written again, the keep block is carried over
        new TestProject(dir).file("app/Hooks/OrderGridHooks.php", hooks.after + "// mine\n")
                .file("app/Http/Controllers/OrderGridController.php", ctl.replace("    // @jrpilot-keep methods begin (your own functions: kept when the grid is made again)\n",
                        "    // @jrpilot-keep methods begin (your own functions: kept when the grid is made again)\n    public function extra() {}\n"));
        LaravelProfile p2 = LaravelProfile.of(dir, null);
        GridGenerator.Spec g2 = GridGenerator.forModel(p2, "Order", null);
        g2.title = "All orders";
        Map<String, Change> m2 = byPath(new GridGenerator(p2, g2).generate());
        assertFalse(m2.containsKey("app/Hooks/OrderGridHooks.php"));
        String ctl2 = m2.get("app/Http/Controllers/OrderGridController.php").after;
        assertTrue(ctl2.contains("public function extra() {}") && ctl2.contains("'All orders'"), ctl2);
        // changed outside a keep block: kept, with a note
        new TestProject(dir).file("app/Http/Controllers/OrderGridController.php", ctl.replace("return response()->json(['deleted' => 1]);", "return response()->json(['deleted' => true]);"));
        LaravelProfile p3 = LaravelProfile.of(dir, null);
        GridGenerator.Spec g3 = GridGenerator.forModel(p3, "Order", null);
        GridGenerator gen3 = new GridGenerator(p3, g3);
        Map<String, Change> m3 = byPath(gen3.generate());
        assertFalse(m3.containsKey("app/Http/Controllers/OrderGridController.php"));
        assertTrue(String.join("\n", gen3.notes).contains("OrderGridController.php was changed by hand"), gen3.notes.toString());
    }

    // ---------------------------------------------------------------- the app's tables

    @Test
    void theTablesAreReadFromTheMigrations() throws Exception {
        AppData d = AppData.of(shop());
        AppData.Source orders = d.sources.get("orders");
        assertNotNull(orders, d.sources.keySet().toString());
        assertEquals("Order", orders.model);
        assertEquals("customers", orders.col("customer_id").references);
        assertTrue(orders.col("total").numeric());
        assertTrue(orders.col("created_at").date());
        assertEquals("name", d.sources.get("customers").labelColumn());
        assertEquals(1, QueryDesigner.suggestJoins(d, "orders", List.of()).size());
    }

    // ---------------------------------------------------------------- the query builder

    private static QueryDesigner.Spec sales() {
        QueryDesigner.Spec s = new QueryDesigner.Spec();
        s.name = "SalesPerCustomer";
        s.table = "orders";
        QueryDesigner.Join j = new QueryDesigner.Join();
        j.table = "customers";
        j.left = "orders.customer_id";
        j.right = "customers.id";
        s.joins.add(j);
        s.cols.add(new QueryDesigner.Col("customers.name", "", "customer"));
        s.cols.add(new QueryDesigner.Col("orders.total", "sum", "total"));
        s.cols.add(new QueryDesigner.Col("*", "count", ""));
        QueryDesigner.Filter f = new QueryDesigner.Filter();
        f.expr = "orders.status";
        f.value = "paid";
        s.filters.add(f);
        QueryDesigner.Filter from = new QueryDesigner.Filter();
        from.expr = "orders.created_at";
        from.op = ">=";
        from.param = "from";
        s.filters.add(from);
        QueryDesigner.Filter name = new QueryDesigner.Filter();
        name.expr = "customers.name";
        name.op = "contains";
        name.param = "q";
        s.filters.add(name);
        QueryDesigner.Order o = new QueryDesigner.Order();
        o.expr = "total";
        o.desc = true;
        s.orders.add(o);
        s.limit = 10;
        return s;
    }

    @Test
    void aQueryIsWrittenAndOpenedAgain() throws Exception {
        LaravelProfile p = shop();
        AppData d = AppData.of(p);
        QueryDesigner q = new QueryDesigner(p, d, sales());
        assertEquals("", q.problem());
        String php = q.php("SalesPerCustomer", "App\\Queries");
        assertTrue(php.contains("return Order::query()\n            ->leftJoin('customers', 'orders.customer_id', '=', 'customers.id')"), php);
        assertTrue(php.contains("->select(['customers.name as customer', DB::raw('sum(orders.total) as total'), DB::raw('count(*) as count')])"), php);
        assertTrue(php.contains("->where('orders.status', '=', 'paid')"), php);
        assertTrue(php.contains("->when(static::given($params, 'from'), fn ($q) => $q->where('orders.created_at', '>=', $params['from']))"), php);
        assertTrue(php.contains("->when(static::given($params, 'q'), fn ($q) => $q->where('customers.name', 'like', '%'.static::like($params['q']).'%'))"), php);
        assertTrue(php.contains("->groupBy(['customers.name'])") && php.contains("->orderByDesc('total')") && php.contains("->limit(10)"), php);
        assertTrue(php.contains("public const PARAMS = ['from' => 'orders.created_at >=', 'q' => 'customers.name contains'];"), php);
        assertTrue(php.contains("return static::query($params)->toBase()->get();"), php);
        QueryDesigner.Spec back = QueryDesigner.read("SalesPerCustomer", php);
        assertNotNull(back);
        assertEquals(3, back.cols.size());
        assertEquals("from", back.filters.get(1).param);
        assertEquals(php, new QueryDesigner(p, d, back).php("SalesPerCustomer", "App\\Queries"), "opened again, the same class");

        Map<String, Change> m = byPath(q.generate());
        assertTrue(m.get("app/Queries/SalesPerCustomer.php").after.startsWith("<?php\n// @jrpilot-made "));
        assertNotNull(m.get("app/Http/Controllers/JrQueryController.php"));
        assertTrue(m.get("routes/web.php").after.contains("Route::get('/queries/sales-per-customer', \\App\\Http\\Controllers\\JrQueryController::class)"
                + "->defaults('jrquery', \\App\\Queries\\SalesPerCustomer::class)->name('jrquery.sales-per-customer');"), m.get("routes/web.php").after);
        assertNotNull(m.get("tests/Feature/JrQuerySalesPerCustomerTest.php"));
        assertTrue(String.join(" ", q.notes).contains("only on a local machine"), q.notes.toString());

        QueryDesigner.Spec bad = sales();
        bad.cols.add(new QueryDesigner.Col("products.name", "", ""));
        assertTrue(new QueryDesigner(p, d, bad).problem().contains("add a join"));
        bad = sales();
        bad.cols.add(new QueryDesigner.Col("customers.name", "", "customer"));
        assertTrue(new QueryDesigner(p, d, bad).problem().contains("Two columns are named customer"));
        bad = sales();
        bad.name = "sales";
        assertTrue(new QueryDesigner(p, d, bad).problem().contains("class name"));
    }

    // ---------------------------------------------------------------- the dashboard

    @Test
    void theDashboardIsSuggestedWrittenAndReadBack() throws Exception {
        LaravelProfile p = shop();
        AppData d = AppData.of(p);
        DashboardGenerator.Spec s = new DashboardGenerator.Spec();
        s.widgets.addAll(DashboardGenerator.suggest(d));
        assertTrue(s.widgets.stream().anyMatch(w -> w.type.equals("chart") && w.measure.equals("sum") && w.column.equals("total")), s.widgets.toString());
        assertTrue(s.widgets.stream().anyMatch(w -> w.type.equals("chart") && w.by.equals("status")));
        DashboardGenerator.Widget top = new DashboardGenerator.Widget("chart", "Top customers");
        top.model = "Order";
        top.measure = "sum";
        top.column = "total";
        top.by = "customer_id";
        top.where.add(new String[]{"status", "=", "paid"});
        s.widgets.add(top);
        DashboardGenerator g = new DashboardGenerator(p, d, s, List.of("", "orders"));
        assertEquals("", g.problem());
        Map<String, Change> m = byPath(g.generate());
        String cfg = m.get(DashboardGenerator.FILE).after;
        assertTrue(cfg.contains("'by' => 'customer_id', 'limit' => 10, 'labels' => ['customer_id' => ['customers', 'id', 'name']], 'where' => [['status', '=', 'paid']]"), cfg);
        assertTrue(m.get("routes/web.php").after.contains("Route::middleware('auth')->get('/dashboard', [\\App\\Http\\Controllers\\JrDashboardController::class, 'index'])->name('jrdashboard.index');")
                || m.get("routes/web.php").after.contains("Route::get('/dashboard', [\\App\\Http\\Controllers\\JrDashboardController::class, 'index'])->name('jrdashboard.index');"),
                m.get("routes/web.php").after);
        String view = m.get("resources/views/jrdashboard/index.blade.php").after;
        assertTrue(view.startsWith("{{-- @jrpilot-made ") && view.contains("window.JrDashboardData = @json($widgets);"), view);
        assertNotNull(m.get("app/Support/JrDashboard/Dashboard.php"));
        assertNotNull(m.get("tests/Feature/JrDashboardTest.php"));

        new TestProject(dir).file(DashboardGenerator.FILE, cfg).file("routes/web.php", m.get("routes/web.php").after);
        LaravelProfile p2 = LaravelProfile.of(dir, null);
        DashboardGenerator.Spec back = DashboardGenerator.current(p2, p2.read("routes/web.php"));
        assertEquals(s.widgets.size(), back.widgets.size());
        DashboardGenerator.Widget b = back.widgets.get(back.widgets.size() - 1);
        assertEquals("customer_id", b.by);
        assertEquals("paid", b.where.get(0)[2]);
        assertEquals("/dashboard", back.url);

        DashboardGenerator.Spec taken = new DashboardGenerator.Spec();
        assertTrue(new DashboardGenerator(p, d, taken, List.of("dashboard")).problem().contains("/overview"));
        assertEquals("/overview", DashboardGenerator.freeUrl(List.of("dashboard")));
        DashboardGenerator.Widget wrong = new DashboardGenerator.Widget("stat", "Sum");
        wrong.model = "Order";
        wrong.measure = "sum";
        taken.widgets.add(wrong);
        assertTrue(new DashboardGenerator(p, d, taken, List.of()).problem().contains("needs a column"));
    }

    // ---------------------------------------------------------------- languages

    @Test
    void bladeTextsAreFoundAndWrapped() {
        String v = "@extends('layouts.app')\n@section('content')\n<h1>Customer list</h1>\n<p>Total: {{ $total }} &amp; more</p>\n"
                + "<input name=\"q\" placeholder=\"Search customers\" title=\"{{ $t }}\">\n<button>@lang('Save')</button>\n"
                + "<script>var a = 'Not this';</script>\n{{-- Not a comment --}}\n@if ($a > 1)\n    Many  orders\n@endif\n<x-button label=\"No\">Click me</x-button>\n"
                + "<span>12.50</span><td>user@example.com</td>\n@php $x = 'no'; @endphp\n"
                + "<a href=\"{{ $h }}\" @class(['is-active' => $a['x']]) @if ($a['x'] > 1) aria-current=\"page\" @endif>Go there</a>\n@endsection\n";
        List<BladeTexts.Hit> hits = BladeTexts.scan(v);
        List<String> keys = hits.stream().map(h -> h.key).toList();
        assertEquals(List.of("Customer list", "Total:", "& more", "Search customers", "Many orders", "Click me", "Go there"), keys);
        String w = BladeTexts.wrap(v, hits);
        assertTrue(w.contains("<h1>{{ __('Customer list') }}</h1>") && w.contains("placeholder=\"{{ __('Search customers') }}\""), w);
        assertTrue(w.contains("<p>{{ __('Total:') }} {{ $total }} {{ __('& more') }}</p>") && w.contains("    {{ __('Many orders') }}\n"), w);
        assertTrue(BladeTexts.scan(w).isEmpty(), "wrapped twice changes nothing");
        assertEquals(List.of("Save", "It's"), List.copyOf(BladeTexts.translated("@lang('Save') {{ __('auth.failed') }} {{ __('It\\'s') }}")));
    }

    @Test
    void languagesAreSetUp() throws Exception {
        LaravelProfile p = shop();
        new TestProject(dir).file("resources/views/orders/index.blade.php", "@extends('layouts.app')\n@section('content')\n<h1>Orders</h1>\n@endsection\n")
                .file("lang/es.json", "{\n    \"Hello\": \"Hola\"\n}\n");
        p = LaravelProfile.of(dir, null);
        LangGenerator.Spec cur = LangGenerator.current(p);
        assertEquals(List.of("en"), List.copyOf(cur.locales.keySet()));
        cur.locales.put("es", "Español");
        cur.translations.put("es", new LinkedHashMap<>(LangGenerator.read(p.read("lang/es.json"))));
        cur.wrap.add("resources/views/orders/index.blade.php");
        assertTrue(LangGenerator.texts(p, cur.wrap).contains("Orders"));
        cur.translations.get("es").put("Orders", "Pedidos");
        cur.translations.get("es").put("Save", LangGenerator.suggest("es", "Save"));
        LangGenerator g = new LangGenerator(p, cur);
        Map<String, Change> m = byPath(g.generate());
        assertEquals("{\n    \"Hello\": \"Hola\",\n    \"Orders\": \"Pedidos\",\n    \"Save\": \"Guardar\"\n}\n", m.get("lang/es.json").after);
        assertFalse(m.containsKey("lang/en.json"));
        assertTrue(m.get("resources/views/orders/index.blade.php").after.contains("<h1>{{ __('Orders') }}</h1>"));
        assertTrue(m.get(LangGenerator.FILE).after.contains("'es' => 'Español',"));
        assertTrue(m.get("bootstrap/providers.php").after.contains("App\\Providers\\JrLangServiceProvider::class"));
        assertTrue(m.get("routes/web.php").after.contains("->name('jrlang.switch');"));
        assertTrue(m.get("resources/views/layouts/app.blade.php").after.contains("<body class=\"x\">\n    <div style=\"display: flex; justify-content: flex-end; padding: .25rem 1rem\">@includeIf('vendor.jrlang.switcher')</div>"),
                m.get("resources/views/layouts/app.blade.php").after);
        assertNotNull(m.get("tests/Feature/JrLangTest.php"));
        assertEquals("Português", LangGenerator.NAMES.get("pt"));
        assertEquals("Pedido", LangGenerator.suggest("pt_BR", "Order"));
        cur.locales.put("e s", "x");
        assertThrows(IllegalArgumentException.class, () -> new LangGenerator(LaravelProfile.of(dir, null), cur).generate());
    }
}
