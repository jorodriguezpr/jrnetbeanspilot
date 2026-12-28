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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.16.0: the table designer: a new table, and changes to a table that is there. */
class TableDesignerTest {

    @TempDir
    Path dir;

    static final LocalDateTime T = LocalDateTime.of(2026, 12, 28, 10, 0, 0);

    TestProject app() throws Exception {
        return new TestProject(dir).laravel(12)
                .file("database/migrations/2025_01_01_000000_create_customers_table.php", "<?php\nSchema::create('customers', function (Blueprint $table) {\n"
                        + "    $table->id();\n    $table->string('name');\n    $table->timestamps();\n});\n")
                .file("database/migrations/2025_01_02_000000_create_products_table.php", "<?php\nSchema::create('products', function (Blueprint $table) {\n"
                        + "    $table->id();\n    $table->string('sku', 30)->unique();\n    $table->string('title');\n    $table->decimal('price', 10, 2);\n"
                        + "    $table->integer('stock')->default(0);\n    $table->string('old_code')->nullable()->index();\n    $table->timestamps();\n});\n")
                .file("app/Models/Customer.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass Customer extends Model\n{\n}\n")
                .file("app/Models/Product.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;\n\nclass Product extends Model\n{\n"
                        + "    protected $fillable = [\n        'sku',\n        'title',\n        'price',\n        'stock',\n        'old_code',\n    ];\n\n"
                        + "    protected $casts = [\n        'price' => 'decimal:2',\n    ];\n}\n")
                .file("resources/views/products/show.blade.php", "<p>{{ $product->title }}</p>\n<p>{{ $product->old_code }}</p>\n");
    }

    static Map<String, Change> byPath(List<Change> l) {
        Map<String, Change> m = new LinkedHashMap<>();
        for (Change c : l) {
            m.put(c.path, c);
        }
        return m;
    }

    static TableDesigner.Col col(String name, String type) {
        TableDesigner.Col c = new TableDesigner.Col();
        c.name = name;
        c.type = type;
        return c;
    }

    @Test
    void aNewTableWithKeysChoicesAndDefaults() throws Exception {
        app();
        LaravelProfile p = LaravelProfile.of(dir, null);
        TableDesigner.Design d = TableDesigner.blank("Invoice");
        d.cols.clear();
        TableDesigner.Col number = col("number", "string");
        number.length = 20;
        number.unique = true;
        TableDesigner.Col customer = col("customer_id", "foreign");
        customer.references = "customers";
        customer.onDelete = "restrict";
        TableDesigner.Col total = col("total", "decimal");
        total.length = 12;
        total.scale = 3;
        TableDesigner.Col status = col("status", "enum");
        status.options.addAll(List.of("draft", "sent"));
        status.defaultValue = "draft";
        status.index = true;
        TableDesigner.Col due = col("due_on", "date");
        due.nullable = true;
        d.cols.addAll(List.of(number, customer, total, status, due));
        d.softDeletes = true;
        TableDesigner td = new TableDesigner(p, d).at(T);
        assertEquals("", td.problem());
        Map<String, Change> c = byPath(td.generate());
        String mig = c.get("database/migrations/2026_12_28_100000_create_invoices_table.php").after;
        assertTrue(mig.contains("$table->string('number', 20)->unique();"), mig);
        assertTrue(mig.contains("$table->foreignId('customer_id')->constrained('customers')->restrictOnDelete();"), mig);
        assertTrue(mig.contains("$table->decimal('total', 12, 3);"), mig);
        assertTrue(mig.contains("$table->enum('status', ['draft', 'sent'])->default('draft')->index();"), mig);
        assertTrue(mig.contains("$table->date('due_on')->nullable();"), mig);
        assertTrue(mig.contains("$table->timestamps();\n            $table->softDeletes();"), mig);
        assertTrue(c.containsKey("app/Models/Invoice.php"), c.keySet().toString());
        assertTrue(c.get("app/Models/Invoice.php").after.contains("public function customer(): BelongsTo"), c.get("app/Models/Invoice.php").after);
        assertFalse(c.keySet().stream().anyMatch(x -> x.startsWith("app/Http/") || x.startsWith("resources/views/")), "model only: " + c.keySet());

        d.make = "grid";
        Map<String, Change> g = byPath(new TableDesigner(p, d).at(T).generate());
        assertTrue(g.containsKey("app/Http/Controllers/InvoiceGridController.php") && g.containsKey("resources/views/invoices/grid.blade.php"), g.keySet().toString());
        assertTrue(g.get("app/Http/Controllers/InvoiceGridController.php").after.contains("->with(['customer'])"), "the new relation is used");
        d.make = "crud";
        Map<String, Change> cr = byPath(new TableDesigner(p, d).at(T).generate());
        assertTrue(cr.keySet().stream().anyMatch(x -> x.startsWith("app/Http/Controllers/")), cr.keySet().toString());

        TableDesigner.Design bad = TableDesigner.blank("Product");
        assertTrue(new TableDesigner(p, bad).problem().contains("already exists"));
        TableDesigner.Design dup = TableDesigner.blank("Thing");
        dup.cols.add(col("name", "string"));
        assertTrue(new TableDesigner(p, dup).problem().contains("Two columns"));
        TableDesigner.Design fk = TableDesigner.blank("Thing");
        TableDesigner.Col nofk = col("owner_id", "foreign");
        nofk.onDelete = "set null";
        nofk.references = "users";
        fk.cols.add(nofk);
        assertTrue(new TableDesigner(p, fk).problem().contains("nullable"));
    }

    @Test
    void changesToATableThatIsThere() throws Exception {
        app();
        LaravelProfile p = LaravelProfile.of(dir, null);
        TableDesigner.Design d = TableDesigner.of(p, "Product", null);
        assertNotNull(d);
        Map<String, TableDesigner.Col> c = new LinkedHashMap<>();
        d.cols.forEach(x -> c.put(x.name, x));
        assertTrue(c.get("sku").unique && c.get("old_code").index && c.get("old_code").nullable, "read from the migration");
        assertEquals(30, c.get("sku").length);
        assertEquals("0", c.get("stock").defaultValue);
        // rename title -> name, price -> decimal(12, 2), drop old_code, sku no longer unique but indexed, add a foreign key
        c.get("title").name = "name";
        c.get("price").length = 12;
        c.get("old_code").drop = true;
        c.get("sku").unique = false;
        c.get("sku").index = true;
        TableDesigner.Col cust = col("customer_id", "foreign");
        cust.references = "customers";
        cust.nullable = true;
        cust.onDelete = "set null";
        d.cols.add(cust);
        d.softDeletes = true;
        d.wire = false;
        TableDesigner td = new TableDesigner(p, d).at(T);
        Map<String, Change> ch = byPath(td.generate());
        String mig = ch.get("database/migrations/2026_12_28_100000_update_products_table.php").after;
        int drops = mig.indexOf("$table->dropUnique(['sku']);");
        int index = mig.indexOf("$table->dropIndex(['old_code']);");
        int rename = mig.indexOf("$table->renameColumn('title', 'name');");
        int change = mig.indexOf("$table->decimal('price', 12, 2)->change();");
        int dropCol = mig.indexOf("$table->dropColumn(['old_code']);");
        int add = mig.indexOf("$table->foreignId('customer_id')->nullable()->constrained('customers')->nullOnDelete();");
        int newIndex = mig.indexOf("$table->index('sku');");
        int down = mig.indexOf("public function down()");
        assertTrue(drops > 0 && index > 0 && rename > drops && change > rename && dropCol > rename && add > rename && newIndex > add && newIndex < down, mig);
        assertTrue(mig.contains("$table->softDeletes();"), mig);
        String undo = mig.substring(down);
        assertTrue(undo.contains("$table->dropForeign(['customer_id']);") && undo.contains("$table->dropColumn(['customer_id']);"), undo);
        assertTrue(undo.contains("$table->string('old_code')->nullable()->index();"), "the removed column comes back: " + undo);
        assertTrue(undo.contains("$table->decimal('price', 10, 2)->change();"), undo);
        assertTrue(undo.contains("$table->renameColumn('name', 'title');") && undo.contains("$table->unique('sku');") && undo.contains("$table->dropSoftDeletes();"), undo);
        assertTrue(undo.indexOf("renameColumn('name', 'title')") > undo.indexOf("decimal('price', 10, 2)->change()"), "the definition goes back before the name");
        String model = ch.get("app/Models/Product.php").after;
        assertTrue(model.contains("'name',") && !model.contains("'title'") && !model.contains("'old_code'") && model.contains("'customer_id'"), model);
        assertTrue(td.notes.stream().anyMatch(n -> n.startsWith("title is renamed to name") && n.contains("resources/views/products/show.blade.php:1")), td.notes.toString());
        assertTrue(td.notes.stream().anyMatch(n -> n.startsWith("old_code is removed") && n.contains("show.blade.php:2")), td.notes.toString());
        assertTrue(td.notes.stream().anyMatch(n -> n.contains("deletes its data")), td.notes.toString());

        // wired: the new column also goes to the forms and validation (FieldAdder), in its own migration
        TableDesigner.Design w = TableDesigner.of(p, "Product", null);
        TableDesigner.Col color = col("color", "string");
        color.nullable = true;
        w.cols.add(color);
        Map<String, Change> wc = byPath(new TableDesigner(p, w).at(T).generate());
        assertFalse(wc.containsKey("database/migrations/2026_12_28_100000_update_products_table.php"), "only an added column: no update migration " + wc.keySet());
        assertTrue(wc.keySet().stream().anyMatch(x -> x.startsWith("database/migrations/") && x.contains("color")), wc.keySet().toString());
        assertTrue(wc.get("app/Models/Product.php").after.contains("'color'"), wc.get("app/Models/Product.php").after);

        TableDesigner.Design same = TableDesigner.of(p, "Product", null);
        TableDesigner nothing = new TableDesigner(p, same).at(T);
        assertTrue(nothing.generate().isEmpty());
        assertTrue(nothing.notes.stream().anyMatch(n -> n.startsWith("Nothing changed")));
    }

    @Test
    void columnsInTheModelArraysFollow() {
        String php = "protected $fillable = [\n        'a',\n        'old',\n        'b',\n    ];\n    protected $casts = ['old' => 'date', 'b' => 'int'];";
        assertEquals("protected $fillable = [\n        'a',\n        'b',\n    ];\n    protected $casts = ['b' => 'int'];", TableDesigner.inArrays(php, "old", null));
        assertTrue(TableDesigner.inArrays(php, "old", "new").contains("'new' => 'date'"));
    }
}
