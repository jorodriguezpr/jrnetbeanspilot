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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.Json;
import net.microrepair.jrnetbeanspilot.laravel.CommandRunner;
import org.junit.jupiter.api.Test;

/**
 * 0.19.0: the no migrations mode against a real Laravel app and database (skipped unless JRPILOT_NOMIG_ROOT names a
 * Laravel app; JRPILOT_NOMIG_SQLSRV names a SQL Server connection of that app for the SQL Server part).
 */
class NoMigrationsLiveTest {

    static final String ROOT = System.getenv("JRPILOT_NOMIG_ROOT");
    static final String SQLSRV = System.getenv("JRPILOT_NOMIG_SQLSRV");

    static final String MIGRATION = "<?php\n"
            + "use Illuminate\\Database\\Migrations\\Migration;\nuse Illuminate\\Database\\Schema\\Blueprint;\n"
            + "use Illuminate\\Support\\Facades\\Schema;\n"
            + "return new class extends Migration {\n"
            + "    %CONNECTION%\n"
            + "    public function up(): void\n    {\n"
            + "        Schema::create('e2e_customers', function (Blueprint $table) {\n"
            + "            $table->id();\n            $table->string('name', 100);\n            $table->timestamps();\n        });\n"
            + "        Schema::create('e2e_orders', function (Blueprint $table) {\n"
            + "            $table->id();\n            $table->string('code', 20)->unique();\n"
            + "            $table->decimal('total', 10, 2)->default(0);\n            $table->enum('status', ['new', 'paid'])->default('new');\n"
            + "            $table->foreignId('customer_id')->nullable()->constrained('e2e_customers')->nullOnDelete();\n"
            + "            $table->json('meta')->nullable();\n            $table->timestamps();\n            $table->softDeletes();\n"
            + "            $table->index('status');\n        });\n"
            + "        Schema::table('e2e_existing', function (Blueprint $table) {\n"
            + "            $table->string('phone', 20)->nullable();\n            $table->integer('points')->default(0);\n"
            + "            $table->renameColumn('old', 'renamed');\n            $table->dropColumn('fax');\n        });\n"
            + "    }\n"
            + "    public function down(): void\n    {\n        Schema::dropIfExists('e2e_orders');\n        Schema::dropIfExists('e2e_customers');\n    }\n"
            + "};\n";

    @Test
    void sqlServer() throws IOException {
        assumeTrue(ROOT != null && !ROOT.isBlank() && SQLSRV != null && !SQLSRV.isBlank(), "set JRPILOT_NOMIG_ROOT and JRPILOT_NOMIG_SQLSRV");
        Path root = Path.of(ROOT);
        String c = SQLSRV;
        // an existing table with data, made by hand (the user's database)
        run(root, c, List.of("IF OBJECT_ID(N'e2e_orders') IS NOT NULL DROP TABLE e2e_orders",
                "IF OBJECT_ID(N'e2e_customers') IS NOT NULL DROP TABLE e2e_customers",
                "IF OBJECT_ID(N'e2e_existing') IS NOT NULL DROP TABLE e2e_existing",
                "create table e2e_existing (id int primary key, name nvarchar(50), fax nvarchar(20), old nvarchar(20))",
                "insert into e2e_existing values (1, N'kept', N'555', N'x')"));
        check(root, c, false);
    }

    @Test
    void sqlite() throws IOException {
        assumeTrue(ROOT != null && !ROOT.isBlank(), "set JRPILOT_NOMIG_ROOT");
        Path root = Path.of(ROOT);
        run(root, "", List.of("drop table if exists e2e_orders", "drop table if exists e2e_customers", "drop table if exists e2e_existing",
                "create table e2e_existing (id integer primary key, name varchar(50), fax varchar(20), old varchar(20))",
                "insert into e2e_existing values (1, 'kept', '555', 'x')"));
        check(root, "", true);
    }

    @Test
    void protectBlocksTheCommands() throws IOException {
        assumeTrue(ROOT != null && !ROOT.isBlank(), "set JRPILOT_NOMIG_ROOT");
        Path root = Path.of(ROOT);
        Path provider = root.resolve(DbProtect.PROVIDER);
        Path env = root.resolve(".env");
        String providerBefore = Files.readString(provider);
        String envBefore = Files.readString(env);
        try {
            Change c = DbProtect.change(root, true);
            Files.writeString(provider, c.after);
            Files.writeString(env, NoMigrations.withEnv(envBefore, true));
            int tables = tableCount(root);
            assertTrue(tables > 0);
            for (String cmd : List.of("migrate:fresh --force", "db:wipe --force", "migrate:rollback --force", "migrate --force")) {
                CommandRunner.Result r = new CommandRunner().run("php artisan " + cmd + " --no-interaction", root, 60, null);
                String out = r.output.toString();
                assertTrue(r.exit != 0, cmd + " must fail: " + out);
                assertTrue(out.contains("Blocked by the database protection"), cmd + ": " + out);
            }
            assertEquals(tables, tableCount(root), "no table was dropped");
            CommandRunner.Result status = new CommandRunner().run("php artisan migrate:status --no-interaction", root, 60, null);
            assertFalse(status.output.toString().contains("Blocked"), "migrate:status only reads: " + status.output);
            // without the no migrations mode, plain migrate is allowed again (the destructive ones stay blocked)
            Files.writeString(env, envBefore);
            CommandRunner.Result fresh = new CommandRunner().run("php artisan migrate:fresh --force --no-interaction", root, 60, null);
            assertTrue(fresh.output.toString().contains("Blocked by the database protection"));
            // removing it restores the file exactly
            assertEquals(providerBefore, DbProtect.remove(c.after));
        } finally {
            Files.writeString(provider, providerBefore);
            Files.writeString(env, envBefore);
        }
    }

    private static int tableCount(Path root) throws IOException {
        CommandRunner.Result r = new CommandRunner().run("php artisan tinker --execute=\"echo '@@N@@'.count(Illuminate\\Support\\Facades\\Schema::getTableListing());\"",
                root, 60, null);
        String out = r.output.toString();
        int at = out.lastIndexOf("@@N@@");
        assertTrue(at >= 0, out);
        return Integer.parseInt(out.substring(at + 5).strip().replaceAll("\\D.*", ""));
    }

    private void check(Path root, String connection, boolean sqlite) throws IOException {
        String migration = MIGRATION.replace("%CONNECTION%", connection.isEmpty() ? "" : "protected $connection = '" + connection + "';");
        NoMigrations.Translation t = NoMigrations.translate(root, "php", migration, new CommandRunner(), 120);
        assertEquals(sqlite ? "sqlite" : "sqlsrv", t.driver);
        if (!connection.isEmpty()) {
            assertEquals(connection, t.connection);
        }
        String script = NoMigrations.script("database/migrations/2026_12_30_000000_e2e.php", t);
        Files.writeString(root.resolve("storage/e2e_" + (sqlite ? "sqlite" : "sqlsrv") + ".sql"), script, StandardCharsets.UTF_8);
        assertTrue(script.contains("DESTRUCTIVE, NOT RUN"), script);
        List<String> batches = SqlGuard.batches(script);
        assertTrue(SqlGuard.destructiveBatches(batches).isEmpty(), "nothing destructive is run");

        // pretend made nothing
        Map<String, Object> s0 = state(root, connection);
        assertEquals(Boolean.FALSE, s0.get("orders"));

        for (int round = 1; round <= 2; round++) {
            SqlRunner.Outcome o = SqlRunner.run(root, "php", connection, batches, new CommandRunner(), 120);
            assertTrue(o.ok, "round " + round + ": " + o.error);
            assertEquals(batches.size(), o.run + o.skipped);
            if (round == 1) {
                assertEquals(0, o.skipped, "nothing exists yet");
            }
        }
        Map<String, Object> s = state(root, connection);
        assertEquals(Boolean.TRUE, s.get("customers"));
        assertEquals(Boolean.TRUE, s.get("orders"));
        assertEquals(Boolean.TRUE, s.get("phone"));
        assertEquals(Boolean.TRUE, s.get("points"));
        assertEquals(Boolean.TRUE, s.get("fax"), "dropColumn was not run");
        assertEquals(Boolean.TRUE, s.get("old"), "renameColumn was not run");
        assertEquals(Boolean.FALSE, s.get("renamed"));
        assertEquals("kept", s.get("row"), "the data is still there");
        assertEquals(Boolean.FALSE, s.get("migrations"), "no migrations table was made");

        // a failing script is rolled back completely
        SqlRunner.Outcome bad = SqlRunner.run(root, "php", connection, List.of("create table e2e_rollback (a int)",
                "select * from e2e_no_such_table"), new CommandRunner(), 60);
        assertFalse(bad.ok);
        assertEquals(2, bad.failed);
        assertEquals(Boolean.FALSE, state(root, connection).get("rollback"), "rolled back");

        // clean up the test tables
        run(root, connection, sqlite ? List.of("drop table if exists e2e_orders", "drop table if exists e2e_customers",
                "drop table if exists e2e_existing") : List.of("drop table e2e_orders", "drop table e2e_customers", "drop table e2e_existing"));
    }

    private static void run(Path root, String connection, List<String> batches) throws IOException {
        SqlRunner.Outcome o = SqlRunner.run(root, "php", connection, batches, new CommandRunner(), 120);
        assertTrue(o.ok, o.error);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> state(Path root, String connection) throws IOException {
        Path php = Files.createTempFile("jrpilot-e2e-", ".php");
        try {
            Files.writeString(php, "<?php\nchdir($argv[1]);\nrequire 'vendor/autoload.php';\n$app = require 'bootstrap/app.php';\n"
                    + "$app->make(Illuminate\\Contracts\\Console\\Kernel::class)->bootstrap();\n"
                    + "$c = $argv[2] !== '' ? $argv[2] : null;\n$s = Illuminate\\Support\\Facades\\Schema::connection($c);\n"
                    + "$db = Illuminate\\Support\\Facades\\DB::connection($c);\n"
                    + "$row = $s->hasTable('e2e_existing') ? $db->table('e2e_existing')->where('id', 1)->value('name') : null;\n"
                    + "echo \"\\n@@E2E@@\\n\" . json_encode(['customers' => $s->hasTable('e2e_customers'), 'orders' => $s->hasTable('e2e_orders'),"
                    + " 'phone' => $s->hasColumn('e2e_existing', 'phone'), 'points' => $s->hasColumn('e2e_existing', 'points'),"
                    + " 'fax' => $s->hasColumn('e2e_existing', 'fax'), 'old' => $s->hasColumn('e2e_existing', 'old'),"
                    + " 'renamed' => $s->hasColumn('e2e_existing', 'renamed'), 'row' => $row,"
                    + " 'migrations' => $s->hasTable('migrations') && $c !== null, 'rollback' => $s->hasTable('e2e_rollback')]) . \"\\n\";\n");
            CommandRunner.Result r = new CommandRunner().run("php " + DbSchema.quoteArg(php.toString()) + " " + DbSchema.quoteArg(root.toString())
                    + " " + DbSchema.quoteArg(connection), root, 60, null);
            String out = r.output.toString();
            int at = out.lastIndexOf("@@E2E@@");
            assertTrue(at >= 0, out);
            return (Map<String, Object>) Json.parse(out.substring(at + 7).strip());
        } finally {
            Files.deleteIfExists(php);
        }
    }
}
