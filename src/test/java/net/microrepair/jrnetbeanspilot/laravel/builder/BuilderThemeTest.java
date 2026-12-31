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
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.Json;
import net.microrepair.jrnetbeanspilot.laravel.ProjectInfo;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.28.0: page themes (jrtheme.css): modern, soft, corporate, dark, minimal; accent, corners, spacing, cards. */
class BuilderThemeTest {

    @TempDir
    Path dir;

    @SuppressWarnings("unchecked")
    private static Map<String, Object> design(String json) {
        return (Map<String, Object>) Json.parse(json);
    }

    private PageWriter.Result build(String json, String css) throws Exception {
        new TestProject(dir).laravel(11);
        LaravelProfile p = LaravelProfile.of(dir, ProjectInfo.detect(dir, ""));
        PageWriter.Result r = new PageWriter(p).build(design(json), css);
        assertFalse(r.blocked, r.message);
        return r;
    }

    private static String text(PageWriter.Result r, String path) {
        for (Change c : r.changes) {
            if (c.path.equals(path)) {
                return c.after;
            }
        }
        throw new AssertionError(path + " not in " + r.changes.stream().map(c -> c.path).toList());
    }

    static final String FORM = "\"items\": [{\"type\": \"form\", \"children\": [{\"type\": \"text\", \"name\": \"name\", \"label\": \"Name\"},"
            + "{\"type\": \"card\", \"title\": \"More\", \"children\": [{\"type\": \"email\", \"name\": \"email\", \"label\": \"Email\"}]},"
            + "{\"type\": \"submit\", \"text\": \"Save\"}]}]";

    @Test
    void checksTheSettings() {
        Map<String, Object> d = design("{\"theme\": \"modern\", \"accent\": \"#0EA5E9\", \"radius\": \"huge\", \"density\": \"tight\", " + FORM + "}");
        Design.normalize(d);
        assertEquals("#0ea5e9", d.get("accent"));
        assertNull(d.get("radius"), "an unknown corner is the theme's");
        assertNull(d.get("density"));
        assertEquals(Boolean.TRUE, d.get("cards"), "forms are cards by default");
        Map<String, Object> bad = design("{\"theme\": \"neon\", \"accent\": \"red;}body{display:none\", " + FORM + "}");
        Design.normalize(bad);
        assertNull(bad.get("theme"));
        assertNull(bad.get("accent"), "only a color, nothing else gets into the style");
    }

    @Test
    void themedPage() throws Exception {
        PageWriter.Result r = build("{\"title\": \"Client\", \"name\": \"client\", \"theme\": \"soft\", \"accent\": \"#059669\", "
                + "\"radius\": \"large\", \"density\": \"compact\", " + FORM + "}", "bootstrap");
        String v = text(r, "resources/views/pages/client.blade.php");
        assertTrue(v.contains("class=\"container py-4 jr-theme jr-theme-soft jr-radius-large jr-compact jr-cards\" style=\"--jr-accent: #059669\""), v);
        assertTrue(v.contains("<link rel=\"stylesheet\" href=\"{{ asset('vendor/jrpilot/jrtheme.css') }}?v=1.0.0\">") && v.contains("@once"), v);
        assertTrue(v.contains("<div class=\"card mb-3 jr-card\">"), v);
        String css = text(r, "public/vendor/jrpilot/jrtheme.css");
        assertTrue(css.contains(".jr-theme-soft {") && css.contains(".jr-theme-dark {") && css.contains("--jrui-accent: var(--jr-accent)"));
    }

    @Test
    void noThemeKeepsTheAppsLook() throws Exception {
        PageWriter.Result r = build("{\"title\": \"Plain\", \"name\": \"plain\", " + FORM + "}", "tailwind");
        String v = text(r, "resources/views/pages/plain.blade.php");
        assertFalse(v.contains("jr-theme") || v.contains("jrtheme.css"), v);
        assertTrue(r.changes.stream().noneMatch(c -> c.path.endsWith("jrtheme.css")));
    }

    @Test
    void moduleAndFramePages() throws Exception {
        new TestProject(dir).laravel(11).file("app/Models/Client.php", "<?php\n\nnamespace App\\Models;\n\nuse Illuminate\\Database\\Eloquent\\Model;"
                + "\n\nclass Client extends Model\n{\n}\n");
        LaravelProfile p = LaravelProfile.of(dir, ProjectInfo.detect(dir, ""));
        PageWriter.Result r = new PageWriter(p).build(design("{\"title\": \"Clients\", \"name\": \"clients\", \"kind\": \"module\", "
                + "\"model\": \"Client\", \"save\": \"model\", \"theme\": \"dark\", " + FORM + "}"), "tailwind");
        assertFalse(r.blocked, r.message);
        for (String view : new String[] {"index", "create", "edit", "show"}) {
            String v = r.changes.stream().filter(c -> c.path.endsWith("clients/" + view + ".blade.php")).findFirst()
                    .orElseThrow(() -> new AssertionError(view + " " + r.changes.stream().map(c -> c.path).toList())).after;
            assertTrue(v.contains("jr-theme jr-theme-dark") && v.contains("jrtheme.css"), view + ": " + v);
        }
    }
}
