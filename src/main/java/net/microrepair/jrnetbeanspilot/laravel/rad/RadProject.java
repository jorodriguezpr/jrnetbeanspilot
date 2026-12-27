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
package net.microrepair.jrnetbeanspilot.laravel.rad;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelIndex;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;

/**
 * 0.12.0: what the RAD tools read of a Laravel project: its files (the editor's unsaved text first), its classes and
 * models (table and connection), and its routes.
 */
public final class RadProject {

    public final Path root;
    public final LaravelIndex index;
    private final Function<Path, String> openText;
    private RouteMap routes;
    private Map<String, QueryScanner.ModelInfo> models;

    /** @param openText the editor's text of an open file, or null when it is not open (may be null itself) */
    public RadProject(LaravelProfile p, Function<Path, String> openText) {
        this.root = p.root;
        this.index = LaravelIndex.of(p);
        this.openText = openText;
    }

    /** The text of a project file ("" when it is not there). */
    public String text(String rel) {
        Path f = root.resolve(rel).normalize();
        if (!f.startsWith(root)) {
            return "";
        }
        if (openText != null) {
            String t = openText.apply(f);
            if (t != null) {
                return t;
            }
        }
        if (!Files.isRegularFile(f)) {
            return "";
        }
        try {
            return Files.readString(f, StandardCharsets.UTF_8);
        } catch (IOException ex) {
            try {
                return new String(Files.readAllBytes(f), StandardCharsets.ISO_8859_1);
            } catch (IOException ex2) {
                return "";
            }
        }
    }

    public boolean exists(String rel) {
        return Files.isRegularFile(root.resolve(rel));
    }

    public RouteMap routes() {
        if (routes == null) {
            routes = RouteMap.of(root);
        }
        return routes;
    }

    private static final Pattern CONNECTION = Pattern.compile("protected\\s+\\$connection\\s*=\\s*['\"]([^'\"]*)['\"]");
    private static final Pattern TABLE = Pattern.compile("protected\\s+\\$table\\s*=\\s*['\"]([^'\"]+)['\"]");

    /** Model short name -> its table and connection. */
    public Map<String, QueryScanner.ModelInfo> models() {
        if (models != null) {
            return models;
        }
        models = new LinkedHashMap<>();
        for (LaravelIndex.Model m : index.models.values()) {
            String t = PhpSource.code(text(m.file));
            Matcher c = CONNECTION.matcher(t);
            Matcher tb = TABLE.matcher(t);
            models.put(m.name, new QueryScanner.ModelInfo(tb.find() ? tb.group(1) : m.table.isEmpty()
                    ? Inflector.table(m.name) : m.table, c.find() ? c.group(1) : ""));
        }
        return models;
    }

    /** The file of a class by its full name, or by its short name when only one class has it ("" when none). */
    public String classFile(String fullName, String shortName) {
        if (fullName != null && !fullName.isEmpty() && index.classFiles.containsKey(fullName)) {
            return index.classFiles.get(fullName);
        }
        String full = index.classNamed(shortName);
        if (!full.isEmpty()) {
            return index.classFiles.getOrDefault(full, "");
        }
        List<String> all = index.classes.get(shortName);
        if (all != null) {
            for (String f : all) {
                String file = index.classFiles.getOrDefault(f, "");
                if (file.startsWith("app/Http/Controllers/")) {
                    return file;
                }
            }
        }
        return "";
    }

    /** Project files under a folder with an ending, sorted (at most {@code max}). */
    public List<String> files(String dir, String suffix, int max) {
        List<String> out = new ArrayList<>();
        Path d = root.resolve(dir);
        if (!Files.isDirectory(d)) {
            return out;
        }
        try (Stream<Path> s = Files.walk(d, 10)) {
            s.filter(f -> f.getFileName().toString().endsWith(suffix) && Files.isRegularFile(f)).sorted().limit(max)
                    .forEach(f -> out.add(root.relativize(f).toString().replace('\\', '/')));
        } catch (IOException | RuntimeException ex) {
            // what was read stays
        }
        return out;
    }

    /** "resources/views/a/b.blade.php" -> "a.b" ("" for other files). */
    public static String viewName(String rel) {
        if (rel == null || !rel.startsWith("resources/views/") || !rel.endsWith(".blade.php")) {
            return "";
        }
        return rel.substring("resources/views/".length(), rel.length() - ".blade.php".length()).replace('/', '.');
    }

    /** "a.b" -> "resources/views/a/b.blade.php". */
    public static String viewFile(String view) {
        return "resources/views/" + view.replace('.', '/') + ".blade.php";
    }
}
