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

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * 0.15.0: the data grid made into a REAL Laravel application (files written as Apply writes them); then artisan,
 * the browser and HTTP calls check it. Runs only with -Djrpilot.e2e.app=&lt;a scratch copy of a Laravel app&gt;
 * -Djrpilot.e2e.model=&lt;Model&gt;.
 */
class GridLiveTest {

    @Test
    void makeTheGridInARealApp() throws Exception {
        String app = System.getProperty("jrpilot.e2e.app", "");
        String model = System.getProperty("jrpilot.e2e.model", "");
        Assumptions.assumeTrue(!app.isEmpty() && !model.isEmpty(), "live test: set -Djrpilot.e2e.app and -Djrpilot.e2e.model");
        Path root = Path.of(app);
        LaravelProfile p = LaravelProfile.of(root, null);
        GridGenerator.Spec g = GridGenerator.forModel(p, model, null);
        assertNotNull(g, "the model's table");
        g.middleware = System.getProperty("jrpilot.e2e.middleware", "");
        // -Djrpilot.e2e.showIf=shipped_on:status=shipped  -Djrpilot.e2e.steps=photo:2,proof_file:2
        String showIf = System.getProperty("jrpilot.e2e.showIf", "");
        String steps = System.getProperty("jrpilot.e2e.steps", "");
        for (GridGenerator.Column c : g.columns) {
            for (String x : showIf.split(";")) {
                if (x.startsWith(c.name + ":")) {
                    c.showIf = x.substring(c.name.length() + 1);
                }
            }
            for (String x : steps.split(",")) {
                if (x.startsWith(c.name + ":")) {
                    c.step = Integer.parseInt(x.substring(c.name.length() + 1));
                }
            }
        }
        System.out.println("CHILDREN " + g.children + " PAGE " + g.page);
        for (GridGenerator.Column c : g.columns) {
            System.out.println("COLUMN " + c.name + " type=" + c.type + " format=" + c.format + " show=" + c.show + " inline=" + c.inline
                    + " total=" + c.total + " relation=" + c.relation + " options=" + c.options + " label=" + c.labelColumn + " depends=" + c.dependsOn
                    + " fill=" + c.fill + " showIf=" + c.showIf + " step=" + c.step);
        }
        GridGenerator gen = new GridGenerator(p, g);
        for (Change c : gen.generate()) {
            Path f = root.resolve(c.path);
            Files.createDirectories(f.getParent());
            Files.writeString(f, c.after, StandardCharsets.UTF_8);
            System.out.println((c.create ? "CREATE " : "EDIT   ") + c.path);
        }
        System.out.println("URL " + g.url + " NOTES " + gen.notes);
    }
}
