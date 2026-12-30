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
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.19.0: "Protect my database". Adds a guard to the app's AppServiceProvider::boot() that blocks the Laravel commands
 * that could delete or change tables: migrate:fresh, migrate:refresh, migrate:reset, migrate:rollback and db:wipe
 * always (Laravel's own DB::prohibitDestructiveCommands() where the Laravel version has it), and also migrate and
 * migrate:install while the .env says DB_NO_MIGRATIONS=true. The block is marked so it can be found and removed.
 */
public final class DbProtect {

    public static final String PROVIDER = "app/Providers/AppServiceProvider.php";
    static final String BEGIN = "// JR NetBeans Pilot: protect the database";
    static final String END = "// JR NetBeans Pilot: end of protect the database";

    private DbProtect() {
    }

    public static boolean installed(String provider) {
        return provider != null && provider.contains(BEGIN);
    }

    /** True when the project's Laravel has DB::prohibitDestructiveCommands() (Laravel 11 and later). */
    public static boolean hasProhibit(Path root) {
        Path db = root.resolve("vendor/laravel/framework/src/Illuminate/Support/Facades/DB.php");
        try {
            return Files.isRegularFile(db) && Files.readString(db, StandardCharsets.UTF_8).contains("function prohibitDestructiveCommands");
        } catch (IOException | java.io.UncheckedIOException ex) {
            return false;
        }
    }

    /** The guard block (8 spaces in, like a method body). */
    static String block(boolean prohibit, String nl) {
        String i = "        ";
        StringBuilder b = new StringBuilder();
        b.append(i).append(BEGIN).append(" (remove these lines to undo)").append(nl);
        if (prohibit) {
            b.append(i).append("// blocks migrate:fresh, migrate:refresh, migrate:reset, migrate:rollback and db:wipe").append(nl);
            b.append(i).append("\\Illuminate\\Support\\Facades\\DB::prohibitDestructiveCommands();").append(nl);
        }
        b.append(i).append("\\Illuminate\\Support\\Facades\\Event::listen(\\Illuminate\\Console\\Events\\CommandStarting::class, function ($event) {").append(nl);
        b.append(i).append("    $always = ['migrate:fresh', 'migrate:refresh', 'migrate:reset', 'migrate:rollback', 'db:wipe'];").append(nl);
        b.append(i).append("    $noMigrations = filter_var(env('DB_NO_MIGRATIONS', false), FILTER_VALIDATE_BOOLEAN);").append(nl);
        b.append(i).append("    if (in_array($event->command, $always, true)").append(nl);
        b.append(i).append("        || ($noMigrations && in_array($event->command, ['migrate', 'migrate:install'], true))) {").append(nl);
        b.append(i).append("        throw new \\RuntimeException('Blocked by the database protection in AppServiceProvider: \"' . $event->command")
                .append(nl);
        b.append(i).append("            . '\" could delete or change tables. This project changes the database with SQL scripts (database/sql/).');")
                .append(nl);
        b.append(i).append("    }").append(nl);
        b.append(i).append("});").append(nl);
        b.append(i).append(END).append(nl);
        return b.toString();
    }

    /** The provider with the guard added (or the same text when it is already there). */
    public static String add(String provider, boolean prohibit) throws IOException {
        if (installed(provider)) {
            return provider;
        }
        String nl = provider.contains("\r\n") ? "\r\n" : "\n";
        Matcher m = Pattern.compile("public\\s+function\\s+boot\\s*\\([^)]*\\)\\s*(?::\\s*void\\s*)?\\{[ \\t]*(\\r?\\n)?").matcher(provider);
        if (m.find()) {
            String head = provider.substring(0, m.end());
            if (m.group(1) == null) {
                head += nl;
            }
            return head + block(prohibit, nl) + provider.substring(m.end());
        }
        // no boot(): add one before the class's last }
        int close = provider.lastIndexOf('}');
        if (close < 0) {
            throw new IOException(PROVIDER + " has no class body.");
        }
        String before = provider.substring(0, close).stripTrailing();
        return before + nl + nl + "    public function boot(): void" + nl + "    {" + nl + block(prohibit, nl) + "    }" + nl
                + provider.substring(close);
    }

    /** The provider without the guard. */
    public static String remove(String provider) {
        if (!installed(provider)) {
            return provider;
        }
        Matcher m = Pattern.compile("(?s)[ \\t]*" + Pattern.quote(BEGIN) + ".*?" + Pattern.quote(END) + "[ \\t]*\\r?\\n?").matcher(provider);
        return m.find() ? provider.substring(0, m.start()) + provider.substring(m.end()) : provider;
    }

    /** The change that adds (or removes) the guard; null when there is nothing to do. */
    public static Change change(Path root, boolean on) throws IOException {
        Path f = root.resolve(PROVIDER);
        if (!Files.isRegularFile(f)) {
            throw new IOException(PROVIDER + " was not found.");
        }
        String before = Files.readString(f, StandardCharsets.UTF_8);
        String after = on ? add(before, hasProhibit(root)) : remove(before);
        if (after.equals(before)) {
            return null;
        }
        return Change.edit(PROVIDER, before, after, on ? "Blocks the Laravel commands that could delete or change tables"
                : "Removes the database protection");
    }
}
