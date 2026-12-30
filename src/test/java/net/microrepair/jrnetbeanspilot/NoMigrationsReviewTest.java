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
package net.microrepair.jrnetbeanspilot;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

/** 0.19.0: the review turns new migrations into SQL scripts (live: needs JRPILOT_NOMIG_ROOT, a Laravel app). */
class NoMigrationsReviewTest {

    @Test
    void migrationsBecomeScriptsBeforeTheReview() {
        String rootEnv = System.getenv("JRPILOT_NOMIG_ROOT");
        assumeTrue(rootEnv != null && !rootEnv.isBlank(), "set JRPILOT_NOMIG_ROOT");
        Path root = Path.of(rootEnv);
        List<AgentChanges.Item> items = new ArrayList<>();
        AgentChanges.Item model = new AgentChanges.Item("app/Models/Thing.php", "<?php\n", "php", false);
        model.selected = true;
        AgentChanges.Item mig = new AgentChanges.Item("database/migrations/2026_12_30_010203_create_things_table.php",
                "<?php\nuse Illuminate\\Database\\Migrations\\Migration;\nuse Illuminate\\Database\\Schema\\Blueprint;\n"
                + "use Illuminate\\Support\\Facades\\Schema;\nreturn new class extends Migration {\n"
                + "    public function up(): void { Schema::create('things', function (Blueprint $t) { $t->id(); $t->string('name'); }); }\n"
                + "    public function down(): void { Schema::dropIfExists('things'); }\n};\n", "php", false);
        mig.selected = true;
        mig.note = "The things table (run php artisan migrate)";
        AgentChanges.Item broken = new AgentChanges.Item("database/migrations/2026_12_30_010204_broken.php", "<?php\nreturn 5;\n", "php", false);
        broken.selected = true;
        items.add(model);
        items.add(mig);
        items.add(broken);

        assertTrue(AgentTopComponent.newMigration(root, mig));
        assertFalse(AgentTopComponent.newMigration(root, model));
        List<String> problems = AgentTopComponent.toSqlScripts(root, items, "php");

        assertEquals("app/Models/Thing.php", items.get(0).path);
        AgentChanges.Item sql = items.get(1);
        assertEquals("database/sql/2026_12_30_010203_create_things_table.sql", sql.path);
        assertTrue(sql.selected);
        assertTrue(sql.newContent.contains("create table if not exists \"things\""), sql.newContent);
        assertTrue(sql.note.startsWith("The things table (SQL script in database/sql/, run it yourself) - SQL script in place of"), sql.note);
        // a migration that cannot be translated stays, unticked, with the reason
        assertEquals("database/migrations/2026_12_30_010204_broken.php", items.get(2).path);
        assertFalse(items.get(2).selected);
        assertTrue(items.get(2).note.startsWith("NOT turned into SQL"), items.get(2).note);
        assertEquals(1, problems.size());
    }
}
