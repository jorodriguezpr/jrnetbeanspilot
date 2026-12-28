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
package net.microrepair.jrnetbeanspilot.laravel.apiclient;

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
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.14.0: Quick connect: the URL, the safe sample, a new model from the answer, the function in a controller. */
class QuickConnectTest {

    @TempDir
    Path dir;

    static final String LIVE = "{\"data\":[{\"id\":901,\"number\":\"INV-901\",\"total\":99.95,\"paid\":true,\"due_on\":\"2026-12-30\","
            + "\"created_at\":\"2026-12-01T10:00:00Z\",\"email\":\"maria.real@company.com\",\"note\":\"Call Mrs. Lopez\","
            + "\"customer\":{\"id\":77,\"name\":\"Maria Lopez\"},\"lines\":[{\"sku\":\"X1\",\"qty\":3}],\"tags\":[\"vip\"]},"
            + "{\"id\":902,\"number\":\"INV-902\",\"total\":10,\"paid\":false,\"due_on\":\"2026-12-31\",\"created_at\":\"2026-12-02T10:00:00Z\","
            + "\"email\":\"juan@company.com\",\"note\":null,\"customer\":{\"id\":78,\"name\":\"Juan Diaz\"},\"lines\":[],\"tags\":[]}],"
            + "\"meta\":{\"page\":1,\"total\":2}}";

    @Test
    void aFullUrlIsSplitIntoBasePathAndQuery() {
        QuickConnect.Parts p = QuickConnect.split("https://api.billing-co.com/api/v1/invoices?status=open&page=2");
        assertEquals("https://api.billing-co.com/api/v1", p.base);
        assertEquals("/invoices", p.path);
        assertEquals("status=open&page=2", p.query);
        assertEquals("http://10.0.0.5:8080", QuickConnect.split("http://10.0.0.5:8080/orders").base);
        assertEquals("/orders", QuickConnect.split("http://10.0.0.5:8080/orders").path);
        assertEquals("/", QuickConnect.split("https://h.test").path);
        assertEquals("https://h.test", QuickConnect.split("https://user:pw@h.test/x").base, "no password in the base URL");
        assertEquals("/api", QuickConnect.split("https://h.test/api").path, "a lone 'api' is the endpoint");
        assertThrows(IllegalArgumentException.class, () -> QuickConnect.split("ftp://h.test/x"));
        Map<String, String> vals = new LinkedHashMap<>();
        assertEquals("/customers/{customer}/orders/{id}", QuickConnect.paramPath("/customers/7/orders/42", vals));
        assertEquals(Map.of("customer", "7", "id", "42"), vals);
        assertEquals("BillingCo", QuickConnect.apiName("https://api.billing-co.com/api/v1"));
        assertEquals("Example", QuickConnect.apiName("https://www.example.co.uk"));
        assertEquals("Api", QuickConnect.apiName("http://10.0.0.5:8080"));
    }

    @Test
    void theSafeSampleKeepsTheShapeButNoRealValue() {
        String safe = QuickConnect.safeSample(LIVE);
        for (String real : new String[] {"901", "INV-901", "maria.real", "Lopez", "Juan", "X1", "vip", "99.95", "2026-12-30"}) {
            assertFalse(safe.contains(real), real + " must not be kept: " + safe);
        }
        JsonShape.Node live = JsonShape.of(LIVE);
        JsonShape.Node made = JsonShape.of(safe);
        assertEquals(JsonShape.listPath(live), JsonShape.listPath(made));
        JsonShape.Node rec = JsonShape.at(made, "data").item;
        assertEquals("integer", rec.fields.get("id").type);
        assertEquals("number", rec.fields.get("total").type);
        assertEquals("boolean", rec.fields.get("paid").type);
        assertEquals("date", rec.fields.get("due_on").format);
        assertEquals("datetime", rec.fields.get("created_at").format);
        assertEquals("email", rec.fields.get("email").format);
        assertTrue(rec.fields.get("note").nullable, "null in the live answer stays nullable");
        assertTrue(rec.fields.get("lines").isListOfObjects());
        assertEquals("integer", rec.fields.get("lines").item.fields.get("qty").type);
        assertEquals("", QuickConnect.safeSample(" "));
        String headers = QuickConnect.headers(Map.of("Set-Cookie", List.of("s=abc"), "Content-Type", List.of("application/json")));
        assertTrue(headers.contains("Set-Cookie: ***") && headers.contains("Content-Type: application/json"), headers);
    }

    @Test
    void aNewModelFromTheAnswer() throws Exception {
        new TestProject(dir).laravel(12);
        JsonShape.Node rec = JsonShape.at(JsonShape.of(QuickConnect.safeSample(LIVE)), "data").item;
        ModelFromApi m = ModelFromApi.plan(rec, "Invoice", "");
        assertEquals("invoices", m.table);
        assertEquals("id", m.keyField);
        assertEquals("api_id", m.keyColumn, "the table keeps its own id");
        String mig = m.migration();
        assertTrue(mig.contains("$table->bigInteger('api_id')->nullable()->unique();"), mig);
        assertTrue(mig.contains("$table->decimal('total', 15, 4)->nullable();"), mig);
        assertTrue(mig.contains("$table->boolean('paid')->nullable();"), mig);
        assertTrue(mig.contains("$table->date('due_on')->nullable();"), mig);
        assertTrue(mig.contains("$table->dateTime('api_created_at')->nullable();"), "created_at of the API does not clash: " + mig);
        assertTrue(mig.contains("$table->json('customer')->nullable();") && mig.contains("$table->json('lines')->nullable();"), mig);
        assertTrue(mig.contains("$table->timestamps();"));
        String cls = m.modelClass();
        assertTrue(cls.contains("'customer' => 'array'") && cls.contains("'paid' => 'boolean'") && cls.contains("'due_on' => 'date'"), cls);
        ApiSpec.Mapping mp = m.mapping();
        assertEquals("api_id", mp.fields.get("id"));
        assertEquals("api_id", mp.modelKey);
        LaravelProfile p = LaravelProfile.of(dir, null);
        List<Change> files = m.files(p::exists, "2026_12_28_101500");
        assertEquals("database/migrations/2026_12_28_101500_create_invoices_table.php", files.get(0).path);
        assertThrows(IllegalArgumentException.class, () -> ModelFromApi.plan(rec, "Category", "").files(p::exists, "x"),
                "an existing model is never overwritten");
        assertThrows(IllegalArgumentException.class, () -> ModelFromApi.plan(rec, "Invoice", "customer"));
        assertEquals("number", ModelFromApi.plan(rec, "Bill", "number").keyColumn);
    }

    static ApiSpec liveSpec() {
        ApiSpec s = new ApiSpec();
        s.name = "Billing";
        s.baseUrl = "https://api.billing.test/v1";
        s.auth.type = "bearer";
        s.auth.token = "tok";
        s.pages = false;
        s.sync = false;
        ApiSpec.Endpoint e = new ApiSpec.Endpoint();
        e.name = "listInvoices";
        e.path = "/customers/{customer}/invoices";
        e.query = "status=open";
        e.responseSample = QuickConnect.safeSample(LIVE);
        e.listPath = "data";
        s.endpoints.add(e);
        return s;
    }

    static Map<String, Change> byPath(List<Change> l) {
        Map<String, Change> m = new LinkedHashMap<>();
        for (Change c : l) {
            m.put(c.path, c);
        }
        return m;
    }

    @Test
    void theFunctionGoesIntoANewController() throws Exception {
        new TestProject(dir).laravel(12);
        ApiSpec s = liveSpec();
        ModelFromApi m = ModelFromApi.plan(s.endpoints.get(0).record(), "Invoice", "");
        s.endpoints.get(0).mappings.add(m.mapping());
        ControllerApiWriter.Target t = new ControllerApiWriter.Target();
        t.controller = "Api/BillingController";
        t.middleware = "auth";
        ControllerApiWriter w = new ControllerApiWriter(LaravelProfile.of(dir, null), s, "listInvoices", t);
        Map<String, Change> c = byPath(w.generate());
        String ctl = c.get("app/Http/Controllers/Api/BillingController.php").after;
        assertTrue(ctl.contains("namespace App\\Http\\Controllers\\Api;"), ctl);
        assertTrue(ctl.contains("use App\\Http\\Controllers\\Controller;"), ctl);
        assertTrue(ctl.contains("use " + s.namespace() + "\\BillingClient;"), ctl);
        assertTrue(ctl.contains("@jrpilot-api Billing.listInvoices\n"), ctl);
        assertTrue(ctl.contains("public function listInvoices(Request $request, BillingClient $client, $customer)"), ctl);
        assertTrue(ctl.contains("$query = array_filter($request->only(['status'])"), ctl);
        assertTrue(ctl.contains("$result = $client->listInvoices($customer, $query);"), ctl);
        assertTrue(ctl.contains("return response()->json(array_map(fn ($row) => $row->toArray(), $result));"), ctl);
        assertTrue(ctl.contains("public function saveListInvoices(Request $request, BillingSync $sync, $customer)"), ctl);
        assertTrue(ctl.contains("@jrpilot-api Billing.listInvoices save"), ctl);
        assertTrue(ctl.contains("return response()->json(['saved' => $saved]);"), ctl);
        String routes = c.get("routes/web.php").after;
        assertTrue(routes.contains("Route::get('/billing-api/customers/{customer}/invoices', [\\App\\Http\\Controllers\\Api\\BillingController::class, "
                + "'listInvoices'])->name('billing-api.list-invoices')->middleware('auth'); // @jrpilot-api Billing.listInvoices\n"), routes);
        assertTrue(routes.contains("Route::post('/billing-api/customers/{customer}/invoices/save'"), routes);
        assertTrue(c.containsKey(s.folder() + "/BillingClient.php"), c.keySet().toString());
        String data = c.get(s.folder() + "/Data/InvoiceData.php").after;
        assertTrue(data.contains("'customer' => $this->customer === null ? null : $this->customer->toArray(),"), data);
        assertTrue(data.contains("'lines' => array_map(fn ($row) => $row->toArray(), $this->lines),"), data);
        assertTrue(data.contains("'api_id' => $this->id"), data);
        assertEquals(List.of("GET /billing-api/customers/{customer}/invoices  ->  BillingController@listInvoices",
                "POST /billing-api/customers/{customer}/invoices/save  ->  BillingController@saveListInvoices"), w.made);
    }

    @Test
    void theFunctionIsAddedToAnExistingControllerAndReplacedWhenMadeAgain() throws Exception {
        TestProject tp = new TestProject(dir).laravel(12);
        String original = "<?php\r\n\r\nnamespace App\\Http\\Controllers;\r\n\r\nuse App\\Models\\Report;\r\nuse Foo\\Request;\r\n\r\n"
                + "class ReportsController extends Controller\r\n{\r\n    // keep this comment { with a brace\r\n"
                + "    public function index()\r\n    {\r\n        return 'reports';\r\n    }\r\n}\r\n";
        tp.file("app/Http/Controllers/ReportsController.php", original);
        ApiSpec s = liveSpec();
        ControllerApiWriter.Target t = new ControllerApiWriter.Target();
        t.controller = "ReportsController";
        t.routeFile = "none";
        Map<String, Change> c = byPath(new ControllerApiWriter(LaravelProfile.of(dir, null), s, "listInvoices", t).generate());
        Change ch = c.get("app/Http/Controllers/ReportsController.php");
        assertNotNull(ch);
        assertFalse(ch.create);
        String after = ch.after;
        assertTrue(after.contains("\r\n") && !after.replace("\r\n", "").contains("\n"), "CRLF kept");
        String lf = after.replace("\r\n", "\n");
        assertTrue(lf.contains("    // keep this comment { with a brace\n    public function index()\n    {\n        return 'reports';\n    }\n\n"
                + "    /**\n     * GET /customers/{customer}/invoices"), lf);
        assertTrue(lf.contains("public function listInvoices(\\Illuminate\\Http\\Request $request, BillingClient $client, $customer)"),
                "Request is taken by Foo\\Request: the full name is used: " + lf);
        assertTrue(lf.contains("use Foo\\Request;\nuse " + s.namespace() + "\\BillingApiException;\nuse " + s.namespace() + "\\BillingClient;\n"), lf);
        assertFalse(c.containsKey("routes/web.php"));

        // made again with another query: only the tagged function changes
        tp.file("app/Http/Controllers/ReportsController.php", after);
        s.endpoints.get(0).query = "status=open&page=1";
        String again = byPath(new ControllerApiWriter(LaravelProfile.of(dir, null), s, "listInvoices", t).generate())
                .get("app/Http/Controllers/ReportsController.php").after.replace("\r\n", "\n");
        assertTrue(again.contains("$request->only(['status', 'page'])"), again);
        assertEquals(1, again.split("public function listInvoices\\(", -1).length - 1, "replaced, not added twice");
        tp.file("app/Http/Controllers/ReportsController.php", again.replace("\n", "\r\n"));
        assertTrue(new ControllerApiWriter(LaravelProfile.of(dir, null), s, "listInvoices", t).generate().stream()
                .noneMatch(x -> x.path.contains("Controllers")), "made again with nothing new: the controller does not change");
        assertTrue(again.contains("    }\n\n    /**\n") && again.endsWith("    }\n}\n"), "one blank line between functions, none before the end: " + again);
        assertTrue(again.contains("return 'reports';"));

        // a hand-written function of the same name is never replaced
        tp.file("app/Http/Controllers/ReportsController.php", original.replace("function index()", "function listInvoices()"));
        IllegalArgumentException ex = assertThrows(IllegalArgumentException.class,
                () -> new ControllerApiWriter(LaravelProfile.of(dir, null), s, "listInvoices", t).generate());
        assertTrue(ex.getMessage().contains("did not make"), ex.getMessage());
    }

    @Test
    void aPostEndpointValidatesTheRequestAndRoutesAreReplaced() throws Exception {
        new TestProject(dir).laravel(12);
        ApiSpec s = liveSpec();
        ApiSpec.Endpoint post = new ApiSpec.Endpoint();
        post.name = "createInvoice";
        post.method = "POST";
        post.path = "/invoices";
        post.requestSample = "{\"number\":\"A-1\",\"total\":10.5,\"email\":\"a@b.co\"}";
        post.responseSample = "{\"id\":1,\"number\":\"A-1\"}";
        s.endpoints.add(post);
        ControllerApiWriter.Target t = new ControllerApiWriter.Target();
        t.controller = "InvoicesApiController";
        t.routeFile = "api";
        ControllerApiWriter w = new ControllerApiWriter(LaravelProfile.of(dir, null), s, "createInvoice", t);
        Map<String, Change> c = byPath(w.generate());
        String ctl = c.get("app/Http/Controllers/InvoicesApiController.php").after;
        assertTrue(ctl.contains("$data = $request->validate([") && ctl.contains("'email' => ["), ctl);
        assertTrue(ctl.contains("$client->createInvoice(CreateInvoicePayload::fromArray($data), [])"), ctl);
        assertTrue(ctl.contains("return response()->json($result->toArray());"), ctl);
        assertTrue(w.notes.stream().anyMatch(n -> n.contains("routes/api.php is not there")), w.notes.toString());
        String routes = c.get("routes/web.php").after;
        String moved = ControllerApiWriter.routeLine(routes, "Billing.createInvoice", "Route::post('/x', [A::class, 'b'])");
        assertEquals(1, moved.split("@jrpilot-api Billing.createInvoice", -1).length - 1);
        assertTrue(moved.contains("Route::post('/x', [A::class, 'b']); // @jrpilot-api Billing.createInvoice"));
        assertThrows(IllegalArgumentException.class, () -> {
            ControllerApiWriter.Target bad = new ControllerApiWriter.Target();
            bad.controller = "invoices controller";
            new ControllerApiWriter(LaravelProfile.of(dir, null), s, "createInvoice", bad).generate();
        });
        assertNull(ControllerApiWriter.Segment.tagged(ctl, "Billing.createInvoic"));
        assertNotNull(ControllerApiWriter.Segment.tagged(ctl, "Billing.createInvoice"));
    }
}
