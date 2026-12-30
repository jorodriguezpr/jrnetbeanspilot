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
package net.microrepair.jrnetbeanspilot.laravel.ui;

import java.awt.Dimension;
import java.awt.Font;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import net.microrepair.jrnetbeanspilot.laravel.CommandRunner;
import net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations;
import net.microrepair.jrnetbeanspilot.laravel.expert.SqlGuard;
import net.microrepair.jrnetbeanspilot.laravel.expert.SqlRunner;
import org.openide.util.RequestProcessor;

/**
 * 0.19.0: the Run button of SQL scripts. Shows what will run, on which connection and database, and runs it only when
 * the user says so; each script runs in one transaction (rolled back on an error).
 */
public final class SqlScriptRun {

    private static final RequestProcessor RP = new RequestProcessor("jrnetbeanspilot-sqlrun", 1);

    private static final class Script {
        final Path file;
        final String name;
        final String connection;
        final List<String> batches;

        Script(Path file, String name, String connection, List<String> batches) {
            this.file = file;
            this.name = name;
            this.connection = connection;
            this.batches = batches;
        }
    }

    private SqlScriptRun() {
    }

    /**
     * Asks, then runs the scripts one by one (it stops at the first one that fails).
     *
     * @param report gets each line of the outcome (on the Swing thread)
     */
    public static void run(Path root, String php, List<Path> files, Consumer<String> report) {
        RP.post(() -> {
            List<Script> scripts = new ArrayList<>();
            try {
                for (Path f : files) {
                    String text = Files.readString(f, StandardCharsets.UTF_8);
                    scripts.add(new Script(f, f.getFileName().toString(), NoMigrations.connectionOf(text), SqlGuard.batches(text)));
                }
            } catch (Exception ex) {
                ui(report, "Run SQL script: could not read the script: " + ex.getMessage());
                return;
            }
            if (scripts.stream().allMatch(s -> s.batches.isEmpty())) {
                ui(report, "Run SQL script: nothing to run (the script has only comments).");
                return;
            }
            String connection = scripts.get(0).connection;
            if (scripts.stream().anyMatch(s -> !s.connection.equals(connection))) {
                ui(report, "Run SQL script: the scripts are for different connections; run them one at a time.");
                return;
            }
            SqlRunner.Outcome info;
            try {
                info = SqlRunner.info(root, php, connection, new CommandRunner(), 60);
            } catch (Exception ex) {
                ui(report, "Run SQL script: the database connection could not be read: " + ex.getMessage());
                return;
            }
            if (!info.error.isEmpty()) {
                ui(report, "Run SQL script: the database connection could not be opened: " + info.error);
                return;
            }
            List<String> destructive = new ArrayList<>();
            for (Script s : scripts) {
                destructive.addAll(SqlGuard.destructiveBatches(s.batches));
            }
            SwingUtilities.invokeLater(() -> {
                if (!confirm(scripts, info, destructive)) {
                    report.accept("Run SQL script: not run.");
                    return;
                }
                RP.post(() -> runAll(root, php, connection, scripts, info, report));
            });
        });
    }

    private static boolean confirm(List<Script> scripts, SqlRunner.Outcome info, List<String> destructive) {
        StringBuilder b = new StringBuilder();
        b.append("Run on this database?\n\n");
        b.append("Connection: ").append(info.connection).append(" (").append(info.driver).append(")\n");
        b.append("Database: ").append(info.database.isEmpty() ? "(default)" : info.database).append("\n\n");
        for (Script s : scripts) {
            b.append("  ").append(s.name).append(": ").append(s.batches.size()).append(" statement")
                    .append(s.batches.size() == 1 ? "" : "s").append('\n');
        }
        b.append("\nEach script runs in one transaction: if a statement fails, that script is rolled back.\n");
        if (SqlRunner.autoCommitsDdl(info.driver)) {
            b.append("MySQL saves each table change at once: a failed script can NOT be fully rolled back.\n");
        }
        if (!destructive.isEmpty()) {
            b.append("\nWARNING: ").append(destructive.size()).append(" statement").append(destructive.size() == 1 ? "" : "s")
                    .append(" would DROP, RENAME or CHANGE existing things:\n");
            for (String d : destructive) {
                b.append("  ").append(d.length() > 160 ? d.substring(0, 160) + " ..." : d).append('\n');
            }
        }
        JTextArea area = new JTextArea(b.toString());
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, area.getFont().getSize()));
        JScrollPane sp = new JScrollPane(area);
        sp.setPreferredSize(new Dimension(720, Math.min(420, 140 + 18 * area.getLineCount())));
        Object[] options = {"Run", "Cancel"};
        int a = JOptionPane.showOptionDialog(null, sp, "Run SQL script", JOptionPane.DEFAULT_OPTION,
                destructive.isEmpty() ? JOptionPane.QUESTION_MESSAGE : JOptionPane.WARNING_MESSAGE, null, options, options[1]);
        if (a != 0) {
            return false;
        }
        if (!destructive.isEmpty()) {
            Object[] sure = {"Yes, run them", "Cancel"};
            int b2 = JOptionPane.showOptionDialog(null, "The script DROPS, RENAMES or CHANGES existing tables or columns.\n"
                    + "Data can be lost. Are you sure?", "Run SQL script", JOptionPane.DEFAULT_OPTION,
                    JOptionPane.WARNING_MESSAGE, null, sure, sure[1]);
            return b2 == 0;
        }
        return true;
    }

    private static void runAll(Path root, String php, String connection, List<Script> scripts, SqlRunner.Outcome info,
            Consumer<String> report) {
        for (Script s : scripts) {
            if (s.batches.isEmpty()) {
                ui(report, s.name + ": nothing to run (only comments).");
                continue;
            }
            try {
                SqlRunner.Outcome o = SqlRunner.run(root, php, connection, s.batches, new CommandRunner(), 300);
                if (o.ok) {
                    ui(report, s.name + ": ran " + o.run + " statement" + (o.run == 1 ? "" : "s") + " on " + o.connection
                            + (o.database.isEmpty() ? "" : " / " + o.database)
                            + (o.skipped == 0 ? "" : "; " + o.skipped + " skipped (already there)") + ".");
                } else {
                    ui(report, s.name + ": statement " + o.failed + " of " + o.total + " failed: " + o.error
                            + (SqlRunner.autoCommitsDdl(o.driver) ? " (MySQL: table changes made before it are kept.)"
                            : " Rolled back: this script changed nothing."));
                    return;
                }
            } catch (Exception ex) {
                ui(report, s.name + ": could not run: " + ex.getMessage());
                return;
            }
        }
    }

    private static void ui(Consumer<String> report, String text) {
        SwingUtilities.invokeLater(() -> report.accept(text));
    }
}
