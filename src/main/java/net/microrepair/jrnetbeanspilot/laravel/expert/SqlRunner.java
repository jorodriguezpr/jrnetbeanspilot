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
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.Json;
import net.microrepair.jrnetbeanspilot.laravel.CommandRunner;

/**
 * 0.19.0: runs a SQL script's batches on the project's own connection, in one transaction (the Run button). Only
 * called after the user saw the batches and confirmed.
 */
public final class SqlRunner {

    static final String MARK = "@@JRSQLRUN@@";

    /** The answer: the connection used and, after a run, how it went. */
    public static final class Outcome {
        public String driver = "";
        public String connection = "";
        public String database = "";
        public boolean ok;
        public int run;
        public int skipped;
        public int total;
        public int failed;
        public String error = "";
    }

    private SqlRunner() {
    }

    /** The connection, driver and database a script would run on (nothing is run). */
    public static Outcome info(Path root, String php, String connection, CommandRunner runner, int timeoutSeconds)
            throws IOException {
        return call(root, php, connection, List.of(), "info", runner, timeoutSeconds);
    }

    /** Runs the batches in one transaction; on an error everything is rolled back (not on MySQL table changes). */
    public static Outcome run(Path root, String php, String connection, List<String> batches, CommandRunner runner,
            int timeoutSeconds) throws IOException {
        return call(root, php, connection, batches, "run", runner, timeoutSeconds);
    }

    /** True when the driver cannot undo table changes (MySQL commits each one by itself). */
    public static boolean autoCommitsDdl(String driver) {
        return "mysql".equalsIgnoreCase(driver) || "mariadb".equalsIgnoreCase(driver);
    }

    private static Outcome call(Path root, String php, String connection, List<String> batches, String mode,
            CommandRunner runner, int timeoutSeconds) throws IOException {
        if (!Files.isRegularFile(root.resolve("artisan")) || !Files.isRegularFile(root.resolve("vendor/autoload.php"))) {
            throw new IOException("this is not a Laravel project with its packages installed (artisan and "
                    + "vendor/autoload.php are needed; run composer install)");
        }
        Path script = Files.createTempFile("jrpilot-sqlrun-", ".php");
        Path data = Files.createTempFile("jrpilot-batches-", ".json");
        try (InputStream in = SqlRunner.class.getResourceAsStream("/net/microrepair/jrnetbeanspilot/laravel/laravel/sqlrun.php")) {
            if (in == null) {
                throw new IOException("sqlrun.php is missing from the plugin");
            }
            Files.write(script, in.readAllBytes());
            Files.writeString(data, Json.write(batches), StandardCharsets.UTF_8);
            String cmd = DbSchema.quoteArg(php == null || php.isBlank() ? "php" : php) + " " + DbSchema.quoteArg(script.toString())
                    + " " + DbSchema.quoteArg(root.toString()) + " " + DbSchema.quoteArg(data.toString()) + " "
                    + DbSchema.quoteArg(connection == null ? "" : connection) + " " + mode;
            CommandRunner.Result r = runner.run(cmd, root, timeoutSeconds, line -> {
            });
            return parse(r.output.toString());
        } finally {
            Files.deleteIfExists(script);
            Files.deleteIfExists(data);
        }
    }

    @SuppressWarnings("unchecked")
    static Outcome parse(String out) throws IOException {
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
        Outcome x = new Outcome();
        x.driver = s(m.get("driver"));
        x.connection = s(m.get("connection"));
        x.database = s(m.get("database"));
        x.ok = Boolean.TRUE.equals(m.get("ok"));
        x.run = n(m.get("run"));
        x.skipped = n(m.get("skipped"));
        x.total = n(m.get("total"));
        x.failed = n(m.get("failed"));
        x.error = s(m.get("error"));
        if (!m.containsKey("ok") && !x.error.isEmpty()) {
            throw new IOException(x.error);
        }
        return x;
    }

    private static String s(Object o) {
        return o == null ? "" : String.valueOf(o);
    }

    private static int n(Object o) {
        return o instanceof Number ? ((Number) o).intValue() : 0;
    }
}
