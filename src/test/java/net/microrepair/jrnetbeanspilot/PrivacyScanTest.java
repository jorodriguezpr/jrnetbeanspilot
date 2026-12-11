// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo - https://microrepair.net
// Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
package net.microrepair.jrnetbeanspilot;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Stream;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.Test;

/**
 * Manual check for false positives: mvn test -Dtest=PrivacyScanTest -Djrpilot.scan=C:\path\to\project
 * Prints each changed line with the value already replaced (never the value itself).
 */
class PrivacyScanTest {

    @Test
    void scan() throws Exception {
        String dir = System.getProperty("jrpilot.scan");
        Assumptions.assumeTrue(dir != null && !dir.isBlank(), "set -Djrpilot.scan=<project folder>");
        Path root = Paths.get(dir);
        Map<String, Integer> kinds = new TreeMap<>();
        int files = 0;
        int dataFiles = 0;
        try (Stream<Path> s = Files.walk(root)) {
            for (Path p : (Iterable<Path>) s.filter(Files::isRegularFile)::iterator) {
                String rel = root.relativize(p).toString().replace('\\', '/');
                if (rel.startsWith("vendor/") || rel.startsWith("node_modules/") || rel.startsWith(".git/")
                        || rel.startsWith("public/build/") || Files.size(p) > 300_000) {
                    continue;
                }
                if (PrivacyGuard.isDataFile(rel)) {
                    dataFiles++;
                    continue;
                }
                String t;
                try {
                    t = Files.readString(p, StandardCharsets.UTF_8);
                } catch (Exception e) {
                    continue;
                }
                files++;
                PrivacyGuard.Result r = PrivacyGuard.scrub(t, new PrivacyGuard.Vault(), List.of());
                if (r.found.isEmpty()) {
                    continue;
                }
                r.found.forEach((k, v) -> kinds.merge(k, v, Integer::sum));
                String[] a = t.split("\n", -1);
                String[] b = r.text.split("\n", -1);
                for (int i = 0; i < Math.min(a.length, b.length); i++) {
                    if (!a[i].equals(b[i])) {
                        String line = b[i].strip();
                        System.out.println("SCAN " + rel + ":" + (i + 1) + "  " + (line.length() > 160 ? line.substring(0, 160) : line));
                    }
                }
            }
        }
        System.out.println("SCAN TOTAL code files " + files + ", data files left out " + dataFiles + ", replaced " + kinds);
    }
}
