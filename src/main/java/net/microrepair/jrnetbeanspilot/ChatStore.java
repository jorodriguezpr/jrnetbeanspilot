// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com>
// Website: https://microrepair.net | GitHub: https://github.com/jorodriguezpr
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

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import net.microrepair.jrnetbeanspilot.CodeText.Block;

/**
 * Saved Copilot Agent chats, one JSON file per chat, per project, in the NetBeans user folder
 * (var/jrnetbeanspilot/chats/&lt;project id&gt;/). Nothing is written into the project. No NetBeans API.
 */
public final class ChatStore {

    /** One line of a chat. */
    public static final class Entry {
        /** user | copilot | note */
        public final String role;
        public final String text;
        public final List<Block> blocks;

        public Entry(String role, String text, List<Block> blocks) {
            this.role = role;
            this.text = text == null ? "" : text;
            this.blocks = blocks == null ? List.of() : blocks;
        }
    }

    /** One saved chat. */
    public static final class Chat {
        public final Path file;
        public final String title;
        public final String created;
        public final List<Entry> entries;

        Chat(Path file, String title, String created, List<Entry> entries) {
            this.file = file;
            this.title = title;
            this.created = created;
            this.entries = entries;
        }

        @Override
        public String toString() {
            return created + "  -  " + title;
        }
    }

    private final Path dir;

    public ChatStore(Path base, Path projectRoot) {
        this.dir = base.resolve("chats").resolve(id(projectRoot));
    }

    /** The default base folder: NetBeans' user folder (var/jrnetbeanspilot), else %LOCALAPPDATA%. */
    public static Path defaultBase() {
        String nb = System.getProperty("netbeans.user");
        if (nb != null && !nb.isEmpty()) {
            return Paths.get(nb, "var", "jrnetbeanspilot");
        }
        String la = System.getenv("LOCALAPPDATA");
        return Paths.get(la != null ? la : System.getProperty("java.io.tmpdir"), "jrnetbeanspilot");
    }

    static String id(Path root) {
        String s = root.toAbsolutePath().normalize().toString().toLowerCase();
        try {
            byte[] h = MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8));
            String name = root.getFileName() == null ? "project" : root.getFileName().toString().replaceAll("[^\\w.-]", "_");
            return name + "-" + HexFormat.of().formatHex(h).substring(0, 10);
        } catch (Exception e) {
            return Integer.toHexString(s.hashCode());
        }
    }

    /** A new chat file path (not written yet). */
    public Path newFile() {
        return dir.resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".json");
    }

    public void save(Path file, String title, List<Entry> entries) throws IOException {
        Files.createDirectories(file.getParent());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("title", title);
        m.put("created", file.getFileName().toString().replace(".json", ""));
        List<Object> list = new ArrayList<>();
        for (Entry e : entries) {
            Map<String, Object> x = new LinkedHashMap<>();
            x.put("role", e.role);
            x.put("text", e.text);
            List<Object> bl = new ArrayList<>();
            for (Block b : e.blocks) {
                Map<String, Object> bm = new LinkedHashMap<>();
                bm.put("language", b.language);
                bm.put("code", b.code);
                bl.add(bm);
            }
            x.put("blocks", bl);
            list.add(x);
        }
        m.put("entries", list);
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tmp, Json.write(m), StandardCharsets.UTF_8);
        Files.move(tmp, file, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
    }

    /** Saved chats, newest first. */
    public List<Chat> list() {
        List<Chat> out = new ArrayList<>();
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (Stream<Path> s = Files.list(dir)) {
            s.filter(p -> p.toString().endsWith(".json")).sorted((a, b) -> b.getFileName().compareTo(a.getFileName()))
                    .forEach(p -> {
                        Chat c = load(p);
                        if (c != null) {
                            out.add(c);
                        }
                    });
        } catch (IOException ignored) {
        }
        return out;
    }

    @SuppressWarnings("unchecked")
    public Chat load(Path file) {
        try {
            Map<String, Object> m = (Map<String, Object>) Json.parse(Files.readString(file, StandardCharsets.UTF_8));
            List<Entry> entries = new ArrayList<>();
            for (Object o : (List<Object>) m.getOrDefault("entries", List.of())) {
                Map<String, Object> x = (Map<String, Object>) o;
                entries.add(new Entry(String.valueOf(x.get("role")), String.valueOf(x.getOrDefault("text", "")),
                        CodeText.normaliseBlocks(x.get("blocks"))));
            }
            String created = String.valueOf(m.getOrDefault("created", ""));
            if (created.matches("\\d{8}-\\d{6}")) {
                created = created.substring(0, 4) + "-" + created.substring(4, 6) + "-" + created.substring(6, 8) + " "
                        + created.substring(9, 11) + ":" + created.substring(11, 13);
            }
            return new Chat(file, String.valueOf(m.getOrDefault("title", "")), created, entries);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    public void delete(Chat c) throws IOException {
        Files.deleteIfExists(c.file);
    }
}
