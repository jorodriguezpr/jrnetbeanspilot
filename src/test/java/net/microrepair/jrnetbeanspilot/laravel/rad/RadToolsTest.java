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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import net.microrepair.jrnetbeanspilot.laravel.expert.DbSchema;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.12.0: the route map, the query check and the button trace on an invented orders application. */
class RadToolsTest {

    @TempDir
    Path dir;

    static final String ROUTES = "<?php\n\nuse App\\Http\\Controllers\\OrderController;\nuse Illuminate\\Support\\Facades\\Route;\n\n"
            + "Route::get('/', function () {\n    return view('welcome');\n});\n\n"
            + "Route::middleware(['auth'])->group(function () {\n"
            + "    Route::get('/orders', [OrderController::class, 'index'])->name('orders.index');\n"
            + "    Route::get('/orders-data', [OrderController::class, 'data']);\n"
            + "    Route::post('/orders/approve', [OrderController::class, 'approve']);\n"
            + "    Route::get('/orders/{id}/edit', 'OrderController@edit');\n"
            + "    require __DIR__.'/sales.php';\n"
            + "});\n";

    static final String SALES = "<?php\n\nuse App\\Http\\Controllers\\InvoiceController;\n\n"
            + "Route::prefix('sales')->name('sales.')->group(function () {\n"
            + "    Route::post('/invoices/export', [InvoiceController::class, 'export'])->name('export');\n"
            + "    Route::resource('invoices', InvoiceController::class)->only(['index', 'show']);\n"
            + "});\n"
            + "Route::controller(InvoiceController::class)->group(function () {\n"
            + "    Route::delete('/invoices/{invoice}', 'destroy');\n"
            + "});\n";

    static final String ORDER_CONTROLLER = "<?php\n\nnamespace App\\Http\\Controllers;\n\nuse App\\Models\\Order;\n"
            + "use Illuminate\\Http\\Request;\nuse Illuminate\\Support\\Facades\\DB;\nuse Yajra\\DataTables\\DataTables;\n\n"
            + "class OrderController extends Controller\n{\n"
            + "    protected $open_status = 'Open';\n"
            + "    protected $approved_status = 'Approved';\n\n"
            + "    public function __construct()\n    {\n        $this->orders_table = 'orders';\n    }\n\n"
            + "    public function index()\n    {\n        return view('orders.index');\n    }\n\n"
            + "    public function data(Request $request)\n    {\n"
            + "        $rows = DB::table($this->orders_table)->where('status', $this->open_status)->get();\n"
            + "        return DataTables::of($rows)\n"
            + "            ->addColumn('action', function ($row) {\n"
            + "                $btn = '<a href=\"javascript:void(0)\" data-id=\"'.$row->id.'\" class=\"btn btn-sm editbutton\">Edit</a>';\n"
            + "                // approve the order\n"
            + "                $btn = $btn.' <a href=\"javascript:void(0)\" data-id=\"'.$row->id.'\" class=\"btn btn-sm approvebutton\">Approve</a>';\n"
            + "                return $btn;\n"
            + "            })\n"
            + "            ->rawColumns(['action'])\n"
            + "            ->make(true);\n"
            + "    }\n\n"
            + "    public function approve(Request $request)\n    {\n"
            + "        if (!auth()->user()->hasRole('Admin')) {\n"
            + "            return response()->json(['message' => 'Not allowed'], 403);\n        }\n"
            + "        $id = $request->input('id');\n"
            + "        $this->markApproved($id);\n"
            + "        return response()->json(['message' => 'Approved']);\n    }\n\n"
            + "    private function markApproved($id)\n    {\n"
            + "        DB::table($this->orders_table)->where('id', $id)->update(['status' => $this->approved_status, "
            + "'approved_on' => now()]);\n"
            + "        DB::connection('archive')->table('order_log')->insert(['order_id' => $id, 'status' => 'approved']);\n"
            + "        DB::update(\"UPDATE orders SET status = 'Approved', aproved_by = ? WHERE id = ?\", [1, $id]);\n"
            + "        Order::where('id', $id)->update(['notes' => 'ok', 'statsu' => 'Closed']);\n"
            + "        DB::select(\"SELECT o.id, c.name FROM orders o JOIN customers c ON c.id = o.customer_id WHERE o.status = 'Open'\");\n"
            + "        DB::table('order_lines_view')->where('order_id', $id)->get();\n"
            + "        DB::table('orders')->where('status', 'Aproved')->count();\n"
            + "    }\n\n"
            + "    public function edit($id)\n    {\n        return view('orders.edit', ['id' => $id]);\n    }\n}\n";

    static final String INVOICE_CONTROLLER = "<?php\n\nnamespace App\\Http\\Controllers;\n\nuse Illuminate\\Http\\Request;\n\n"
            + "class InvoiceController extends Controller\n{\n"
            + "    public function export(Request $request)\n    {\n        return response()->download(storage_path('x.csv'));\n    }\n"
            + "    public function index()\n    {\n    }\n"
            + "    public function show($invoice)\n    {\n    }\n"
            + "    public function destroy($invoice)\n    {\n    }\n}\n";

    static final String ORDER_MODEL = "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\n"
            + "class Order extends Model\n{\n    protected $table = 'orders';\n}\n";

    static final String INDEX_VIEW = "@extends('layouts.app')\n@section('content')\n"
            + "<button id=\"exportInvoices\" class=\"btn btn-primary\"><i class=\"fa fa-download\"></i> Export</button>\n"
            + "<table id=\"OrdersGrid\" class=\"table\"></table>\n"
            + "@include('orders.partials.filters')\n"
            + "<form id=\"searchForm\" action=\"{{ route('orders.index') }}\" method=\"GET\">\n"
            + "    <button type=\"submit\" class=\"btn\">Search</button>\n</form>\n"
            + "<script>\n"
            + "var base_url = \"{{ url('/') }}\";\n"
            + "$(function () {\n"
            + "    var table = $('#OrdersGrid').DataTable({\n"
            + "        processing: true,\n        serverSide: true,\n"
            + "        ajax: \"{{ url('orders-data') }}\",\n"
            + "        columns: [\n            {data: 'id', name: 'id'},\n"
            + "            {data: 'action', name: 'action', orderable: false, searchable: false},\n        ]\n    });\n"
            + "    $('body').on('click', '.approvebutton', function () {\n"
            + "        var id = $(this).data('id');\n"
            + "        $.ajax({\n"
            + "            url: base_url + '/orders/approve',\n"
            + "            type: 'POST',\n"
            + "            data: {id: id},\n"
            + "            success: function (data) { table.ajax.reload(); }\n"
            + "        });\n"
            + "    });\n"
            + "    $('body').on('click', '.editbutton', function () {\n"
            + "        var id = $(this).data('id');\n"
            + "        window.location = base_url + '/orders/' + id + '/edit';\n"
            + "    });\n"
            + "    $('#exportInvoices').on('click', function () {\n"
            + "        sendForFile('{{ url('sales/invoices/expotr') }}', {});\n"
            + "    });\n"
            + "});\n"
            + "function sendForFile(url, data) {\n"
            + "    $.ajax({ url: url, type: 'POST', data: data, xhrFields: { responseType: 'blob' } });\n"
            + "}\n"
            + "</script>\n@endsection\n";

    static final String FILTERS_VIEW = "<div class=\"filters\">\n"
            + "    <button id=\"clearFilters\" class=\"btn\">Clear</button>\n</div>\n";

    private RadProject project() throws Exception {
        new TestProject(dir).laravel(12)
                .file("routes/web.php", ROUTES)
                .file("routes/sales.php", SALES)
                .file("app/Http/Controllers/OrderController.php", ORDER_CONTROLLER)
                .file("app/Http/Controllers/InvoiceController.php", INVOICE_CONTROLLER)
                .file("app/Models/Order.php", ORDER_MODEL)
                .file("resources/views/orders/index.blade.php", INDEX_VIEW)
                .file("resources/views/orders/partials/filters.blade.php", FILTERS_VIEW);
        return new RadProject(LaravelProfile.of(dir, null), null);
    }

    @Test
    void routesWithGroupsRequiredFilesResourcesAndControllerGroups() throws Exception {
        RouteMap m = project().routes();
        RouteMap.Route approve = m.match("/orders/approve", "POST").get(0);
        assertEquals("OrderController@approve", approve.action());
        assertEquals("App\\Http\\Controllers\\OrderController", approve.controllerClass);
        assertTrue(approve.middleware.contains("auth"), approve.middleware.toString());
        assertEquals("routes/web.php", approve.file);
        assertEquals(13, approve.line);
        RouteMap.Route edit = m.match("/orders/{}/edit", "GET").get(0);
        assertEquals("OrderController@edit", edit.action());
        RouteMap.Route export = m.named("sales.export");
        assertNotNull(export, m.routes.stream().map(RouteMap.Route::label).collect(Collectors.joining(", ")));
        assertEquals("sales/invoices/export", export.uri);
        assertTrue(export.middleware.contains("auth"), "required inside the auth group: " + export.middleware);
        assertNotNull(m.named("sales.invoices.show"));
        assertEquals("sales/invoices/{invoice}", m.named("sales.invoices.show").uri);
        assertTrue(m.named("sales.invoices.store") == null, "only index and show");
        RouteMap.Route destroy = m.match("/invoices/5", "DELETE").get(0);
        assertEquals("InvoiceController@destroy", destroy.action());
        assertEquals(List.of("/sales/invoices/export"), m.closest("/sales/invoices/expotr", 1));
        assertTrue(m.match("/orders/approve", "GET").get(0).verbs.contains("POST"), "a route with another verb comes last");
    }

    /** The structure of the default connection and of 'archive', as dbschema.php prints it. */
    static DbSchema schema(String conn) throws IOException {
        if (conn.equals("archive")) {
            return DbSchema.parse("{\"driver\":\"mysql\",\"connection\":\"archive\",\"default\":\"mysql\",\"connections\":[\"mysql\","
                    + "\"archive\"],\"defaultSchema\":\"\",\"tables\":[{\"schema\":\"\",\"name\":\"order_logs\",\"columns\":["
                    + "{\"name\":\"order_id\",\"type\":\"int\",\"dataType\":\"int\"},{\"name\":\"status\",\"type\":\"varchar(20)\","
                    + "\"dataType\":\"varchar\"}],\"primary\":[],\"unique\":[],\"foreign\":[]}],\"views\":[]}", 1);
        }
        if (conn.isEmpty()) {
            return DbSchema.parse("{\"driver\":\"mysql\",\"connection\":\"mysql\",\"default\":\"mysql\",\"connections\":[\"mysql\","
                    + "\"archive\"],\"defaultSchema\":\"\",\"tables\":[{\"schema\":\"\",\"name\":\"orders\",\"columns\":["
                    + "{\"name\":\"id\",\"type\":\"int\",\"dataType\":\"int\"},{\"name\":\"status\",\"type\":\"varchar(20)\","
                    + "\"dataType\":\"varchar\"},{\"name\":\"approved_on\",\"type\":\"datetime\",\"dataType\":\"datetime\"},"
                    + "{\"name\":\"approved_by\",\"type\":\"int\",\"dataType\":\"int\"},{\"name\":\"notes\",\"type\":\"text\","
                    + "\"dataType\":\"text\"},{\"name\":\"customer_id\",\"type\":\"int\",\"dataType\":\"int\"}],"
                    + "\"primary\":[\"id\"],\"unique\":[],\"foreign\":[]},"
                    + "{\"schema\":\"\",\"name\":\"customers\",\"columns\":[{\"name\":\"id\",\"type\":\"int\",\"dataType\":\"int\"},"
                    + "{\"name\":\"name\",\"type\":\"varchar(80)\",\"dataType\":\"varchar\"}],\"primary\":[\"id\"],\"unique\":[],"
                    + "\"foreign\":[]}],\"views\":[{\"schema\":\"\",\"name\":\"order_lines_view\",\"columns\":[\"order_id\",\"qty\"]}]}", 1);
        }
        throw new IOException("unknown connection " + conn);
    }

    @Test
    void queriesAreCheckedOnTheirOwnConnection() throws Exception {
        RadProject p = project();
        QueryChecker.Report r = QueryChecker.check(p, List.of("app/Http/Controllers/OrderController.php"), RadToolsTest::schema);
        String text = r.text();
        assertTrue(text.contains("Table 'order_log' is not in the database of connection 'archive'. Did you mean: order_logs?"), text);
        assertTrue(text.contains("Column 'aproved_by' (set) is not in table 'orders'"), text);
        assertTrue(text.contains("Did you mean: approved_by?"), text);
        assertTrue(text.contains("Column 'statsu' (set) is not in table 'orders'"), text);
        assertFalse(text.contains("'order_lines_view' is not"), "a view is found: " + text);
        assertFalse(text.contains("Column 'name'"), "c.name is a column of customers: " + text);
        assertFalse(text.contains("Column 'customer_id'"), text);
        assertTrue(text.contains("orders.status"), "the status values: " + text);
        assertTrue(text.contains("'Approved': set app/Http/Controllers/OrderController.php:"), text);
        assertTrue(text.contains("'Open': looked for"), text);
        assertTrue(text.contains("orders.status: the code looks for 'Aproved' but writes 'Approved'; check the spelling."), text);
        assertFalse(text.contains("looks for 'Open'"), "a value that is only looked for is no warning: " + text);
        assertTrue(r.count("error") >= 3, text);
        assertTrue(r.connections.size() == 2, r.connections.toString());
    }

    @Test
    void aConnectionThatCannotBeReadIsReportedOnce() throws Exception {
        RadProject p = project();
        QueryChecker.Report r = QueryChecker.check(p, List.of("app/Http/Controllers/OrderController.php"), conn -> {
            if (conn.equals("archive")) {
                throw new IOException("SQLSTATE[HY000] [2002] Connection refused");
            }
            return schema(conn);
        });
        assertTrue(r.text().contains("connection 'archive' could not be read, so its 1 queries were not checked"), r.text());
    }

    @Test
    void traceOfAGridButtonBuiltInTheController() throws Exception {
        RadProject p = project();
        String file = "app/Http/Controllers/OrderController.php";
        int caret = ORDER_CONTROLLER.indexOf("Approve</a>");
        ButtonTrace t = ButtonTrace.of(p, file, caret);
        String text = t.text();
        assertEquals("a", t.element.tag, text);
        assertTrue(t.element.classes().contains("approvebutton"), text);
        assertTrue(text.contains("click → (inline function) (listens to .approvebutton)"), text);
        assertTrue(text.contains("POST /orders/approve ($.ajax)") || text.contains("POST /orders/approve (ajax)"), text);
        assertTrue(text.contains("POST /orders/approve → OrderController@approve"), text);
        assertTrue(text.contains("Checks hasRole('Admin')"), text);
        assertTrue(text.contains("Reads from the request: id"), text);
        assertTrue(text.contains("Writes orders: status, approved_on [query builder] (in markApproved())"), text);
        assertTrue(text.contains("Answers with JSON"), text);
    }

    @Test
    void traceFindsAWrongUrlAndTheClosestRoute() throws Exception {
        RadProject p = project();
        String file = "resources/views/orders/index.blade.php";
        ButtonTrace t = ButtonTrace.of(p, file, INDEX_VIEW.indexOf("Export</button>"));
        String text = t.text();
        assertEquals("button", t.element.tag, "the icon's button: " + text);
        assertTrue(text.contains("POST /sales/invoices/expotr (helper sendForFile)"), text);
        assertTrue(text.contains("No POST route has this URL (Laravel answers 405 Method Not Allowed)"), text);
        assertTrue(text.contains("Closest POST routes: /sales/invoices/export"), text);
    }

    @Test
    void traceOfAnEditLinkWithAValueInTheUrlAndOfAFormSubmit() throws Exception {
        RadProject p = project();
        ButtonTrace t = ButtonTrace.of(p, "app/Http/Controllers/OrderController.php", ORDER_CONTROLLER.indexOf("editbutton"));
        assertTrue(t.text().contains("GET /orders/{}/edit (location)"), t.text());
        assertTrue(t.text().contains("OrderController@edit"), t.text());
        assertTrue(t.text().contains("Renders the view orders.edit"), t.text());
        ButtonTrace f = ButtonTrace.of(p, "resources/views/orders/index.blade.php", INDEX_VIEW.indexOf("Search</button>"));
        assertTrue(f.text().contains("GET route('orders.index') (form submit)"), f.text());
        assertTrue(f.text().contains("OrderController@index"), f.text());
    }

    @Test
    void typedRequestsOpenTheTools() {
        assertEquals("trace", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("trace this button"));
        assertEquals("trace", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("/expert rastrea este botón"));
        assertEquals("grid", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("add an action button to the grid"));
        assertEquals("grid", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("agrega un botón de acción a la tabla"));
        assertEquals("queries", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("check the queries against the database"));
        assertEquals("datagrid", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("make a data grid for orders"));
        assertEquals("table", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("design a new table for products"));
        assertEquals("table", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("cambia la tabla de productos"));
        assertEquals("datagrid", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("crea un grid de datos para pedidos"));
        assertEquals("grid", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("add an action button to the grid"));
        assertEquals("apiquick", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("quick connect to the billing API"));
        assertEquals("apiquick", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("conexión rápida a una API"));
        assertEquals("apifunctions", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("show the API functions"));
        assertEquals("apifunctions", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("lista las funciones de la API"));
        assertEquals("api", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("connect to an external API"));
        assertEquals("queries", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("revisa las consultas"));
        assertEquals("api", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("connect to an external api"));
        assertEquals("api", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("consumir una api de facturas"));
        assertEquals("api", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("call the billing API"));
        assertEquals("", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("crud for products with name"));
        assertEquals("", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("add a field notes text to products"));
        assertEquals("appmap", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("show the app map"));
        assertEquals("appmap", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("muestra el mapa de la aplicación"));
        assertEquals("access", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("routes & access"));
        assertEquals("access", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("who can open each page"));
        assertEquals("access", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("permisos por rol"));
        assertEquals("menu", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("edit the menu"));
        assertEquals("menu", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("crea el menú de la app"));
        assertEquals("menu", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("menu editor"));
        assertEquals("audit", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("add an audit trail"));
        assertEquals("audit", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("keep records per user"));
        assertEquals("audit", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("historial de cambios de pedidos"));
        assertEquals("dashboard", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("make a dashboard"));
        assertEquals("dashboard", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("crea un panel de control"));
        assertEquals("dashboard", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("dashboard builder"));
        assertEquals("", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("fix the dashboard view error"));
        assertEquals("querybuilder", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("query builder"));
        assertEquals("querybuilder", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("build a query of sales per customer"));
        assertEquals("querybuilder", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("crea una consulta de ventas por cliente"));
        assertEquals("lang", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("make the app multi-language"));
        assertEquals("lang", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("translate the views to Spanish"));
        assertEquals("lang", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("traduce la aplicación al inglés"));
        assertEquals("lang", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("add a language switcher"));
        assertEquals("queries", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("check the queries"));
        assertEquals("table", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("design a new table for products"));
        assertEquals("datagrid", net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.radKind("make a data grid for orders"));
    }

    @Test
    void anElementWithoutListenersSaysSo() throws Exception {
        RadProject p = project();
        String file = "resources/views/orders/partials/filters.blade.php";
        ButtonTrace t = ButtonTrace.of(p, file, FILTERS_VIEW.indexOf("Clear"));
        assertTrue(t.text().contains("No JavaScript listens to this element (looked for #clearFilters"), t.text());
    }
}
