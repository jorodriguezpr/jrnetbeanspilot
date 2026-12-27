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
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** Tools > Copilot App holds every action of the plugin, and About shows the version of pom.xml. */
class MenuTest {

    @Test
    void aboutShowsThePomVersion() throws Exception {
        String pom = Files.readString(Paths.get("pom.xml"));
        Matcher m = Pattern.compile("<artifactId>jrnetbeanspilot</artifactId>\\s*<version>([^<]+)</version>").matcher(pom);
        assertTrue(m.find(), "the version in pom.xml");
        assertEquals(m.group(1), AboutDialog.VERSION);
        String html = AboutDialog.html();
        assertTrue(html.contains("Jose Rodriguez Arroyo") && html.contains("https://microrepair.net")
                && html.contains(AboutDialog.PROJECT_URL), html);
    }

    @Test
    void theCopilotAppMenuHasEveryTool() throws Exception {
        Path layer = Paths.get("target/classes/META-INF/generated-layer.xml");
        String xml = Files.readString(layer);
        int at = xml.indexOf("<folder name=\"Copilot App\">");
        assertTrue(at >= 0, "Tools > Copilot App");
        String menu = xml.substring(at, xml.indexOf("</folder>", at));
        for (String id : List.of("AgentExplainAction", "AgentCommentAction", "AgentTestsAction", "AgentOptimizeAction",
                "laravel.Open", "laravel.ReviewFile", "laravel.VisualBuilder", "laravel.FromTable", "laravel.DuplicateTab",
                "laravel.FormFromDocument", "laravel.TraceButton", "laravel.GridAction",
                "laravel.CheckQueries", "laravel.ConnectApi", "laravel.Docs", "laravel.RunTests", "menu.Settings", "menu.About")) {
            assertTrue(menu.contains(id.replace(".", "-")), "missing " + id + " in Tools > Copilot App");
        }
    }
}
