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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.18.0: files the plugin makes again without losing what was written in them. A made file carries a stamp (a
 * fingerprint of what the plugin wrote) and "keep" blocks:
 *
 * <pre>
 *     // @jrpilot-keep methods begin
 *     ... your code, kept when the file is made again ...
 *     // @jrpilot-keep methods end
 * </pre>
 *
 * Made again, the new version gets the old keep blocks back. When the file was changed by hand outside its keep
 * blocks (the stamp no longer matches), it is not made again unless asked ("force"), so no change is lost.
 */
public final class Regen {

    public static final String MADE = "@jrpilot-made";
    private static final Pattern STAMP = Pattern.compile("(?m)^[^\\n]*" + MADE + " ([0-9a-f]{12})[^\\n]*\\n?");
    private static final Pattern KEEP = Pattern.compile("(?ms)^([ \\t]*(?://|\\{\\{--|#)[ \\t]*@jrpilot-keep[ \\t]+([\\w-]+)[ \\t]+begin[^\\n]*\\n)"
            + "(.*?)(^[ \\t]*(?://|\\{\\{--|#)[ \\t]*@jrpilot-keep[ \\t]+\\2[ \\t]+end[^\\n]*$)");

    private Regen() {
    }

    /** What to write: the text, or null when the file is kept as it is (the note says why). */
    public static final class Result {
        public final String text;
        public final String note;

        Result(String text, String note) {
            this.text = text;
            this.note = note;
        }
    }

    /** The stamp line of a file of this kind (Blade, PHP, or "" for a kind that takes none). */
    static String stampLine(String path, String hash) {
        String words = MADE + " " + hash + " (made by JR NetBeans Pilot: write your code in its @jrpilot-keep blocks; "
                + "a change elsewhere keeps it from being made again)";
        if (path.endsWith(".blade.php")) {
            return "{{-- " + words + " --}}";
        }
        if (path.endsWith(".php")) {
            return "// " + words;
        }
        return "";
    }

    /** The made text with its stamp (PHP: after the "&lt;?php" line; Blade: first line). */
    public static String stamp(String path, String made) {
        String lf = STAMP.matcher(made.replace("\r\n", "\n")).replaceAll("");
        String line = stampLine(path, hash(lf));
        if (line.isEmpty()) {
            return lf;
        }
        if (!path.endsWith(".blade.php") && lf.startsWith("<?php\n")) {
            return "<?php\n" + line + "\n" + lf.substring(6);
        }
        return line + "\n" + lf;
    }

    /** The fingerprint of a file: without its stamp, with its keep blocks emptied, line ends and trailing spaces ignored. */
    public static String hash(String text) {
        String t = STAMP.matcher(text.replace("\r\n", "\n")).replaceAll("");
        t = KEEP.matcher(t).replaceAll(m -> Matcher.quoteReplacement(m.group(1) + m.group(4)));
        StringBuilder b = new StringBuilder();
        for (String line : t.split("\n", -1)) {
            b.append(line.stripTrailing()).append('\n');
        }
        String norm = b.toString().strip();
        try {
            byte[] d = java.security.MessageDigest.getInstance("SHA-256").digest(norm.getBytes(StandardCharsets.UTF_8));
            StringBuilder h = new StringBuilder();
            for (int i = 0; i < 6; i++) {
                h.append(String.format("%02x", d[i]));
            }
            return h.toString();
        } catch (java.security.NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    /** The stamp a file carries ("" for none). */
    public static String stampOf(String text) {
        Matcher m = STAMP.matcher(text == null ? "" : text.replace("\r\n", "\n"));
        return m.find() ? m.group(1) : "";
    }

    /** True when the file carries a stamp that no longer matches (it was changed outside its keep blocks). */
    public static boolean changedByHand(String text) {
        String s = stampOf(text);
        return !s.isEmpty() && !s.equals(hash(text));
    }

    /** The keep blocks of a file: name -&gt; what is inside (LF). */
    public static Map<String, String> keeps(String text) {
        Map<String, String> out = new LinkedHashMap<>();
        Matcher m = KEEP.matcher(text.replace("\r\n", "\n"));
        while (m.find()) {
            out.put(m.group(2), m.group(3));
        }
        return out;
    }

    /**
     * The keep blocks of {@code before} put into {@code made} (blocks with the same name; an empty old block keeps the
     * new text). No stamp is added. Names of old blocks with code that {@code made} has no place for go into {@code lost}.
     */
    public static String mergeKeeps(String made, String before, List<String> lost) {
        if (before == null || before.isBlank()) {
            return made;
        }
        Map<String, String> kept = keeps(before);
        Map<String, String> places = keeps(made);
        for (Map.Entry<String, String> k : kept.entrySet()) {
            if (!k.getValue().isBlank() && !places.containsKey(k.getKey()) && lost != null) {
                lost.add(k.getKey());
            }
        }
        Matcher m = KEEP.matcher(made.replace("\r\n", "\n"));
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            String body = kept.getOrDefault(m.group(2), "");
            m.appendReplacement(b, Matcher.quoteReplacement(m.group(1) + (body.isBlank() ? m.group(3) : body) + m.group(4)));
        }
        m.appendTail(b);
        return b.toString();
    }

    /** {@code text} with the keep block {@code name} holding {@code body} (null when the file has no such block). */
    public static String setKeep(String text, String name, String body) {
        Matcher m = KEEP.matcher(text.replace("\r\n", "\n"));
        while (m.find()) {
            if (m.group(2).equals(name)) {
                String b = body.endsWith("\n") || body.isEmpty() ? body : body + "\n";
                String lf = text.replace("\r\n", "\n");
                return lf.substring(0, m.start(3)) + b + lf.substring(m.end(3));
            }
        }
        return null;
    }

    /**
     * The file made again: {@code before} (the file as it is, "" when new) and {@code made} (the new version, without
     * stamp). The result's text is null when the file must stay as it is.
     */
    public static Result apply(String path, String before, String made, boolean force) {
        String now = stamp(path, made);
        if (before == null || before.isEmpty()) {
            return new Result(now, "");
        }
        String old = before.replace("\r\n", "\n");
        if (changedByHand(old) && !force) {
            return new Result(null, path + " was changed by hand outside its @jrpilot-keep blocks, so it was kept as it is. Move "
                    + "your changes into a keep block" + (path.contains("GridController") ? " or into the grid's hooks class (app/Hooks)" : "")
                    + ", or choose to make it again anyway (your changes there would be lost).");
        }
        Map<String, String> kept = keeps(old);
        Map<String, String> places = keeps(now);
        List<String> lost = new ArrayList<>();
        for (Map.Entry<String, String> k : kept.entrySet()) {
            if (k.getValue().isBlank()) {
                continue;
            }
            if (!places.containsKey(k.getKey())) {
                lost.add(k.getKey());
            }
        }
        if (!lost.isEmpty() && !force) {
            return new Result(null, path + ": the keep " + (lost.size() == 1 ? "block " : "blocks ") + String.join(", ", lost)
                    + " has no place in the new version, so the file was kept as it is.");
        }
        Matcher m = KEEP.matcher(now);
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            String body = kept.getOrDefault(m.group(2), "");
            m.appendReplacement(b, Matcher.quoteReplacement(m.group(1) + (body.isBlank() ? m.group(3) : body) + m.group(4)));
        }
        m.appendTail(b);
        return new Result(b.toString(), "");
    }
}
