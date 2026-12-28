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
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.14.0: the API functions of an application, and editing one function. */
class ApiCallsTest {

    @TempDir
    Path dir;

    static final String CONTROLLER = "<?php\n\nnamespace App\\Http\\Controllers;\n\nuse App\\Services\\Api\\Billing\\BillingClient;\n"
            + "use GuzzleHttp\\Client;\nuse Illuminate\\Http\\Request;\nuse Illuminate\\Support\\Facades\\Http;\n\n"
            + "class SyncController extends Controller\n{\n    private const BASE = 'https://crm.test/api';\n\n"
            + "    public function __construct(protected BillingClient $billing)\n    {\n    }\n\n"
            + "    /**\n     * Made by the tool.\n     *\n     * @jrpilot-api Billing.listInvoices\n     */\n"
            + "    public function listInvoices(Request $request, BillingClient $client)\n    {\n"
            + "        return response()->json($client->listInvoices([]));\n    }\n\n"
            + "    public function contacts()\n    {\n"
            + "        $r = Http::withToken(config('crm.token'))->timeout(10)->get(self::BASE . '/contacts', ['page' => 1]);\n"
            + "        // Http::get('https://commented.out');\n"
            + "        return Http::acceptJson()->post('https://crm.test/api/notes', ['a' => 1])->json();\n    }\n\n"
            + "    public function weather()\n    {\n        $g = new Client();\n"
            + "        return $g->request('GET', 'https://weather.test/today')->getBody();\n    }\n\n"
            + "    public function legacy($id)\n    {\n        $ch = curl_init('https://old.test/item/' . $id);\n"
            + "        return file_get_contents('https://old.test/ping');\n    }\n\n"
            + "    public function usesTheClient()\n    {\n        return $this->billing->getInvoice(5)->toArray();\n    }\n\n"
            + "    public function plain()\n    {\n        return view('home');\n    }\n}\n";

    @Test
    void findsEveryKindOfApiCall() throws Exception {
        TestProject tp = new TestProject(dir).laravel(12);
        tp.file("app/Http/Controllers/SyncController.php", CONTROLLER);
        tp.file("routes/web.php", "<?php\n\nuse App\\Http\\Controllers\\SyncController;\nuse Illuminate\\Support\\Facades\\Route;\n\n"
                + "Route::get('/crm/contacts', [SyncController::class, 'contacts']);\n");
        tp.file("app/Services/Api/Billing/BillingClient.php", "<?php\n\nnamespace App\\Services\\Api\\Billing;\n\nclass BillingClient\n{\n"
                + "    public function listInvoices(array $query = []): array\n    {\n"
                + "        $response = $this->send('GET', 'invoices', ['query' => $query]);\n\n        return (array) $response->json();\n    }\n\n"
                + "    protected function send(string $method, string $uri, array $options = [])\n    {\n"
                + "        return $this->http()->send($method, $uri, $options);\n    }\n}\n");
        List<ApiCalls.Function> all = ApiCalls.scan(dir, Set.of("App\\Services\\Api\\Billing\\BillingClient"));
        Map<String, ApiCalls.Function> by = new LinkedHashMap<>();
        for (ApiCalls.Function f : all) {
            by.put(f.label(), f);
        }
        assertEquals(Set.of("SyncController@listInvoices", "SyncController@contacts", "SyncController@weather", "SyncController@legacy",
                "SyncController@usesTheClient", "BillingClient@listInvoices"), by.keySet(), by.keySet().toString());
        ApiCalls.Function made = by.get("SyncController@listInvoices");
        assertEquals("jrpilot", made.kind);
        assertEquals("Billing.listInvoices", made.tag);
        assertEquals("Billing", made.api());
        assertEquals("listInvoices", made.endpoint());
        assertEquals("$client->listInvoices()", made.calls.get(0).target);
        ApiCalls.Function crm = by.get("SyncController@contacts");
        assertEquals("http", crm.kind);
        assertEquals(2, crm.calls.size(), "the commented call is left out");
        assertEquals("GET https://crm.test/api/contacts", crm.calls.get(0).label());
        assertEquals("POST https://crm.test/api/notes", crm.calls.get(1).label());
        assertEquals(List.of("GET /crm/contacts"), crm.routes);
        assertEquals("GET https://weather.test/today", by.get("SyncController@weather").calls.get(0).label());
        ApiCalls.Function legacy = by.get("SyncController@legacy");
        assertEquals("curl", legacy.kind);
        assertEquals("https://old.test/item/{…}", legacy.calls.get(0).target);
        assertEquals("GET https://old.test/ping", legacy.calls.get(1).label());
        assertEquals("$this->billing->getInvoice()", by.get("SyncController@usesTheClient").calls.get(0).target);
        ApiCalls.Function client = by.get("BillingClient@listInvoices");
        assertEquals("client", client.kind);
        assertEquals("GET invoices", client.calls.get(0).label());
    }

    @Test
    void oneFunctionIsEditedAndPutBack() {
        MethodText.Part p = MethodText.find(CONTROLLER, "listInvoices");
        assertNotNull(p);
        assertTrue(p.text.startsWith("    /**\n     * Made by the tool."), p.text);
        assertTrue(p.text.endsWith("return response()->json($client->listInvoices([]));\n    }"), p.text);
        String edited = p.text.replace("listInvoices([])", "listInvoices(['status' => 'open'])");
        String back = MethodText.replace(CONTROLLER, "listInvoices", p.text, edited + "   \n\n");
        assertTrue(back.contains("$client->listInvoices(['status' => 'open'])"));
        assertEquals(CONTROLLER.length() + "['status' => 'open']".length() - 2, back.length(), "nothing else changed");

        assertTrue(MethodText.check("public function a() {").contains("not complete"));
        assertTrue(MethodText.check("public function a() {}\npublic function b() {}").contains("one function"));
        assertTrue(MethodText.check("$x = 1;\npublic function a() {}").contains("before the function"));
        assertTrue(MethodText.check("/** doc */\npublic function a()\n{\n    return '}';\n}").isEmpty(), "a brace in a string is fine");
        assertThrows(IllegalArgumentException.class, () -> MethodText.replace(CONTROLLER, "listInvoices", p.text, "oops"));
        assertThrows(IllegalStateException.class, () -> MethodText.replace(CONTROLLER.replace("listInvoices([]))", "listInvoices([1]))"),
                "listInvoices", p.text, edited), "the file changed meanwhile");
        assertThrows(IllegalArgumentException.class, () -> MethodText.replace(CONTROLLER, "listInvoices", p.text,
                edited.replace("function listInvoices(", "function contacts(")), "renamed onto another function");
        String crlf = CONTROLLER.replace("\n", "\r\n");
        MethodText.Part pc = MethodText.find(crlf, "plain");
        String backCrlf = MethodText.replace(crlf, "plain", pc.text, pc.text.replace("'home'", "'welcome'").replace("\r\n", "\n"));
        assertTrue(backCrlf.contains("return view('welcome');\r\n    }"), "CRLF kept");
        assertNull(MethodText.find(CONTROLLER, "nothing"));
    }
}
