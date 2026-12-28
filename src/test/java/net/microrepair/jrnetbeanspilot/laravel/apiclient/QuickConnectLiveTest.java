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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * 0.14.0: Quick connect against a REAL API and a REAL Laravel application, the way the dialog does it (Connect, the
 * safe sample, a new model, the function in a new and in an existing controller), the files written to disk.
 * Runs only with -Djrpilot.e2e.app=&lt;a scratch copy of a Laravel app&gt; -Djrpilot.e2e.url=&lt;list URL&gt;
 * -Djrpilot.e2e.token=&lt;bearer&gt;; then artisan migrate / test / serve check the result.
 */
class QuickConnectLiveTest {

    @Test
    void connectAndMakeTheCodeInARealApp() throws Exception {
        String app = System.getProperty("jrpilot.e2e.app", "");
        String url = System.getProperty("jrpilot.e2e.url", "");
        Assumptions.assumeTrue(!app.isEmpty() && !url.isEmpty(), "live test: set -Djrpilot.e2e.app and -Djrpilot.e2e.url");
        Path root = Path.of(app);
        LaravelProfile p = LaravelProfile.of(root, null);

        // 1. Connect: the list endpoint
        QuickConnect.Parts parts = QuickConnect.split(url);
        ApiSpec s = new ApiSpec();
        s.name = "Ledger";
        s.baseUrl = parts.base;
        s.auth.type = "bearer";
        s.auth.token = System.getProperty("jrpilot.e2e.token", "");
        s.pages = false;
        s.sync = false;
        s.middleware = "";
        Map<String, String> vals = new LinkedHashMap<>();
        ApiSpec.Endpoint list = new ApiSpec.Endpoint();
        list.path = QuickConnect.paramPath(parts.path, vals);
        list.query = parts.query;
        list.name = ApiSpec.suggestName("GET", list.path);
        ApiTry.Answer a = ApiTry.call(s, list, vals);
        System.out.println("CONNECT " + a.status + " " + a.ms + " ms, headers " + a.headers.keySet());
        assertEquals(200, a.status, a.body);
        list.responseSample = QuickConnect.safeSample(a.body);
        list.listPath = JsonShape.listPath(JsonShape.of(a.body));
        assertEquals("data", list.listPath);
        assertTrue(!list.responseSample.contains("INV-20"), "no real value in the sample");
        s.endpoints.add(list);

        // a new model from the answer, saved by the second function
        ModelFromApi m = ModelFromApi.plan(list.record(), "LedgerInvoice", "id");
        list.mappings.add(m.mapping());
        apply(root, m.files(p::exists, "2026_12_28_120000"));
        ControllerApiWriter.Target t1 = new ControllerApiWriter.Target();
        t1.controller = "Api/LedgerController";
        t1.routeFile = "web";
        t1.middleware = "";
        ControllerApiWriter w1 = new ControllerApiWriter(p, s, list.name, t1);
        List<Change> c1 = w1.generate();
        apply(root, c1);
        System.out.println("MADE " + w1.made + " notes " + w1.notes);

        // 2. Connect: one record (/invoices/21 -> /invoices/{id}) into an EXISTING controller
        Map<String, String> v2 = new LinkedHashMap<>();
        ApiSpec.Endpoint one = new ApiSpec.Endpoint();
        one.path = QuickConnect.paramPath(parts.path + "/21", v2);
        one.name = ApiSpec.suggestName("GET", one.path);
        ApiTry.Answer b = ApiTry.call(s, one, v2);
        assertEquals(200, b.status, b.body);
        one.responseSample = QuickConnect.safeSample(b.body);
        QuickConnect.putEndpoint(s, one);
        ControllerApiWriter.Target t2 = new ControllerApiWriter.Target();
        t2.controller = "EFormController";
        t2.routeFile = "web";
        t2.url = "/ledger-api/one/{id}";
        LaravelProfile p2 = LaravelProfile.of(root, null);
        ControllerApiWriter w2 = new ControllerApiWriter(p2, s, one.name, t2);
        apply(root, w2.generate());
        System.out.println("MADE " + w2.made);

        // 3. made again: nothing changes
        List<Change> again = new ControllerApiWriter(LaravelProfile.of(root, null), s, list.name, t1).generate();
        for (Change c : again) {
            System.out.println("AGAIN changes " + c.path);
            Files.writeString(Path.of(System.getProperty("java.io.tmpdir"), "again-before.txt"), c.before, StandardCharsets.UTF_8);
            Files.writeString(Path.of(System.getProperty("java.io.tmpdir"), "again-after.txt"), c.after, StandardCharsets.UTF_8);
            List<String> b4 = List.of(c.before.split("\n", -1));
            List<String> af = List.of(c.after.split("\n", -1));
            for (String line : af) {
                if (!b4.contains(line)) {
                    System.out.println("  + " + line);
                }
            }
            for (String line : b4) {
                if (!af.contains(line)) {
                    System.out.println("  - " + line);
                }
            }
        }
        assertTrue(again.stream().noneMatch(c -> c.path.contains("Controllers") || c.path.startsWith("routes/")),
                "the functions and routes are the same when made again");

        // 4. the API functions window's list, and the editor putting one function back
        List<net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.Function> fns = net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.scan(root,
                List.of(s.namespace() + "\\" + s.clientClass(), "App\\Services\\BillingApi\\BillingClient"));
        for (net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.Function f : fns) {
            System.out.println("FUNCTION " + f.label() + " | " + f.kindLabel() + " | " + f.tag + " | "
                    + f.calls.stream().map(net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.Call::label).toList() + " | " + f.routes);
        }
        assertTrue(fns.stream().anyMatch(f -> f.label().equals("EFormController@getInvoice") && f.kind.equals("jrpilot")
                && f.routes.contains("GET /ledger-api/one/{id}")));
        Path ctl = root.resolve("app/Http/Controllers/EFormController.php");
        String text = Files.readString(ctl, StandardCharsets.UTF_8);
        net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.Part part = net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.find(text, "getInvoice");
        String edited = part.text.replace("return response()->json($result->toArray());",
                "$data = $result->toArray();\n        $data['checked_at'] = now()->toIso8601String();\n\n        return response()->json($data);");
        Files.writeString(ctl, net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.replace(text, "getInvoice", part.text, edited), StandardCharsets.UTF_8);
        System.out.println("EDITED getInvoice()");
    }

    private static void apply(Path root, List<Change> changes) throws Exception {
        for (Change c : changes) {
            Path f = root.resolve(c.path);
            Files.createDirectories(f.getParent());
            Files.writeString(f, c.after, StandardCharsets.UTF_8);
            System.out.println((c.create ? "CREATE " : "EDIT   ") + c.path);
        }
    }
}
