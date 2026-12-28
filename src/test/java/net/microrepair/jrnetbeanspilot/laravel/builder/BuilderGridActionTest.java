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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.Json;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.14.0: "Add an action button to this grid" from the Visual Builder reaches the IDE's grid button tool. */
class BuilderGridActionTest {

    @TempDir
    Path dir;

    private BuilderServer server(List<String> calls, boolean ide) {
        return new BuilderServer(dir, new BuilderServer.Host() {
            @Override
            public net.microrepair.jrnetbeanspilot.laravel.expert.LaravelExpert.Ai ai() {
                return null;
            }

            @Override
            public void review(Path root, String message, List<String> notes, List<Change> changes) {
            }

            @Override
            public void written(Path root, String message, net.microrepair.jrnetbeanspilot.laravel.ChangeJournal.Turn t) {
            }

            @Override
            public String php() {
                return "php";
            }

            @Override
            public Path schemaCache() {
                return dir.resolve("cache");
            }

            @Override
            public boolean gridAction(Path root, String fileRel, String tableId) {
                if (!ide) {
                    return BuilderServer.Host.super.gridAction(root, fileRel, tableId);
                }
                calls.add(fileRel + "#" + tableId);
                return true;
            }
        });
    }

    @Test
    void theBuilderAsksTheIdeForTheGridButtonTool() throws Exception {
        new TestProject(dir).laravel(12).file("resources/views/orders/index.blade.php",
                "<table id=\"orders-table\"></table>\n<script>$('#orders-table').DataTable({ajax: '/orders/data'});</script>\n");
        List<String> calls = new ArrayList<>();
        BuilderServer s = server(calls, true);
        Map<String, Object> r = s.api("gridaction", Json.obj("file", "resources/views/orders/index.blade.php", "tableId", "orders-table"));
        assertEquals(List.of("resources/views/orders/index.blade.php#orders-table"), calls);
        assertTrue(String.valueOf(r.get("message")).contains("open in NetBeans"), r.toString());

        s.api("gridaction", Json.obj("file", "resources/views/orders/index.blade.php", "tableId", "x\"><script>"));
        assertEquals("resources/views/orders/index.blade.php#xscript", calls.get(1), "the id is cleaned");

        Map<String, Object> missing = s.api("gridaction", Json.obj("file", "resources/views/orders/new.blade.php"));
        assertTrue(String.valueOf(missing.get("error")).contains("Build the page first"), missing.toString());
        Map<String, Object> outside = s.api("gridaction", Json.obj("file", "../../etc/passwd"));
        assertTrue(outside.containsKey("error"));
        assertEquals(2, calls.size(), "nothing outside the project reaches the IDE");

        Map<String, Object> noIde = server(new ArrayList<>(), false).api("gridaction",
                Json.obj("file", "resources/views/orders/index.blade.php"));
        assertTrue(String.valueOf(noIde.get("error")).contains("not available"), noIde.toString());
    }
}
