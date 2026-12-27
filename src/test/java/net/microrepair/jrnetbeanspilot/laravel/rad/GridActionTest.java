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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.12.0: a new action button for a DataTables grid, in the style of the code that is there. */
class GridActionTest {

    @TempDir
    Path dir;

    private RadProject project(String controller, String view) throws Exception {
        new TestProject(dir).laravel(12)
                .file("routes/web.php", RadToolsTest.ROUTES)
                .file("routes/sales.php", RadToolsTest.SALES)
                .file("app/Http/Controllers/OrderController.php", controller)
                .file("app/Http/Controllers/InvoiceController.php", RadToolsTest.INVOICE_CONTROLLER)
                .file("app/Models/Order.php", RadToolsTest.ORDER_MODEL)
                .file("resources/views/orders/index.blade.php", view)
                .file("resources/views/orders/partials/filters.blade.php", RadToolsTest.FILTERS_VIEW);
        return new RadProject(LaravelProfile.of(dir, null), null);
    }

    private static String after(List<Change> changes, String path) {
        for (Change c : changes) {
            if (c.path.equals(path)) {
                return c.after;
            }
        }
        throw new AssertionError("no change of " + path);
    }

    /** Writes the changed files to a folder of their own, for php -l and node --check after the test. */
    private void keep(List<Change> changes, String name) throws Exception {
        Path out = Path.of(System.getProperty("java.io.tmpdir"), "jrpilot-gridaction", name);
        for (Change c : changes) {
            Path f = out.resolve(c.path);
            Files.createDirectories(f.getParent());
            Files.writeString(f, c.after, StandardCharsets.UTF_8);
        }
    }

    @Test
    void theGridItsColumnAndItsTemplateButtonAreFound() throws Exception {
        RadProject p = project(RadToolsTest.ORDER_CONTROLLER, RadToolsTest.INDEX_VIEW);
        GridAction ga = new GridAction(p);
        List<GridAction.Grid> grids = ga.grids("resources/views/orders/index.blade.php", 0);
        assertEquals(1, grids.size());
        GridAction.Grid g = grids.get(0);
        assertEquals("", g.problem);
        assertEquals("OrdersGrid", g.tableId);
        assertEquals("table", g.tableVar);
        assertEquals("action", g.actionColumn);
        assertEquals("OrderController@data", g.route.action());
        assertEquals("approvebutton", g.templateClass);
        assertEquals("row", g.rowVar);
        assertEquals("id", g.keyColumn);
        assertEquals("$this->orders_table", g.tableExpr);
        assertTrue(g.handlerText.startsWith("$('body').on('click', '.approvebutton'"), g.handlerText);
        // from the controller: the same grid
        List<GridAction.Grid> fromController = ga.grids("app/Http/Controllers/OrderController.php",
                RadToolsTest.ORDER_CONTROLLER.indexOf("DataTables::of"));
        assertEquals("OrdersGrid", fromController.get(0).tableId);
        assertEquals("archiveOrder", ga.suggestMethod(g, "Archive"));
        assertEquals("orders-archive", ga.suggestUri(g, "Archive"));
        assertEquals("archivebutton", GridAction.suggestClass(g, "Archive"));
        assertEquals("", ga.suggestRouteName(g, "orders-archive", "Archive"), "the grid's route has no name");
        assertTrue(ga.knownRoles().contains("Admin"));
    }

    @Test
    void aServerActionThatSetsAColumnForAdminsOnly() throws Exception {
        RadProject p = project(RadToolsTest.ORDER_CONTROLLER, RadToolsTest.INDEX_VIEW);
        GridAction ga = new GridAction(p);
        GridAction.Grid g = ga.grids("resources/views/orders/index.blade.php", 0).get(0);
        GridAction.Plan plan = new GridAction.Plan();
        plan.label = "Archive";
        plan.kind = "server";
        plan.serverAction = "set";
        plan.setColumn = "status";
        plan.setValue = "Archived";
        plan.roles.add("Admin");
        plan.method = ga.suggestMethod(g, plan.label);
        plan.uri = ga.suggestUri(g, plan.label);
        plan.cssClass = GridAction.suggestClass(g, plan.label);
        List<String> notes = new ArrayList<>();
        List<Change> changes = ga.generate(g, plan, notes);
        keep(changes, "server");
        assertEquals(3, changes.size());
        String ctl = after(changes, "app/Http/Controllers/OrderController.php");
        assertTrue(ctl.contains("                if (auth()->user()->hasRole('Admin')) {\n"
                + "                    $btn = $btn.' <a href=\"javascript:void(0)\" data-id=\"'.$row->id.'\" "
                + "class=\"btn btn-sm archivebutton\">Archive</a>';\n                }\n                return $btn;"), ctl);
        assertTrue(ctl.contains("    public function archiveOrder(Request $request)\n    {\n"
                + "        if (!auth()->user()->hasRole('Admin')) {\n"
                + "            return response()->json(['message' => 'You are not allowed to do this.'], 403);\n        }\n"
                + "        $id = $request->input('id');\n"
                + "        $done = DB::table($this->orders_table)->where('id', $id)->update(['status' => 'Archived']);\n"), ctl);
        int data = ctl.indexOf("public function data(");
        int archive = ctl.indexOf("public function archiveOrder(");
        int approve = ctl.indexOf("public function approve(");
        assertTrue(data < archive && archive < approve, "after the grid's data method");
        String routes = after(changes, "routes/web.php");
        assertTrue(routes.contains("    Route::get('/orders-data', [OrderController::class, 'data']);\n"
                + "    Route::post('/orders-archive', [OrderController::class, 'archiveOrder']);\n"), routes);
        String view = after(changes, "resources/views/orders/index.blade.php");
        assertTrue(view.contains("    $('body').on('click', '.archivebutton', function () {\n"
                + "        var id = $(this).data('id');\n"
                + "        if (!confirm('Archive?')) {\n            return;\n        }\n"
                + "        $.ajax({\n            url: base_url + '/orders-archive',\n            type: 'POST',\n"
                + "            data: {id: id, _token: '{{ csrf_token() }}'},\n"
                + "            success: function (data) {\n                alert(data.message);\n"
                + "                table.ajax.reload();\n            },\n"), "the template handler's reload is copied: " + view);
        assertTrue(view.indexOf(".approvebutton") < view.indexOf(".archivebutton")
                && view.indexOf(".archivebutton") < view.indexOf(".editbutton"), "next to the template's handler");
        // the new route is found by the route map and the trace reaches the new method
        Path root = dir;
        for (Change c : changes) {
            Files.writeString(root.resolve(c.path), c.after, StandardCharsets.UTF_8);
        }
        RadProject again = new RadProject(LaravelProfile.of(root, null), null);
        ButtonTrace t = ButtonTrace.of(again, "app/Http/Controllers/OrderController.php", ctl.indexOf("Archive</a>"));
        assertTrue(t.text().contains("POST /orders-archive → OrderController@archiveOrder"), t.text());
        assertTrue(t.text().contains("Writes orders: status"), t.text());
    }

    @Test
    void sweetAlertCsrfSetupCrlfAndJsonEncodeAreFollowed() throws Exception {
        String view = RadToolsTest.INDEX_VIEW.replace("<script>\n", "<script>\n$.ajaxSetup({headers: {'X-CSRF-TOKEN': "
                + "$('meta[name=\"csrf-token\"]').attr('content')}});\nfunction note(m) { Swal.fire('Note', m, 'info'); }\n")
                .replace("\n", "\r\n");
        String ctl = RadToolsTest.ORDER_CONTROLLER.replace("return response()->json(['message' => 'Approved']);",
                "return json_encode(['msg' => 'Approved']);").replace("return response()->json(['message' => 'Not allowed'], 403);",
                "return json_encode(['msg' => 'Not allowed']);").replace("\n", "\r\n");
        RadProject p = project(ctl, view);
        GridAction ga = new GridAction(p);
        GridAction.Grid g = ga.grids("resources/views/orders/index.blade.php", 0).get(0);
        GridAction.Plan plan = new GridAction.Plan();
        plan.label = "Remove";
        plan.kind = "server";
        plan.serverAction = "delete";
        plan.method = ga.suggestMethod(g, plan.label);
        plan.uri = ga.suggestUri(g, plan.label);
        plan.cssClass = GridAction.suggestClass(g, plan.label);
        List<Change> changes = ga.generate(g, plan, new ArrayList<>());
        keep(changes, "swal");
        String v = after(changes, "resources/views/orders/index.blade.php");
        assertFalse(v.replace("\r\n", "").contains("\n"), "CRLF kept in the view");
        assertTrue(v.contains("Swal.fire({\r\n            title: 'Remove?',"), v);
        assertTrue(v.contains("data: {id: id},"), "no _token with an X-CSRF-TOKEN setup: " + v);
        assertTrue(v.contains("dataType: 'json',"), v);
        assertTrue(v.contains("Swal.fire('Done', data.msg, 'success');"), v);
        String c = after(changes, "app/Http/Controllers/OrderController.php");
        assertFalse(c.replace("\r\n", "").contains("\n"), "CRLF kept in the controller");
        assertTrue(c.contains("$done = DB::table($this->orders_table)->where('id', $id)->delete();"), c);
        assertTrue(c.contains("return response(json_encode(['msg' => 'The record was not found.']), 404);"), c);
        assertTrue(c.contains("return json_encode(['msg' => 'Remove: done.']);"), c);
        assertFalse(c.contains("hasRole('Admin')) {\r\n                    $btn"), "no roles chosen: no check on the button");
    }

    @Test
    void theCopyDoesNotOpenTheTemplatesModal() throws Exception {
        String ctl = RadToolsTest.ORDER_CONTROLLER.replace("class=\"btn btn-sm approvebutton\">Approve</a>",
                "data-bs-toggle=\"modal\" data-bs-target=\".approveModal\" data-action=\"approve\" onclick=\"keep()\" "
                + "data-toggle=\"tooltip\" class=\"btn btn-sm approvebutton\">Approve</a>");
        RadProject p = project(ctl, RadToolsTest.INDEX_VIEW);
        GridAction ga = new GridAction(p);
        GridAction.Grid g = ga.grids("resources/views/orders/index.blade.php", 0).get(0);
        GridAction.Plan plan = new GridAction.Plan();
        plan.label = "Hold";
        plan.serverAction = "custom";
        plan.method = "holdOrder";
        plan.uri = "orders-hold";
        plan.cssClass = "holdbutton";
        String html = ga.newHtml(g, plan);
        assertEquals("<a href=\"javascript:void(0)\" data-id=\"'.$row->id.'\" data-toggle=\"tooltip\" class=\"btn btn-sm holdbutton\">"
                + "Hold</a>", html);
    }

    @Test
    void buttonsMadeInIfAndElseGetTheNewOneBeforeTheReturn() throws Exception {
        String ctl = RadToolsTest.ORDER_CONTROLLER.replace("                $btn = '<a href=\"javascript:void(0)\" data-id=\"'.$row->id.'\" "
                + "class=\"btn btn-sm editbutton\">Edit</a>';\n", "                if ($row->id > 10) {\n"
                + "                    $btn = '<a href=\"javascript:void(0)\" data-id=\"'.$row->id.'\" class=\"btn btn-sm editbutton\">Edit</a>'\n"
                + "                         .' '. '<a href=\"javascript:void(0)\" class=\"btn btn-sm\">More</a>';\n"
                + "                } else {\n"
                + "                    $btn = '<a href=\"javascript:void(0)\" data-id=\"'.$row->id.'\" class=\"btn btn-sm editbutton\">Edit</a>';\n"
                + "                }\n").replace("                // approve the order\n"
                + "                $btn = $btn.' <a href=\"javascript:void(0)\" data-id=\"'.$row->id.'\" class=\"btn btn-sm approvebutton\">Approve</a>';\n", "");
        RadProject p = project(ctl, RadToolsTest.INDEX_VIEW.replace("'.approvebutton'", "'.editbutton2'"));
        GridAction ga = new GridAction(p);
        GridAction.Grid g = ga.grids("resources/views/orders/index.blade.php", 0).get(0);
        assertEquals("", g.problem);
        assertEquals("editbutton", g.templateClass);
        GridAction.Plan plan = new GridAction.Plan();
        plan.label = "Hold";
        plan.serverAction = "custom";
        plan.method = "holdOrder";
        plan.uri = "orders-hold";
        plan.cssClass = "holdbutton";
        String c = after(ga.generate(g, plan, new ArrayList<>()), "app/Http/Controllers/OrderController.php");
        assertTrue(c.contains("                }\n                $btn = $btn.' <a href=\"javascript:void(0)\" data-id=\"'.$row->id.'\" "
                + "class=\"btn btn-sm holdbutton\">Hold</a>';\n                return $btn;"), "every branch gets it: " + c);
    }

    @Test
    void downloadAndOpenAPageKinds() throws Exception {
        RadProject p = project(RadToolsTest.ORDER_CONTROLLER, RadToolsTest.INDEX_VIEW);
        GridAction ga = new GridAction(p);
        GridAction.Grid g = ga.grids("resources/views/orders/index.blade.php", 0).get(0);
        GridAction.Plan d = new GridAction.Plan();
        d.label = "Invoice PDF";
        d.kind = "download";
        d.fileColumn = "invoice_path";
        d.method = ga.suggestMethod(g, d.label);
        d.uri = ga.suggestUri(g, d.label);
        d.cssClass = GridAction.suggestClass(g, d.label);
        List<Change> changes = ga.generate(g, d, new ArrayList<>());
        keep(changes, "download");
        String c = after(changes, "app/Http/Controllers/OrderController.php");
        assertTrue(c.contains("use Illuminate\\Support\\Facades\\Storage;"), c);
        assertTrue(c.contains("approvebutton\">Approve</a>';\n                $btn = $btn.' <a href=\"javascript:void(0)\" data-id=\""
                + "'.$row->id.'\" class=\"btn btn-sm invoicepdfbutton\">Invoice PDF</a>';\n"), "a new import does not move the button: " + c);
        assertTrue(c.contains("return Storage::download($record->invoice_path);"), c);
        assertTrue(after(changes, "routes/web.php").contains("Route::get('/orders-invoice-pdf', [OrderController::class, "
                + "'invoicePdfOrder']);"), after(changes, "routes/web.php"));
        assertTrue(after(changes, "resources/views/orders/index.blade.php").contains("window.location = base_url + "
                + "'/orders-invoice-pdf' + '?id=' + encodeURIComponent(id);"), after(changes, "resources/views/orders/index.blade.php"));
        GridAction.Plan open = new GridAction.Plan();
        open.label = "Change";
        open.kind = "page";
        open.page = p.routes().match("/orders/{}/edit", "GET").get(0);
        open.cssClass = GridAction.suggestClass(g, open.label);
        List<Change> two = ga.generate(g, open, new ArrayList<>());
        assertEquals(2, two.size(), "no route and no method for an existing page");
        assertTrue(after(two, "resources/views/orders/index.blade.php").contains("window.location = base_url + '/orders/' + id + "
                + "'/edit';"), after(two, "resources/views/orders/index.blade.php"));
    }
}
