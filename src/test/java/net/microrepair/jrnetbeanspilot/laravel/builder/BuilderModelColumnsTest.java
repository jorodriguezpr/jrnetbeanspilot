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
package net.microrepair.jrnetbeanspilot.laravel.builder;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.Json;
import net.microrepair.jrnetbeanspilot.laravel.ProjectInfo;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * 0.24.0: the bound parts reach every model: one in a folder under app/Models with its own $table, and one whose table
 * no migration makes (an existing database), read from the model's $fillable when the database cannot be read.
 */
class BuilderModelColumnsTest {

    @TempDir
    Path dir;

    private static String model(String ns, String cls, String body) {
        return "<?php\n\nnamespace " + ns + ";\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass " + cls + " extends Model\n{\n"
                + body + "}\n";
    }

    private LaravelProfile profile() throws Exception {
        new TestProject(dir).laravel(11)
                .file("app/Models/Shop/Item.php", model("App\\Models\\Shop", "Item", "    protected $table = 'tbl_items';\n"))
                .file("database/migrations/2026_01_01_000000_create_tbl_items.php", "<?php\nuse Illuminate\\Database\\Migrations\\"
                        + "Migration;\nuse Illuminate\\Database\\Schema\\Blueprint;\nuse Illuminate\\Support\\Facades\\Schema;\n\n"
                        + "return new class extends Migration {\n    public function up(): void\n    {\n        Schema::create('TBL_ITEMS', "
                        + "function (Blueprint $table) {\n            $table->id();\n            $table->string('code', 20);\n"
                        + "            $table->decimal('price', 10, 2);\n            $table->timestamps();\n        });\n    }\n};\n")
                .file("app/Models/Customer.php", model("App\\Models", "Customer", "    protected $fillable = ['name'];\n"))
                .file("app/Models/Invoice.php", model("App\\Models", "Invoice", "    protected $fillable = ['customer_id', 'number', "
                        + "'amount', 'paid_on', 'paid'];\n\n    protected function casts(): array\n    {\n        return ['amount' => "
                        + "'decimal:2', 'paid_on' => 'date', 'paid' => 'boolean'];\n    }\n"));
        return LaravelProfile.of(dir, ProjectInfo.detect(dir, ""));
    }

    private BuilderServer server() {
        return new BuilderServer(dir, new BuilderServer.Host() {
            @Override
            public net.microrepair.jrnetbeanspilot.laravel.expert.LaravelExpert.Ai ai() {
                return null;
            }

            @Override
            public void review(Path root, String message, List<String> notes, List<Change> changes) {
            }

            @Override
            public void written(Path root, String message, net.microrepair.jrnetbeanspilot.laravel.ChangeJournal.Turn turn) {
            }

            @Override
            public String php() {
                return dir.resolve("no-php-here").toString(); // the database cannot be read
            }

            @Override
            public Path schemaCache() {
                return dir.resolve("cache");
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static Map<String, String> types(Map<String, Object> r) {
        Map<String, String> t = new LinkedHashMap<>();
        ((List<Map<String, Object>>) r.get("fields")).forEach(f -> t.put(Json.str(f, "name", ""), Design.type(f)));
        return t;
    }

    @Test
    void modelInAFolderWithItsOwnTable() throws Exception {
        LaravelProfile p = profile();
        assertEquals("app/Models/Shop/Item.php", ModelFiles.file(p, "Item"));
        assertEquals("App\\Models\\Shop\\Item", ModelFiles.cls(p, "Item"));
        assertEquals("tbl_items", ModelFiles.table(p, "Item"));
        assertEquals("App\\Models\\Customer", ModelFiles.cls(p, "Customer"));
        assertEquals("App\\Models\\Ghost", ModelFiles.cls(p, "Ghost"), "a model not made yet goes in app/Models");
        Map<String, Object> r = server().api("columns", Json.obj("model", "Item"));
        assertEquals("migrations", r.get("from"), Json.write(r));
        assertEquals("text", types(r).get("code"), "the migration's table name in capitals still matches: " + types(r));
        assertEquals("number", types(r).get("price"));
        assertTrue(Json.write(r.get("columns")).contains("\"created_at\""), "every column is listed to choose from");
    }

    @Test
    void columnsFromTheModelWhenNothingElseKnowsThem() throws Exception {
        profile();
        Map<String, Object> r = server().api("columns", Json.obj("model", "Invoice"));
        assertEquals("model", r.get("from"), Json.write(r));
        assertEquals("invoices", r.get("table"));
        Map<String, String> t = types(r);
        assertEquals("select", t.get("customer_id"), t.toString());
        assertEquals("number", t.get("amount"));
        assertEquals("date", t.get("paid_on"));
        assertEquals("checkbox", t.get("paid"));
        assertTrue(Json.write(r).contains("\"model\":\"Customer\",\"label\":\"name\""), Json.write(r));
        Map<String, Object> missing = server().api("columns", Json.obj("model", "Ghost"));
        assertTrue(Json.str(missing, "error", "").contains("was not found"), Json.write(missing));
    }

    @Test
    void theCodeUsesTheModelsRealClass() throws Exception {
        LaravelProfile p = profile();
        @SuppressWarnings("unchecked")
        Map<String, Object> d = (Map<String, Object>) Json.parse("{\"title\": \"Items\", \"name\": \"items\", \"items\": ["
                + "{\"type\": \"datasource\", \"name\": \"items\", \"model\": \"Item\"},"
                + "{\"type\": \"datagrid\", \"source\": \"items\", \"columns\": [{\"field\": \"code\", \"label\": \"Code\"}]},"
                + "{\"type\": \"chart\", \"kind\": \"bar\", \"data\": \"model\", \"model\": \"Item\", \"group\": \"code\"}]}");
        PageWriter.Result r = new PageWriter(p).build(d, "");
        assertFalse(r.blocked, r.message);
        String c = r.changes.stream().filter(x -> x.path.equals("app/Http/Controllers/ItemsController.php")).findFirst().get().after;
        assertTrue(c.contains("use App\\Models\\Shop\\Item;"), c);
        assertFalse(c.contains("use App\\Models\\Item;"), c);
        assertTrue(r.notes.stream().noneMatch(n -> n.contains("not in app/Models")), r.notes.toString());
    }

    @Test
    void modelsWithUnderscoresKeepTheirNames() throws Exception {
        LaravelProfile p = profile();
        new TestProject(dir).file("app/Models/Order_item.php", model("App\\Models", "Order_item", "    protected $fillable = "
                + "['tbl_customer_id', 'qty'];\n"))
                .file("app/Models/tbl_customer.php", model("App\\Models", "tbl_customer", "    protected $table = 'tbl_customer';\n"
                + "    protected $fillable = ['name'];\n"));
        p = LaravelProfile.of(dir, ProjectInfo.detect(dir, ""));
        assertEquals("Order_item", Design.modelName("Order_item"));
        assertEquals("tbl_customer", Design.modelName("tbl_customer"));
        assertEquals("Customer", Design.modelName("customer"), "a word typed for a new model gets its capital");
        assertEquals("CustomerOrder", Design.modelName("customer order"));
        assertEquals("order_items", ModelFiles.table(p, "Order_item"));
        assertEquals("tbl_customer", ModelFiles.table(p, "tbl_customer"));
        Map<String, Object> cols = server().api("columns", Json.obj("model", "Order_item"));
        assertTrue(Json.write(cols).contains("\"model\":\"tbl_customer\""), "the key points to the model with underscores: "
                + Json.write(cols));
        @SuppressWarnings("unchecked")
        Map<String, Object> d = (Map<String, Object>) Json.parse("{\"title\": \"Lines\", \"name\": \"lines\", \"items\": ["
                + "{\"type\": \"datasource\", \"name\": \"lines\", \"model\": \"Order_item\"},"
                + "{\"type\": \"form\", \"datasource\": \"lines\", \"children\": [{\"type\": \"number\", \"name\": \"qty\", "
                + "\"label\": \"Qty\"}, {\"type\": \"navigator\", \"source\": \"lines\"}]},"
                + "{\"type\": \"select\", \"name\": \"tbl_customer_id\", \"label\": \"Customer\", \"source\": {\"model\": \"tbl_customer\", "
                + "\"label\": \"name\", \"value\": \"id\"}},"
                + "{\"type\": \"chart\", \"data\": \"model\", \"model\": \"Order_item\", \"group\": \"qty\"},"
                + "{\"type\": \"list\", \"data\": \"model\", \"model\": \"tbl_customer\", \"ctitle\": \"name\"}]}");
        Design.normalize(d);
        assertEquals("Order_item", Design.dataSources(d).get(0).get("model"));
        PageWriter.Result r = new PageWriter(p).build(d, "");
        assertFalse(r.blocked, r.message);
        String c = r.changes.stream().filter(x -> x.path.equals("app/Http/Controllers/LinesController.php")).findFirst().get().after;
        assertTrue(c.contains("use App\\Models\\Order_item;") && c.contains("use App\\Models\\tbl_customer;"), c);
        assertTrue(c.contains("Order_item::query()") && c.contains("tbl_customer::query()"), c);
        assertFalse(c.contains("OrderItem") || c.contains("TblCustomer"), c);
        assertTrue(c.contains("public function linesSave("), c);
        assertTrue(r.notes.stream().noneMatch(n -> n.contains("not in app/Models")), r.notes.toString());
    }
}
