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

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * 0.16.0: the table designer on a REAL Laravel application (files written as Apply writes them), in two steps the
 * script around it runs migrate between: -Djrpilot.e2e.app=&lt;app&gt; -Djrpilot.e2e.step=create|alter.
 */
class TableDesignerLiveTest {

    @Test
    void designATableInARealApp() throws Exception {
        String app = System.getProperty("jrpilot.e2e.app", "");
        String step = System.getProperty("jrpilot.e2e.step", "");
        Assumptions.assumeTrue(!app.isEmpty() && !step.isEmpty(), "live test: set -Djrpilot.e2e.app and -Djrpilot.e2e.step");
        Path root = Path.of(app);
        LaravelProfile p = LaravelProfile.of(root, null);
        TableDesigner.Design d;
        if (step.equals("create")) {
            d = TableDesigner.blank("Product");
            d.cols.clear();
            TableDesigner.Col sku = TableDesignerTest.col("sku", "string");
            sku.length = 30;
            sku.unique = true;
            TableDesigner.Col price = TableDesignerTest.col("price", "decimal");
            TableDesigner.Col stock = TableDesignerTest.col("stock", "integer");
            stock.defaultValue = "0";
            TableDesigner.Col old = TableDesignerTest.col("old_code", "string");
            old.nullable = true;
            old.index = true;
            TableDesigner.Col kind = TableDesignerTest.col("kind", "enum");
            kind.options.addAll(List.of("simple", "kit"));
            kind.defaultValue = "simple";
            d.cols.addAll(List.of(sku, TableDesignerTest.col("title", "string"), price, stock, old, kind));
            d.make = "grid";
        } else {
            d = TableDesigner.of(p, "Product", null);
            for (TableDesigner.Col c : d.cols) {
                System.out.println("READ " + c.name + " " + c.type + " len=" + c.length + " null=" + c.nullable + " def=" + c.defaultValue
                        + " unique=" + c.unique + " index=" + c.index + " options=" + c.options);
                switch (c.name) {
                    case "title": c.name = "name"; break;
                    case "price": c.length = 12; c.scale = 3; break;
                    case "old_code": c.drop = true; break;
                    case "sku": c.unique = false; c.index = true; break;
                    default:
                }
            }
            TableDesigner.Col cust = TableDesignerTest.col("customer_id", "foreign");
            cust.references = "customers";
            cust.nullable = true;
            cust.onDelete = "set null";
            d.cols.add(cust);
            d.softDeletes = true;
            d.wire = Boolean.getBoolean("jrpilot.e2e.wire");
        }
        TableDesigner td = new TableDesigner(p, d);
        System.out.println("PROBLEM [" + td.problem() + "]");
        for (Change c : td.generate()) {
            Path f = root.resolve(c.path);
            Files.createDirectories(f.getParent());
            Files.writeString(f, c.after, StandardCharsets.UTF_8);
            System.out.println((c.create ? "CREATE " : "EDIT   ") + c.path);
        }
        td.notes.forEach(n -> System.out.println("NOTE " + n));
    }
}
