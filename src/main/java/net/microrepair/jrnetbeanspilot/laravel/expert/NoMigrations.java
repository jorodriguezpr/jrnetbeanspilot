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

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.microrepair.jrnetbeanspilot.Json;
import net.microrepair.jrnetbeanspilot.laravel.CommandRunner;

/**
 * 0.19.0: the "no migrations" mode of a project. When the project's .env has {@code DB_NO_MIGRATIONS=true}, the tools
 * write a SQL script in database/sql/ in place of each migration they make: the same SQL Laravel would run (read with
 * Laravel's own "pretend" mode, which runs nothing), made safe with {@link SqlGuard}. The user runs the script in
 * their own SQL tool, or with the Run button (always after a confirmation).
 */
public final class NoMigrations {

    public static final String ENV_KEY = "DB_NO_MIGRATIONS";
    public static final String DIR = "database/sql/";
    static final String MARK = "@@JRMIGSQL@@";

    /** What Laravel's pretend mode gave for one migration. */
    public static final class Translation {
        public final String driver;
        public final String connection;
        public final String database;
        public final List<String> statements;

        public Translation(String driver, String connection, String database, List<String> statements) {
            this.driver = driver == null ? "" : driver;
            this.connection = connection == null ? "" : connection;
            this.database = database == null ? "" : database;
            this.statements = statements;
        }
    }

    private NoMigrations() {
    }

    // ------------------------------------------------------------------ the switch

    /** True when the project's .env says DB_NO_MIGRATIONS=true (or 1, yes, on). */
    public static boolean enabled(Path root) {
        if (root == null) {
            return false;
        }
        Path env = root.resolve(".env");
        if (!Files.isRegularFile(env)) {
            return false;
        }
        try {
            return truthy(envValue(Files.readString(env, StandardCharsets.UTF_8), ENV_KEY));
        } catch (IOException | java.io.UncheckedIOException ex) {
            return false;
        }
    }

    static boolean truthy(String v) {
        String s = v == null ? "" : v.strip().toLowerCase(Locale.ROOT);
        return s.equals("true") || s.equals("1") || s.equals("yes") || s.equals("on") || s.equals("(true)");
    }

    static String envValue(String env, String name) {
        Matcher m = Pattern.compile("(?m)^\\s*" + Pattern.quote(name) + "[ \\t]*=[ \\t]*([^\\r\\n#]*)").matcher(env);
        String v = "";
        while (m.find()) {
            v = m.group(1).strip().replaceAll("^[\"']|[\"']$", "");
        }
        return v;
    }

    /** The .env change that turns the mode on or off (null when it is already like that). */
    public static Change envChange(Path root, boolean on) throws IOException {
        Path env = root.resolve(".env");
        String before = Files.isRegularFile(env) ? Files.readString(env, StandardCharsets.UTF_8) : "";
        String after = withEnv(before, on);
        if (after.equals(before)) {
            return null;
        }
        String why = on ? "No migrations mode ON: the tools write SQL scripts in database/sql/ instead of migrations"
                : "No migrations mode OFF: the tools write migrations again";
        return before.isEmpty() ? Change.create(".env", after, why) : Change.edit(".env", before, after, why);
    }

    static String withEnv(String env, boolean on) {
        String nl = env.contains("\r\n") ? "\r\n" : "\n";
        String line = ENV_KEY + "=" + (on ? "true" : "false");
        Pattern p = Pattern.compile("(?m)^[ \\t]*" + ENV_KEY + "[ \\t]*=.*$");
        Matcher m = p.matcher(env);
        if (m.find()) {
            return truthy(envValue(env, ENV_KEY)) == on ? env : m.replaceAll(Matcher.quoteReplacement(line));
        }
        if (!on) {
            return env;
        }
        String base = env.isEmpty() || env.endsWith("\n") ? env : env + nl;
        return base + nl + "# JR NetBeans Pilot: this project does not use migrations; the tools write SQL scripts in "
                + "database/sql/" + nl + line + nl;
    }

    // ------------------------------------------------------------------ paths and texts

    public static boolean isMigration(String rel) {
        return rel != null && rel.replace('\\', '/').startsWith("database/migrations/") && rel.endsWith(".php");
    }

    /** database/migrations/2026_01_02_030405_create_orders_table.php -> database/sql/2026_01_02_030405_create_orders_table.sql */
    public static String scriptPath(String migrationRel) {
        String name = migrationRel.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        if (name.endsWith(".php")) {
            name = name.substring(0, name.length() - 4);
        }
        return DIR + name + ".sql";
    }

    /** A tool's note or reason, said for this mode ("run php artisan migrate" -> run the SQL script). */
    public static String note(String text) {
        if (text == null || !text.contains("migrat")) {
            return text;
        }
        String s = text;
        // "(run php artisan migrate; php artisan migrate:rollback undoes it)" -> where the script is
        s = s.replaceAll("\\(run php artisan migrate[^)]*\\)", "(SQL script in database/sql/, run it yourself)");
        // "Run php artisan migrate in a terminal to make ..." -> run the script
        s = s.replaceAll("\\bRun `?php artisan migrate(?![:\\w])`?(?: in a terminal)?", "Run its SQL script (database/sql/) in your SQL tool or with the Run button");
        s = s.replaceAll("\\brun `?php artisan migrate(?![:\\w])`?(?: in a terminal)?", "run its SQL script (database/sql/) in your SQL tool or with the Run button");
        return s;
    }

    /** The script written for a migration. */
    public static String script(String migrationRel, Translation t) {
        String name = migrationRel.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        List<SqlGuard.Part> parts = SqlGuard.parts(t.statements, t.driver);
        long destructive = parts.stream().filter(p -> p.destructive).count();
        StringBuilder b = new StringBuilder();
        b.append("-- SQL script made by JR NetBeans Pilot from the migration ").append(name).append(" (no migrations mode).\n");
        b.append("-- Connection: ").append(t.connection).append(" (").append(t.driver)
                .append(t.database.isEmpty() ? "" : ", database " + t.database).append(")\n");
        if (parts.stream().anyMatch(p -> p.text.contains("jrpilot:skip-if"))) {
            b.append("-- Safe to run more than once with the Run button: each statement that adds a table, column, index or\n");
            b.append("-- key is skipped when it already exists (lines \"-- jrpilot:skip-if\"; in another SQL tool those\n");
            b.append("-- statements fail the second time and change nothing).\n");
        } else {
            b.append("-- Safe to run more than once: each statement that adds a table, column, index or key checks first\n");
            b.append("-- that it does not exist yet.\n");
        }
        if (destructive > 0) {
            b.append("-- ").append(destructive).append(" statement").append(destructive == 1 ? "" : "s")
                    .append(" that drop, rename or change existing things are written as comments and are NOT run.\n");
        } else {
            b.append("-- Nothing in this script drops, renames or changes existing tables or columns.\n");
        }
        if (parts.isEmpty()) {
            b.append("\n-- The migration's up() method makes no SQL statements.\n");
        }
        if (!parts.isEmpty() && "sqlsrv".equalsIgnoreCase(t.driver)) {
            // Laravel writes names in double quotes: sqlcmd starts with QUOTED_IDENTIFIER OFF
            b.append("\nSET QUOTED_IDENTIFIER ON;\nGO\n");
        }
        b.append(SqlGuard.body(parts));
        return b.toString();
    }

    /** The connection named in a script's header ("" = the project's default). */
    public static String connectionOf(String script) {
        Matcher m = Pattern.compile("(?m)^-- Connection: ([^ (\\r\\n]+)").matcher(script);
        return m.find() ? m.group(1).strip() : "";
    }

    // ------------------------------------------------------------------ translating

    /** The SQL of a migration's up() method, read with Laravel's pretend mode (nothing is run on the database). */
    public static Translation translate(Path root, String php, String migrationText, CommandRunner runner, int timeoutSeconds)
            throws IOException {
        if (!Files.isRegularFile(root.resolve("artisan")) || !Files.isRegularFile(root.resolve("vendor/autoload.php"))) {
            throw new IOException("this is not a Laravel project with its packages installed (artisan and "
                    + "vendor/autoload.php are needed; run composer install)");
        }
        Path script = Files.createTempFile("jrpilot-migsql-", ".php");
        Path migration = Files.createTempFile("jrpilot-migration-", ".php");
        try (InputStream in = NoMigrations.class.getResourceAsStream("/net/microrepair/jrnetbeanspilot/laravel/laravel/migsql.php")) {
            if (in == null) {
                throw new IOException("migsql.php is missing from the plugin");
            }
            Files.write(script, in.readAllBytes());
            Files.writeString(migration, migrationText, StandardCharsets.UTF_8);
            String cmd = DbSchema.quoteArg(php == null || php.isBlank() ? "php" : php) + " " + DbSchema.quoteArg(script.toString())
                    + " " + DbSchema.quoteArg(root.toString()) + " " + DbSchema.quoteArg(migration.toString());
            CommandRunner.Result r = runner.run(cmd, root, timeoutSeconds, line -> {
            });
            return parse(r.output.toString());
        } finally {
            Files.deleteIfExists(script);
            Files.deleteIfExists(migration);
        }
    }

    @SuppressWarnings("unchecked")
    static Translation parse(String out) throws IOException {
        int at = out.lastIndexOf(MARK);
        if (at < 0) {
            String tail = out.strip();
            throw new IOException(tail.isEmpty() ? "PHP printed nothing (is php on the PATH?)"
                    : tail.substring(Math.max(0, tail.length() - 400)));
        }
        Object o = Json.parse(out.substring(at + MARK.length()).strip());
        if (!(o instanceof Map)) {
            throw new IOException("unexpected answer from PHP");
        }
        Map<String, Object> m = (Map<String, Object>) o;
        if (m.get("error") != null) {
            throw new IOException(String.valueOf(m.get("error")));
        }
        List<String> st = new ArrayList<>();
        if (m.get("statements") instanceof List) {
            for (Object s : (List<Object>) m.get("statements")) {
                st.add(String.valueOf(s));
            }
        }
        return new Translation(str(m.get("driver")), str(m.get("connection")), str(m.get("database")), st);
    }

    private static String str(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
