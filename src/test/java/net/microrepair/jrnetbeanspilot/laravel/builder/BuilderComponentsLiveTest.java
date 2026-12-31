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

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;

/**
 * The Visual Builder on a real Laravel app, for a browser script to drive: set JRPILOT_COMP_ROOT to a throwaway copy
 * of an app and JRPILOT_COMP_URLFILE to a file. The builder's address is written there; what Build sends for review is
 * written into the app (as Apply would); the test ends when the file named JRPILOT_COMP_URLFILE + ".done" appears.
 */
@EnabledIfEnvironmentVariable(named = "JRPILOT_COMP_ROOT", matches = ".+")
class BuilderComponentsLiveTest {

    @Test
    void builderForABrowser() throws Exception {
        Path root = Path.of(System.getenv("JRPILOT_COMP_ROOT"));
        Path urlFile = Path.of(System.getenv("JRPILOT_COMP_URLFILE"));
        Path done = Path.of(urlFile + ".done");
        Path log = Path.of(urlFile + ".log");
        Files.deleteIfExists(done);
        BuilderServer s = new BuilderServer(root, new BuilderServer.Host() {
            @Override
            public net.microrepair.jrnetbeanspilot.laravel.expert.LaravelExpert.Ai ai() {
                return null;
            }

            @Override
            public void review(Path r, String message, List<String> notes, List<Change> changes) {
                try {
                    StringBuilder b = new StringBuilder("BUILD " + message + "\n");
                    for (Change c : changes) {
                        Path f = r.resolve(c.path);
                        Files.createDirectories(f.getParent());
                        Files.writeString(f, c.after);
                        b.append(c.create ? "  create " : "  edit   ").append(c.path).append('\n');
                    }
                    notes.forEach(n -> b.append("  note: ").append(n).append('\n'));
                    Files.writeString(log, b.toString(), java.nio.file.StandardOpenOption.CREATE,
                            java.nio.file.StandardOpenOption.APPEND);
                } catch (java.io.IOException e) {
                    throw new java.io.UncheckedIOException(e);
                }
            }

            @Override
            public void written(Path r, String message, net.microrepair.jrnetbeanspilot.laravel.ChangeJournal.Turn t) {
            }

            @Override
            public String php() {
                return "php";
            }

            @Override
            public Path schemaCache() {
                return root.resolve("storage/framework/jrpilot-schema");
            }
        });
        s.start();
        try {
            Files.writeString(urlFile, s.url(""));
            long end = System.currentTimeMillis() + 20 * 60 * 1000L;
            while (!Files.exists(done) && System.currentTimeMillis() < end) {
                Thread.sleep(500);
            }
        } finally {
            s.stop();
        }
    }
}
