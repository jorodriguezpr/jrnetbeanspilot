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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.13.0: Connect to an API: sample JSON, cURL, the spec, and the code it makes. */
class ApiClientTest {

    @TempDir
    Path dir;

    static final String INVOICE = "{\"id\":10,\"number\":\"INV-10\",\"total\":125.50,\"paid\":false,\"issued_on\":\"2026-12-01\","
            + "\"created_at\":\"2026-12-01T10:00:00Z\",\"customer\":{\"id\":3,\"name\":\"Ana\",\"email\":\"ana@example.com\"},"
            + "\"lines\":[{\"sku\":\"A1\",\"qty\":2,\"price\":10.25},{\"sku\":\"B2\",\"qty\":1,\"price\":3,\"note\":null}],\"tags\":[\"vip\"]}";

    @Test
    void theShapeOfSampleJson() {
        JsonShape.Node n = JsonShape.of(INVOICE);
        assertEquals("integer", n.fields.get("id").type);
        assertEquals("number", n.fields.get("total").type);
        assertEquals("boolean", n.fields.get("paid").type);
        assertEquals("date", n.fields.get("issued_on").format);
        assertEquals("datetime", n.fields.get("created_at").format);
        assertEquals("email", n.fields.get("customer").fields.get("email").format);
        JsonShape.Node line = n.fields.get("lines").item;
        assertEquals("number", line.fields.get("price").type, "2 items: 10.25 and 3 are numbers");
        assertTrue(line.fields.get("note").optional && line.fields.get("note").nullable);
        assertEquals("data", JsonShape.listPath(JsonShape.of("{\"data\":[" + INVOICE + "],\"meta\":{\"page\":1}}")));
        assertEquals("", JsonShape.listPath(JsonShape.of("[" + INVOICE + "]")));
        assertNull(JsonShape.listPath(n));
        IllegalArgumentException bad = assertThrows(IllegalArgumentException.class, () -> JsonShape.of("{\n  \"a\": 1,\n  \"b\" 2\n}"));
        assertTrue(bad.getMessage().contains("line 3"), bad.getMessage());
        assertEquals("{\n  \"a\": [\n    1,\n    2.5\n  ]\n}", JsonShape.pretty("{\"a\":[1,2.5]}"));
        assertEquals("[\n    'a' => 1,\n    'b' => 'it\\'s',\n]", JsonShape.php(JsonShape.read("{\"a\":1,\"b\":\"it's\"}"), "", "    "));
    }

    @Test
    void curlCommandsFromDocsPostmanAndWindows() {
        CurlImport.Result r = CurlImport.parse("curl -X POST 'https://api.example.com/v1/invoices?draft=1' \\\n"
                + "  -H 'Authorization: Bearer abc123' \\\n  -H 'Content-Type: application/json' -H 'Accept-Language: es' \\\n"
                + "  --data-raw '{\"number\":\"INV-1\",\"total\":10.5}'");
        assertEquals("POST", r.method);
        assertEquals("https://api.example.com/v1/invoices", r.url);
        assertEquals("draft=1", r.query);
        assertEquals("bearer", r.authType);
        assertEquals("abc123", r.token);
        assertEquals(Map.of("Accept-Language", "es"), r.headers);
        assertTrue(r.body.contains("\"number\": \"INV-1\""), r.body);
        CurlImport.Result w = CurlImport.parse("curl \"http://10.0.0.5:8080/api/items\" ^\n  -H \"X-API-Key: k-9\" ^\n"
                + "  -d \"{^\"name^\":^\"Box^\"}\"");
        assertEquals("POST", w.method, "data without -X is a POST");
        assertEquals("header", w.authType);
        assertEquals("X-API-Key", w.authKeyName);
        assertTrue(w.body.contains("\"name\": \"Box\""), w.body);
        CurlImport.Result b = CurlImport.parse("curl -u app:pa55 https://h.test/x");
        assertEquals("basic", b.authType);
        assertEquals("pa55", b.password);
        CurlImport.Result q = CurlImport.parse("curl -G https://h.test/search -d q=box -d api_key=S3");
        assertEquals("GET", q.method);
        assertEquals("query", q.authType);
        assertEquals("q=box", q.query);
        assertEquals("https://h.test", CurlImport.origin("https://h.test/a/b?c=1"));
        assertEquals("/invoices/7", CurlImport.pathAfter("https://api.example.com/v1/invoices/7", "https://api.example.com/v1/"));
        assertThrows(IllegalArgumentException.class, () -> CurlImport.parse("wget https://x"));
    }

    @Test
    void namesTheMatchOfFieldsAndColumnsAndTheSavedSpec() {
        assertEquals("listInvoices", ApiSpec.suggestName("GET", "/v1/invoices"));
        assertEquals("getInvoice", ApiSpec.suggestName("GET", "/invoices/{id}"));
        assertEquals("createInvoice", ApiSpec.suggestName("POST", "/invoices"));
        assertEquals("updateCategory", ApiSpec.suggestName("PATCH", "/categories/42"));
        assertEquals("deleteInvoice", ApiSpec.suggestName("DELETE", "/invoices/{id}"));
        assertEquals("PayGate", ApiSpec.studly("pay-gate API"));
        Map<String, String> m = ApiSpec.autoMap(List.of("id", "number", "customer.id", "customer.name", "total"),
                List.of("id", "external_id", "number", "customer_id", "customer_name", "amount"));
        assertEquals("external_id", m.get("id"));
        assertEquals("customer_id", m.get("customer.id"));
        assertEquals("customer_name", m.get("customer.name"));
        assertFalse(m.containsKey("total"));
        assertFalse(m.containsValue("id"), "the model's primary key is never guessed");

        ApiSpec s = spec("bearer");
        s.auth.token = "very-secret";
        String json = s.toJson();
        assertFalse(json.contains("very-secret"), "no secrets in the saved spec");
        ApiSpec back = ApiSpec.fromJson(json);
        assertNotNull(back);
        assertEquals(s.endpoints.size(), back.endpoints.size());
        assertEquals("data", back.endpoints.get(0).listPath);
        assertNull(back.endpoints.get(1).listPath);
        assertEquals("external_id", back.endpoints.get(0).mappings.get(0).modelKey);
        assertEquals("customer_name", back.endpoints.get(2).mappings.get(0).fields.get("customer.name"));
        assertEquals("", back.auth.token);
    }

    static ApiSpec spec(String auth) {
        ApiSpec s = new ApiSpec();
        s.name = "Billing";
        s.baseUrl = "https://billing.example.com/api";
        s.auth.type = auth;
        s.auth.token = "tok-1";
        s.auth.keyName = "X-API-Key";
        s.auth.tokenUrl = "https://billing.example.com/oauth/token";
        s.auth.clientId = "cid";
        s.auth.clientSecret = "csec";
        s.middleware = "auth";
        ApiSpec.Endpoint list = new ApiSpec.Endpoint();
        list.method = "GET";
        list.path = "/invoices";
        list.name = "listInvoices";
        list.query = "status=open";
        list.responseSample = "{\"data\":[" + INVOICE + "]}";
        list.listPath = "data";
        ApiSpec.Mapping save = new ApiSpec.Mapping();
        save.model = "Order";
        save.direction = "receive";
        save.apiKey = "id";
        save.modelKey = "external_id";
        save.fields.put("id", "external_id");
        save.fields.put("number", "number");
        save.fields.put("customer.name", "customer_name");
        list.mappings.add(save);
        s.endpoints.add(list);
        ApiSpec.Endpoint get = new ApiSpec.Endpoint();
        get.method = "GET";
        get.path = "/invoices/{id}";
        get.name = "getInvoice";
        get.responseSample = INVOICE;
        s.endpoints.add(get);
        ApiSpec.Endpoint create = new ApiSpec.Endpoint();
        create.method = "POST";
        create.path = "/invoices";
        create.name = "createInvoice";
        create.requestSample = "{\"number\":\"INV-1\",\"issued_on\":\"2026-12-01\",\"customer\":{\"name\":\"Ana\",\"email\":\"a@b.co\"},"
                + "\"lines\":[{\"sku\":\"A\",\"qty\":1}],\"notes\":null}";
        create.responseSample = INVOICE;
        ApiSpec.Mapping send = new ApiSpec.Mapping();
        send.model = "Order";
        send.direction = "send";
        send.fields.put("number", "number");
        send.fields.put("issued_on", "issued_on");
        send.fields.put("customer.name", "customer_name");
        create.mappings.add(send);
        s.endpoints.add(create);
        return s;
    }

    private TestProject project(boolean crlf) throws Exception {
        TestProject t = new TestProject(dir).laravel(12);
        String env = "APP_NAME=Laravel\nAPP_ENV=local\n";
        t.file(".env", crlf ? env.replace("\n", "\r\n") : env);
        t.file(".env.example", env);
        t.file(".gitignore", "/vendor\n.env\n");
        t.file("config/services.php", "<?php\n\nreturn [\n\n    'postmark' => [\n        'token' => env('POSTMARK_TOKEN'),\n    ],\n\n];\n");
        t.file("app/Models/Order.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\n"
                + "class Order extends Model\n{\n    protected $fillable = ['external_id', 'number', 'customer_name', 'issued_on'];\n}\n");
        if (crlf) {
            t.file("routes/web.php", t.read("routes/web.php").replace("\n", "\r\n"));
        }
        return t;
    }

    private static String after(List<Change> changes, String path) {
        for (Change c : changes) {
            if (c.path.equals(path)) {
                return c.after;
            }
        }
        throw new AssertionError("no change of " + path + " in " + changes.stream().map(c -> c.path).toList());
    }

    @Test
    void theCodeItMakes() throws Exception {
        project(false);
        ApiClientGenerator g = new ApiClientGenerator(LaravelProfile.of(dir, null), spec("bearer"));
        List<Change> changes = g.generate();
        List<String> paths = changes.stream().map(c -> c.path).toList();
        for (String f : List.of("config/services.php", ".env", ".env.example", "app/Services/BillingApi/BillingClient.php",
                "app/Services/BillingApi/BillingApiException.php", "app/Services/BillingApi/BillingSync.php",
                "app/Services/BillingApi/Data/InvoiceData.php", "app/Services/BillingApi/Data/InvoiceCustomerData.php",
                "app/Services/BillingApi/Data/InvoiceLineData.php", "app/Services/BillingApi/Data/CreateInvoicePayload.php",
                "app/Console/Commands/BillingSaveListInvoicesToOrders.php", "app/Http/Controllers/BillingApiController.php",
                "app/Http/Requests/BillingApi/CreateInvoiceRequest.php", "routes/web.php", "resources/views/billing-api/index.blade.php",
                "resources/views/billing-api/list-invoices.blade.php", "resources/views/billing-api/create-invoice.blade.php",
                "resources/views/billing-api/_value.blade.php", "tests/Feature/BillingApiTest.php", ".jrpilot/api/billing.json")) {
            assertTrue(paths.contains(f), "missing " + f + " in " + paths);
        }
        assertTrue(after(changes, ".env").contains("BILLING_API_TOKEN=tok-1"));
        assertTrue(after(changes, ".env.example").contains("BILLING_API_TOKEN=\n"), "no secret in .env.example");
        String services = after(changes, "config/services.php");
        assertTrue(services.contains("'postmark' => [") && services.contains("    'billing' => [\n        'base_url' => env('BILLING_API_URL'),\n"
                + "        'token' => env('BILLING_API_TOKEN'),"), services);
        String client = after(changes, "app/Services/BillingApi/BillingClient.php");
        assertTrue(client.contains("public function listInvoices(array $query = []): array"), client);
        assertTrue(client.contains("return array_map(fn ($row) => InvoiceData::fromArray((array) $row), (array) ($response->json('data') ?? []));"));
        assertTrue(client.contains("public function getInvoice($id, array $query = []): InvoiceData"));
        assertTrue(client.contains("$this->send('GET', 'invoices/' . rawurlencode((string) $id), ['query' => $query]);"));
        assertTrue(client.contains("public function createInvoice(CreateInvoicePayload $payload, array $query = []): InvoiceData"));
        assertTrue(client.contains("return $request->withToken((string) ($this->config['token'] ?? ''));"));
        String data = after(changes, "app/Services/BillingApi/Data/InvoiceData.php");
        assertTrue(data.contains("    public ?int $id = null;\n    public ?string $number = null;\n    public ?float $total = null;"), data);
        assertTrue(data.contains("    /** @var InvoiceLineData[] */\n    public array $lines = [];"));
        assertTrue(data.contains("$item->customer = isset($data['customer']) && is_array($data['customer']) ? InvoiceCustomerData::fromArray("
                + "$data['customer']) : null;"));
        assertTrue(data.contains("public function toOrderAttributes(): array"));
        assertTrue(data.contains("'customer_name' => $this->customer ? $this->customer->name : null,"), data);
        String payload = after(changes, "app/Services/BillingApi/Data/CreateInvoicePayload.php");
        assertTrue(payload.contains("public static function fromOrder(Order $order): self"));
        assertTrue(payload.contains("$item->customer = $item->customer ?? new CreateInvoiceCustomerData();"), payload);
        assertTrue(payload.contains("$item->issued_on".replace("issued_on", "issuedOn") + " = $order->issued_on instanceof \\DateTimeInterface ? "
                + "$order->issued_on->format('Y-m-d')"), payload);
        assertTrue(payload.contains("return array_filter($data, fn ($value) => $value !== null && $value !== []);"));
        String sync = after(changes, "app/Services/BillingApi/BillingSync.php");
        assertTrue(sync.contains("Order::updateOrCreate(['external_id' => $record->id], $record->toOrderAttributes());"), sync);
        String rules = after(changes, "app/Http/Requests/BillingApi/CreateInvoiceRequest.php");
        assertTrue(rules.contains("'number' => ['required', 'string', 'max:255'],"), rules);
        assertTrue(rules.contains("'customer.email' => ['required', 'string', 'email'],"));
        assertTrue(rules.contains("'lines.*.qty' => ['required', 'integer'],"));
        assertTrue(rules.contains("'notes' => ['nullable'],"), "null in the sample: not required");
        String routes = after(changes, "routes/web.php");
        assertTrue(routes.contains("use App\\Http\\Controllers\\BillingApiController;"));
        assertTrue(routes.contains("Route::middleware(['auth'])->prefix('billing-api')->name('billing-api.')->group(function () {"));
        assertTrue(routes.contains("Route::post('/create-invoice/order/{id}', [BillingApiController::class, 'createInvoiceFromOrder'])"
                + "->name('create-invoice.from-order');"));
        String form = after(changes, "resources/views/billing-api/create-invoice.blade.php");
        assertTrue(form.contains("name=\"customer[email]\" value=\"{{ old('customer.email', data_get($data, 'customer.email')) }}\""), form);
        assertTrue(form.contains("data-add-row=\"lines\""));
        assertTrue(form.contains("@error('api')"));
        String test = after(changes, "tests/Feature/BillingApiTest.php");
        assertTrue(test.contains("class BillingApiTest extends TestCase"));
        assertTrue(test.contains("public function test_list_invoices(): void"));
        assertTrue(test.contains("$this->expectException(BillingApiException::class);"));
        assertTrue(g.notes.stream().anyMatch(n -> n.contains("billing:save-list-invoices-to-orders")), g.notes.toString());
    }

    @Test
    void runningAgainReplacesItsOwnPartsAndKeepsLineEndings() throws Exception {
        TestProject t = project(true);
        ApiSpec s = spec("oauth2");
        for (Change c : new ApiClientGenerator(LaravelProfile.of(dir, null), s).generate()) {
            Path f = dir.resolve(c.path);
            Files.createDirectories(f.getParent());
            Files.writeString(f, c.after, StandardCharsets.UTF_8);
        }
        String env = t.read(".env");
        assertFalse(env.replace("\r\n", "").contains("\n"), "CRLF of .env kept");
        assertTrue(env.contains("BILLING_API_CLIENT_SECRET=csec"));
        assertFalse(t.read(".env.example").contains("csec"));
        assertTrue(t.read("app/Services/BillingApi/BillingClient.php").contains("return $request->withToken($this->accessToken());"));
        // a second run with a new endpoint: one group of routes and one 'billing' entry, the new method in the client
        ApiSpec.Endpoint del = new ApiSpec.Endpoint();
        del.method = "DELETE";
        del.path = "/invoices/{id}";
        del.name = "deleteInvoice";
        s.endpoints.add(del);
        s.auth.clientSecret = "";
        List<Change> again = new ApiClientGenerator(LaravelProfile.of(dir, null), s).generate();
        String routes = after(again, "routes/web.php");
        assertEquals(1, routes.split("prefix\\('billing-api'\\)", -1).length - 1, routes);
        assertTrue(routes.contains("Route::match(['get', 'post'], '/delete-invoice'"));
        assertFalse(routes.replace("\r\n", "").contains("\n"), "CRLF of routes/web.php kept");
        assertTrue(again.stream().noneMatch(c -> c.path.equals("config/services.php")), "the settings are the same: no change");
        String services = t.read("config/services.php");
        assertEquals(1, services.split("'billing' => \\[", -1).length - 1, services);
        assertTrue(after(again, "app/Services/BillingApi/BillingClient.php").contains("public function deleteInvoice($id, array $query = []): array"));
        assertTrue(again.stream().noneMatch(c -> c.path.equals(".env") && !c.after.contains("BILLING_API_CLIENT_SECRET=csec")),
                "an empty secret in the wizard keeps the one in .env");
    }

    @Test
    void otherSignInsAndPest() throws Exception {
        TestProject t = project(false);
        t.file("tests/Pest.php", "<?php\n");
        for (String auth : List.of("none", "basic", "header", "query")) {
            List<Change> c = new ApiClientGenerator(LaravelProfile.of(dir, null), spec(auth)).generate();
            String client = after(c, "app/Services/BillingApi/BillingClient.php");
            switch (auth) {
                case "basic":
                    assertTrue(client.contains("withBasicAuth("));
                    break;
                case "header":
                    assertTrue(client.contains("withHeaders([(string) ($this->config['key_name'] ?? 'X-API-Key')"));
                    break;
                case "query":
                    assertTrue(client.contains("$options['query'] = array_merge("));
                    break;
                default:
                    assertTrue(client.contains("        return $request;\n"));
            }
            String test = after(c, "tests/Feature/BillingApiTest.php");
            assertTrue(test.contains("it('calls list invoices', function () {"), test);
            assertFalse(test.contains("class BillingApiTest"));
        }
    }
}
