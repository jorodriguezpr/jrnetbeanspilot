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
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.19.0: no migrations mode (SQL scripts), the safety of the scripts, the Run splitting and the database protection. */
class NoMigrationsTest {

    // statements exactly as Laravel 12's SQL Server grammar printed them in pretend mode
    static final String CREATE = "create table \"jr_orders\" (\"id\" bigint not null identity primary key, \"name\" nvarchar(100) not null, "
            + "\"total\" decimal(10, 2) not null default '0', \"created_at\" datetime null)";
    static final String FK = "alter table \"jr_orders\" add constraint \"jr_orders_user_id_foreign\" foreign key (\"user_id\") "
            + "references \"users\" (\"id\") on delete set null";
    static final String INDEX = "create index \"jr_orders_name_index\" on \"jr_orders\" (\"name\")";
    static final String UNIQUE = "create unique index \"jr_orders_name_user_id_unique\" on \"jr_orders\" (\"name\", \"user_id\")";
    static final String ADD = "alter table \"jr_customers\" add \"phone\" nvarchar(20) null";
    static final String RENAME = "sp_rename N'\"jr_customers\".\"old\"', \"new\", N'COLUMN'";
    static final String DROP_DEFAULT = "DECLARE @sql NVARCHAR(MAX) = '';SELECT @sql += 'ALTER TABLE \"jr_customers\" DROP CONSTRAINT ' + "
            + "OBJECT_NAME([default_object_id]) + ';' FROM sys.columns WHERE [object_id] = OBJECT_ID(N'\"jr_customers\"') AND [name] in "
            + "('city') AND [default_object_id] <> 0;EXEC(@sql)";
    static final String ALTER_COLUMN = "alter table \"jr_customers\" alter column \"city\" nvarchar(50) null";
    static final String DROP_COLUMN = DROP_DEFAULT.replace("'city'", "'fax'") + ";alter table \"jr_customers\" drop column \"fax\"";
    static final String DROP_FK = "alter table \"jr_customers\" drop constraint \"jr_customers_region_id_foreign\"";
    static final String DROP_INDEX = "drop index \"jr_customers_zip_index\" on \"jr_customers\"";
    static final String DROP_TABLE = "if object_id(N'\"jr_tmp\"', 'U') is not null drop table \"jr_tmp\"";

    @Test
    void destructiveStatementsAreFound() {
        for (String s : List.of(CREATE, FK, INDEX, UNIQUE, ADD)) {
            assertFalse(SqlGuard.destructive(s), s);
        }
        for (String s : List.of(RENAME, DROP_DEFAULT, ALTER_COLUMN, DROP_COLUMN, DROP_FK, DROP_INDEX, DROP_TABLE)) {
            assertTrue(SqlGuard.destructive(s), s);
        }
        // a quoted name with a keyword in it is not a statement
        assertFalse(SqlGuard.destructive("alter table \"t\" add \"drop_date\" datetime null"));
        assertFalse(SqlGuard.destructive("create table `rename_log` (`id` bigint)"));
        // MySQL, PostgreSQL, SQLite
        assertTrue(SqlGuard.destructive("alter table `t` change `a` `b` varchar(255) null"));
        assertTrue(SqlGuard.destructive("alter table `t` modify `a` varchar(100) null"));
        assertTrue(SqlGuard.destructive("alter table \"t\" alter column \"a\" type varchar(100)"));
        assertTrue(SqlGuard.destructive("truncate table \"t\""));
        assertTrue(SqlGuard.destructive("delete from \"t\" where 1 = 1"));
        assertTrue(SqlGuard.destructive("update \"t\" set \"a\" = 1"));
        assertFalse(SqlGuard.destructive("alter table `t` add constraint `fk` foreign key (`a`) references `u` (`id`) on update cascade"));
    }

    @Test
    void sqlServerStatementsGetAnExistenceCheck() {
        List<SqlGuard.Part> p = SqlGuard.parts(List.of(CREATE, FK, INDEX, UNIQUE, ADD), "sqlsrv");
        assertEquals("IF OBJECT_ID(N'\"jr_orders\"', N'U') IS NULL\nBEGIN\n    " + CREATE + "\nEND\nGO", p.get(0).text);
        assertEquals("IF OBJECT_ID(N'\"jr_orders_user_id_foreign\"') IS NULL\n    " + FK + "\nGO", p.get(1).text);
        assertEquals("IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'jr_orders_name_index' AND object_id = "
                + "OBJECT_ID(N'\"jr_orders\"'))\n    " + INDEX + "\nGO", p.get(2).text);
        assertTrue(p.get(3).text.startsWith("IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE name = N'jr_orders_name_user_id_unique'"));
        assertEquals("IF COL_LENGTH(N'\"jr_customers\"', N'phone') IS NULL\n    alter table \"jr_customers\" add \"phone\" "
                + "nvarchar(20) null\nGO", p.get(4).text);
        assertTrue(p.stream().noneMatch(x -> x.destructive));
    }

    @Test
    void severalColumnsInOneAddAreCheckedOneByOne() {
        String add = "alter table [t] add [a] decimal(8, 2) not null default '0', [b] nvarchar(255) null";
        String text = SqlGuard.parts(List.of(add), "sqlsrv").get(0).text;
        assertTrue(text.contains("IF COL_LENGTH(N'[t]', N'a') IS NULL\n    alter table [t] add [a] decimal(8, 2) not null default '0'\nGO"), text);
        assertTrue(text.contains("IF COL_LENGTH(N'[t]', N'b') IS NULL\n    alter table [t] add [b] nvarchar(255) null\nGO"), text);
        assertEquals(List.of("a int", " b varchar(10)"), SqlGuard.columns("a int, b varchar(10)"));
        assertEquals(1, SqlGuard.columns("x enum('a,b','c') null").size());
    }

    @Test
    void destructiveStatementsAreCommentedOut() {
        List<SqlGuard.Part> p = SqlGuard.parts(List.of(ADD, DROP_DEFAULT, ALTER_COLUMN, RENAME, DROP_TABLE), "sqlsrv");
        assertFalse(p.get(0).destructive);
        for (int i = 1; i < p.size(); i++) {
            SqlGuard.Part x = p.get(i);
            assertTrue(x.destructive);
            assertTrue(x.text.startsWith("-- DESTRUCTIVE, NOT RUN"));
            for (String line : x.text.split("\n")) {
                assertTrue(line.startsWith("--"), line);
            }
        }
        // nothing destructive survives the Run splitting
        String script = SqlGuard.body(p);
        List<String> batches = SqlGuard.batches(script);
        assertEquals(1, batches.size());
        assertTrue(SqlGuard.destructiveBatches(batches).isEmpty());
    }

    @Test
    void sqliteTableRebuildIsKeptTogether() {
        List<String> st = List.of("create table \"__temp__t\" (\"a\" varchar null)",
                "insert into \"__temp__t\" (\"a\") select \"a\" from \"t\"", "drop table \"t\"",
                "alter table \"__temp__t\" rename to \"t\"");
        assertTrue(SqlGuard.parts(st, "sqlite").stream().allMatch(x -> x.destructive));
    }

    @Test
    void otherDatabasesUseIfNotExists() {
        assertEquals("create table if not exists \"t\" (\"id\" integer);",
                SqlGuard.parts(List.of("create table \"t\" (\"id\" integer)"), "pgsql").get(0).text);
        assertEquals("alter table \"t\" add column if not exists \"a\" varchar(255) null, add column if not exists \"b\" integer;",
                SqlGuard.parts(List.of("alter table \"t\" add column \"a\" varchar(255) null, add column \"b\" integer"), "pgsql").get(0).text);
        assertEquals("create unique index if not exists \"u\" on \"t\" (\"a\");",
                SqlGuard.parts(List.of("create unique index \"u\" on \"t\" (\"a\")"), "sqlite").get(0).text);
        assertEquals("create table if not exists `t` (`id` bigint) default character set utf8mb4;",
                SqlGuard.parts(List.of("create table `t` (`id` bigint) default character set utf8mb4"), "mysql").get(0).text);
        String my = SqlGuard.parts(List.of("alter table `t` add `a` int null, add `b` varchar(10) null"), "mysql").get(0).text;
        assertTrue(my.startsWith("-- jrpilot:skip-if column t a\n"), my);
        assertTrue(my.contains("alter table `t` add `a` int null;"), my);
        assertTrue(my.contains("-- jrpilot:skip-if column t b\n"), my);
        assertTrue(my.contains("alter table `t` add `b` varchar(10) null;"), my);
        assertTrue(SqlGuard.parts(List.of("alter table `t` add index `t_a_index`(`a`)"), "mysql").get(0).text
                .startsWith("-- jrpilot:skip-if index t t_a_index\n"));
        assertTrue(SqlGuard.parts(List.of("alter table `t` add constraint `t_u_foreign` foreign key (`u`) references `users` (`id`)"),
                "mysql").get(0).text.startsWith("-- jrpilot:skip-if foreign t t_u_foreign\n"));
        String lite = SqlGuard.parts(List.of("alter table \"t\" add column \"phone\" varchar"), "sqlite").get(0).text;
        assertTrue(lite.startsWith("-- jrpilot:skip-if column t phone\n"), lite);
        assertTrue(lite.endsWith("alter table \"t\" add column \"phone\" varchar;"), lite);
        assertTrue(SqlGuard.parts(List.of("alter table \"t\" add constraint \"t_u_foreign\" foreign key (\"u\") references \"users\" (\"id\")"),
                "pgsql").get(0).text.startsWith("-- jrpilot:skip-if foreign t t_u_foreign\n"));
        // the Run button reads them back from the batch
        List<String> b = SqlGuard.batches(lite + "\n");
        assertEquals(1, b.size());
        List<String[]> checks = SqlGuard.skipIfs(b.get(0));
        assertEquals(1, checks.size());
        assertEquals(List.of("column", "t", "phone"), List.of(checks.get(0)));
    }

    @Test
    void batchesSplitOnGoOrSemicolons() {
        String go = "-- header\nIF 1 = 1\n    select 1\nGO\n\n-- only a comment\n-- GO\nselect 2\ngo\n";
        assertEquals(List.of("-- header\nIF 1 = 1\n    select 1", "-- only a comment\n-- GO\nselect 2"), SqlGuard.batches(go));
        String semi = "-- x\ncreate table if not exists \"t\" (\"a\" int);\n\n-- y\ncreate index if not exists \"i\" on \"t\" (\"a\");\n";
        assertEquals(2, SqlGuard.batches(semi).size());
        assertTrue(SqlGuard.batches("-- nothing\n-- here\n").isEmpty());
        // the user removed the comment marks of a destructive statement: the Run dialog warns
        assertEquals(1, SqlGuard.destructiveBatches(SqlGuard.batches("alter table [t] drop column [a]\nGO\n")).size());
    }

    @Test
    void theEnvSwitch(@TempDir Path dir) throws IOException {
        assertFalse(NoMigrations.enabled(dir));
        Files.writeString(dir.resolve(".env"), "APP_NAME=x\r\nDB_CONNECTION=sqlsrv\r\n");
        Change on = NoMigrations.envChange(dir, true);
        assertTrue(on.after.endsWith("\r\nDB_NO_MIGRATIONS=true\r\n"), on.after);
        assertTrue(on.after.startsWith("APP_NAME=x\r\nDB_CONNECTION=sqlsrv\r\n"));
        Files.writeString(dir.resolve(".env"), on.after);
        assertTrue(NoMigrations.enabled(dir));
        assertNull(NoMigrations.envChange(dir, true));
        Change off = NoMigrations.envChange(dir, false);
        assertTrue(off.after.contains("DB_NO_MIGRATIONS=false"));
        assertFalse(off.after.contains("DB_NO_MIGRATIONS=true"));
        assertTrue(NoMigrations.truthy("\"yes\"".replace("\"", "")));
        assertEquals("on", NoMigrations.envValue("DB_NO_MIGRATIONS = \"on\" # comment", "DB_NO_MIGRATIONS"));
        assertEquals("A=1\n", NoMigrations.withEnv("A=1\n", false));
    }

    @Test
    void pathsNotesAndHeader() throws IOException {
        assertTrue(NoMigrations.isMigration("database/migrations/2026_01_02_030405_create_orders_table.php"));
        assertFalse(NoMigrations.isMigration("database/seeders/X.php"));
        assertEquals("database/sql/2026_01_02_030405_create_orders_table.sql",
                NoMigrations.scriptPath("database/migrations/2026_01_02_030405_create_orders_table.php"));
        assertEquals("The orders table (SQL script in database/sql/, run it yourself)",
                NoMigrations.note("The orders table (run php artisan migrate)"));
        assertEquals("Run its SQL script (database/sql/) in your SQL tool or with the Run button to make the orders table.",
                NoMigrations.note("Run php artisan migrate to make the orders table."));
        assertEquals("After applying: run its SQL script (database/sql/) in your SQL tool or with the Run button.",
                NoMigrations.note("After applying: run php artisan migrate in a terminal."));
        assertEquals("php artisan migrate:rollback undoes it", NoMigrations.note("php artisan migrate:rollback undoes it"));
        assertEquals("Nothing here", NoMigrations.note("Nothing here"));

        NoMigrations.Translation t = new NoMigrations.Translation("sqlsrv", "sqlsrv", "laravel_db_dev", List.of(CREATE, ADD, ALTER_COLUMN));
        String script = NoMigrations.script("database/migrations/2026_01_02_030405_create_orders_table.php", t);
        assertTrue(script.startsWith("-- SQL script made by JR NetBeans Pilot from the migration 2026_01_02_030405_create_orders_table.php"));
        assertTrue(script.contains("-- Connection: sqlsrv (sqlsrv, database laravel_db_dev)"));
        assertTrue(script.contains("-- 1 statement that drop, rename or change existing things are written as comments and are NOT run."));
        assertEquals("sqlsrv", NoMigrations.connectionOf(script));
        assertTrue(script.contains("\nSET QUOTED_IDENTIFIER ON;\nGO\n"));
        assertEquals(3, SqlGuard.batches(script).size());

        assertThrows(IOException.class, () -> NoMigrations.parse("\n@@JRMIGSQL@@\n{\"error\":\"Class not found\"}\n"));
        assertThrows(IOException.class, () -> NoMigrations.parse("PHP Fatal error"));
        NoMigrations.Translation p = NoMigrations.parse("noise\n@@JRMIGSQL@@\n{\"driver\":\"sqlite\",\"connection\":\"sqlite\","
                + "\"database\":\"x\",\"statements\":[\"create table a (b int)\"]}\n");
        assertEquals("sqlite", p.driver);
        assertEquals(List.of("create table a (b int)"), p.statements);
    }

    static final String PROVIDER = "<?php\n\nnamespace App\\Providers;\n\nuse Illuminate\\Support\\ServiceProvider;\n\n"
            + "class AppServiceProvider extends ServiceProvider\n{\n    public function register(): void\n    {\n        //\n    }\n\n"
            + "    public function boot(): void\n    {\n        //\n    }\n}\n";

    @Test
    void protectAddsAndRemovesItsBlock() throws IOException {
        String added = DbProtect.add(PROVIDER, true);
        assertTrue(DbProtect.installed(added));
        assertTrue(added.contains("    public function boot(): void\n    {\n        // JR NetBeans Pilot: protect the database"));
        assertTrue(added.contains("\\Illuminate\\Support\\Facades\\DB::prohibitDestructiveCommands();"));
        assertTrue(added.contains("'migrate:fresh', 'migrate:refresh', 'migrate:reset', 'migrate:rollback', 'db:wipe'"));
        assertTrue(added.contains("in_array($event->command, ['migrate', 'migrate:install'], true)"));
        assertEquals(added, DbProtect.add(added, true));
        assertEquals(PROVIDER, DbProtect.remove(added));
        assertFalse(DbProtect.add(PROVIDER, false).contains("prohibitDestructiveCommands"));

        String noBoot = PROVIDER.replace("\n    public function boot(): void\n    {\n        //\n    }\n", "");
        String withBoot = DbProtect.add(noBoot, true);
        assertTrue(withBoot.contains("    public function boot(): void\n    {\n        // JR NetBeans Pilot"));
        assertTrue(withBoot.strip().endsWith("}"));

        String crlf = PROVIDER.replace("\n", "\r\n");
        String addedCrlf = DbProtect.add(crlf, true);
        assertFalse(addedCrlf.replace("\r\n", "").contains("\n"));
        assertEquals(crlf, DbProtect.remove(addedCrlf));
    }
}
