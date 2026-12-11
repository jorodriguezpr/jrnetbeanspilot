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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.microrepair.jrnetbeanspilot.CodeText.Block;

/**
 * The "agent" protocol: what the plugin tells Copilot about the project and how to answer, and how the
 * answer is turned back into file changes, file requests, deletions and commands. Pure text, no NetBeans
 * API (unit tested in AgentProtocolTest).
 */
public final class AgentProtocol {

    private AgentProtocol() {
    }

    /** One file Copilot wants created or replaced (complete new content). */
    public static final class FileChange {
        /** Project-relative path with '/' separators; null when Copilot gave no (valid) path. */
        public final String path;
        public final String content;
        public final String language;
        /** The path as Copilot wrote it, when it was rejected as unsafe (for the message). */
        public final String rejectedPath;

        FileChange(String path, String content, String language, String rejectedPath) {
            this.path = path;
            this.content = content;
            this.language = language == null ? "" : language;
            this.rejectedPath = rejectedPath;
        }

        public int lineCount() {
            return content.isEmpty() ? 0 : content.split("\n", -1).length;
        }
    }

    /** Everything the plugin understood from one answer. */
    public static final class Reply {
        public final String text;
        /** The answer without its code blocks and protocol lines (what is shown as Copilot's explanation). */
        public final String explanation;
        public final List<FileChange> changes;
        public final List<String> needFiles;
        public final List<String> deleteFiles;
        public final List<String> commands;

        Reply(String text, String explanation, List<FileChange> changes, List<String> needFiles,
                List<String> deleteFiles, List<String> commands) {
            this.text = text;
            this.explanation = explanation;
            this.changes = changes;
            this.needFiles = needFiles;
            this.deleteFiles = deleteFiles;
            this.commands = commands;
        }

        public List<FileChange> withPath() {
            List<FileChange> out = new ArrayList<>();
            for (FileChange c : changes) {
                if (c.path != null) {
                    out.add(c);
                }
            }
            return out;
        }
    }

    /** A file sent to Copilot. */
    public static final class SentFile {
        public final String path;
        public final String reason;
        public final String content;
        public final boolean truncated;

        public SentFile(String path, String reason, String content, boolean truncated) {
            this.path = path;
            this.reason = reason == null ? "" : reason;
            this.content = content == null ? "" : content;
            this.truncated = truncated;
        }
    }

    // ------------------------------------------------------------------ prompt

    /** The answering rules; {@code framework} is e.g. "Laravel" or "" (unknown). */
    public static String rules(String framework) {
        String where = framework == null || framework.isEmpty()
                ? "choose the proper location in this project for new files"
                : "choose the proper " + framework + " location for new files";
        return String.join("\n",
                "HOW TO ANSWER (a NetBeans plugin reads your answer and applies it to my files after I review it):",
                "1. For every file you create or change, write the COMPLETE new content of that file in its own fenced code block."
                + " Never partial snippets and never \"... rest unchanged\" comments.",
                "2. The FIRST line inside each code block is the file path relative to the project root, as a comment:",
                "   PHP, JS, TS, CSS, Java: // FILE: app/Http/Controllers/UserController.php   (in PHP files this line comes BEFORE <?php)",
                "   Blade: {{-- FILE: resources/views/users/index.blade.php --}}",
                "   HTML, XML, Vue: <!-- FILE: path -->      SQL: -- FILE: path      others (.env, yaml, sh): # FILE: path",
                "3. Only include files that change. Keep the existing paths of existing files; " + where + ".",
                "4. If you need to see another project file first, answer ONLY with lines \"NEED FILE: path\" (one per file).",
                "5. To delete a file, write a line \"DELETE FILE: path\" outside the code blocks.",
                "6. Commands I should run (artisan, composer, npm...): one per line as \"RUN: command\".",
                "7. Explain the changes briefly outside the code blocks.");
    }

    /** A shorter reminder for follow-up questions in the same chat. */
    public static String rulesReminder() {
        return "Same rules as before: complete file contents in code blocks with the \"FILE: path\" comment as the first line,"
                + " \"NEED FILE: path\" to ask for a file, \"DELETE FILE: path\", \"RUN: command\".";
    }

    /**
     * The full first question of a conversation.
     *
     * @param projectName  shown to Copilot
     * @param framework    "Laravel" or ""
     * @param workingFile  project-relative path of the file being edited (may be "")
     * @param tree         compact project file list (may be "")
     * @param files        files with their content (working file first)
     * @param omitted      related files that did not fit (Copilot may ask for them)
     * @param selection    selected code in the working file (may be "")
     * @param request      what the user asked
     * @param agent        true = file-changing rules; false = plain answer with the files as context
     */
    public static String buildPrompt(String projectName, String framework, String workingFile, String tree,
            List<SentFile> files, List<String> omitted, String selection, String request, boolean agent) {
        StringBuilder b = new StringBuilder();
        b.append(agent ? "I am working on a project in NetBeans and want you to act as my coding agent."
                : "I am working on a project in NetBeans. Use the project files below to answer.");
        b.append("\n\n");
        appendProject(b, projectName, framework, workingFile, tree);
        appendFiles(b, files, omitted);
        if (selection != null && !selection.isBlank()) {
            b.append("Selected code in ").append(workingFile.isEmpty() ? "the working file" : workingFile).append(":\n");
            appendFenced(b, "", selection);
        }
        if (agent) {
            b.append(rules(framework)).append("\n\n");
        }
        b.append("MY REQUEST:\n").append(request.trim());
        return b.toString();
    }

    /** A follow-up question in the same chat: only new/changed files, a short rules reminder, the request. */
    public static String buildFollowUp(String workingFile, List<SentFile> files, List<String> omitted, String selection,
            String request, boolean agent) {
        StringBuilder b = new StringBuilder();
        if (!files.isEmpty() || !omitted.isEmpty()) {
            b.append("Updated or new project files since my last message:\n\n");
            appendFiles(b, files, omitted);
        }
        if (selection != null && !selection.isBlank()) {
            b.append("Selected code in ").append(workingFile.isEmpty() ? "the working file" : workingFile).append(":\n");
            appendFenced(b, "", selection);
        }
        if (agent) {
            b.append(rulesReminder()).append("\n\n");
        }
        b.append("MY REQUEST:\n").append(request.trim());
        return b.toString();
    }

    /** Answer to Copilot's NEED FILE lines: the files, then the original request again. */
    public static String buildNeedReply(List<SentFile> files, List<String> missing, String request) {
        StringBuilder b = new StringBuilder("Here are the files you asked for.\n\n");
        appendFiles(b, files, List.of());
        if (!missing.isEmpty()) {
            b.append("These do not exist in the project: ").append(String.join(", ", missing)).append("\n\n");
        }
        b.append(rulesReminder()).append("\n\nNow answer my request:\n").append(request.trim());
        return b.toString();
    }

    private static void appendProject(StringBuilder b, String projectName, String framework, String workingFile, String tree) {
        b.append("PROJECT: ").append(projectName == null || projectName.isEmpty() ? "(unnamed)" : projectName);
        if (framework != null && !framework.isEmpty()) {
            b.append(" (").append(framework).append(")");
        }
        b.append("\n");
        if (workingFile != null && !workingFile.isEmpty()) {
            b.append("File I am working on: ").append(workingFile).append("\n");
        }
        b.append("\n");
        if (tree != null && !tree.isBlank()) {
            b.append("Project files (paths only):\n").append(tree.strip()).append("\n\n");
        }
    }

    private static void appendFiles(StringBuilder b, List<SentFile> files, List<String> omitted) {
        for (SentFile f : files) {
            b.append("=== FILE: ").append(f.path);
            if (!f.reason.isEmpty()) {
                b.append("  (").append(f.reason).append(")");
            }
            if (f.truncated) {
                b.append("  [only the beginning - too long]");
            }
            b.append(" ===\n");
            appendFenced(b, fenceLanguage(f.path), f.content);
        }
        if (!omitted.isEmpty()) {
            b.append("Related files NOT included (ask with NEED FILE if you need them): ")
                    .append(String.join(", ", omitted)).append("\n\n");
        }
    }

    private static void appendFenced(StringBuilder b, String lang, String content) {
        String fence = content.contains("```") ? "~~~~" : "```";
        b.append(fence).append(lang).append("\n").append(stripEnd(content)).append("\n").append(fence).append("\n\n");
    }

    /** Language tag for a fence, from the file name. */
    public static String fenceLanguage(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.endsWith(".blade.php")) return "blade";
        int dot = p.lastIndexOf('.');
        String ext = dot < 0 ? "" : p.substring(dot + 1);
        switch (ext) {
            case "php": return "php";
            case "js": case "mjs": case "cjs": return "javascript";
            case "ts": return "typescript";
            case "vue": return "vue";
            case "css": return "css";
            case "scss": return "scss";
            case "html": case "htm": return "html";
            case "json": return "json";
            case "xml": return "xml";
            case "sql": return "sql";
            case "java": return "java";
            case "py": return "python";
            case "sh": return "bash";
            case "yml": case "yaml": return "yaml";
            case "md": return "markdown";
            default: return "";
        }
    }

    // ------------------------------------------------------------------ answer

    private static final Pattern MARKER = Pattern.compile(
            "^\\s*(?://+|#+|--|/\\*+|\\{\\{--|<!--|;+|\\*)?\\s*FILE\\s*:\\s*`?([^\\s`]+?)`?\\s*(?:\\*+/|--\\}\\}|-->)?\\s*$",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern NEED = Pattern.compile("(?im)^[\\s>*-]*\\**NEED FILE\\**\\s*:\\s*\\**`?([^\\s`*]+)`?");
    private static final Pattern DELETE = Pattern.compile("(?im)^[\\s>*-]*\\**DELETE FILE\\**\\s*:\\s*\\**`?([^\\s`*]+)`?");
    private static final Pattern RUN = Pattern.compile("(?im)^[\\s>*-]*\\**RUN\\**\\s*:\\s*\\**`?(.+?)`?\\**\\s*$");
    private static final Pattern FENCE = Pattern.compile("(?m)^[ \\t]*(```|~~~)[^\\n]*\\n[\\s\\S]*?\\n[ \\t]*\\1[~`]*[ \\t]*$");
    /** "app/Http/X.php" alone on a line before a block (bold, backticks, "File:" prefix allowed). */
    private static final Pattern PATH_LINE = Pattern.compile(
            "^[\\s#>*-]*(?:\\d+\\.\\s*)?\\**(?:file|path|archivo)?\\s*:?\\s*[*`]*([\\w.@-]+(?:/[\\w.@-]+)*\\.[A-Za-z0-9]+)[*`]*\\s*:?\\s*$",
            Pattern.CASE_INSENSITIVE);

    /**
     * Read an answer.
     *
     * @param text   the whole answer (markdown, from Copilot's "Copy" button)
     * @param blocks the bridge's code blocks (may be empty: then the fences in {@code text} are used)
     */
    public static Reply parse(String text, List<Block> blocks) {
        String t = text == null ? "" : text.replace("\r\n", "\n");
        List<Block> bl = blocks == null || blocks.isEmpty() ? CodeText.extractFencedBlocks(t) : blocks;
        // Copilot's copied answer may hold the code WITHOUT fences: cut every block's code out as well
        String outside = FENCE.matcher(t).replaceAll("\n");
        for (Block b : bl) {
            outside = removeCode(outside, b.code);
        }

        Map<String, FileChange> byPath = new LinkedHashMap<>();
        List<FileChange> unassigned = new ArrayList<>();
        for (Block b : bl) {
            String code = b.code.replace("\r\n", "\n");
            String raw = null;
            String[] lines = code.split("\n", -1);
            int checked = 0;
            for (int k = 0; k < lines.length && checked < 3; k++) {
                if (lines[k].isBlank()) {
                    continue;
                }
                checked++;
                Matcher m = MARKER.matcher(lines[k]);
                if (m.matches()) {
                    raw = m.group(1);
                    code = removeLine(lines, k);
                    break;
                }
            }
            if (raw == null) {
                raw = pathBefore(t, b.code);
            }
            String path = raw == null ? null : safePath(raw);
            FileChange c = new FileChange(path, trimTrailingBlankLines(code), b.language,
                    raw != null && path == null ? raw : null);
            if (path != null) {
                byPath.put(path, c); // a later block for the same file wins
            } else {
                unassigned.add(c);
            }
        }
        List<FileChange> changes = new ArrayList<>(byPath.values());
        changes.addAll(unassigned);

        List<String> need = paths(NEED, outside);
        List<String> del = paths(DELETE, outside);
        Set<String> cmds = new LinkedHashSet<>();
        Matcher m = RUN.matcher(outside);
        while (m.find()) {
            String c = m.group(1).trim();
            if (!c.isEmpty()) {
                cmds.add(c);
            }
        }
        String explanation = outside.replaceAll("(?im)^[\\s>*-]*\\**(NEED FILE|DELETE FILE|RUN)\\**\\s*:.*$", "")
                .replaceAll("\n{3,}", "\n\n").strip();
        return new Reply(t, explanation, changes, need, del, new ArrayList<>(cmds));
    }

    private static List<String> paths(Pattern p, String text) {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = p.matcher(text);
        while (m.find()) {
            String s = safePath(m.group(1));
            if (s != null) {
                out.add(s);
            }
        }
        return new ArrayList<>(out);
    }

    /** A path written on the line(s) just before the block's fence in the answer text, or null. */
    static String pathBefore(String text, String code) {
        String probe = firstNonBlankLine(code);
        if (probe.isEmpty()) {
            return null;
        }
        int at = text.indexOf(probe);
        if (at < 0) {
            return null;
        }
        int lineStart = text.lastIndexOf('\n', at - 1) + 1;          // first code line
        if (lineStart <= 0) {
            return null;
        }
        int fenceStart = text.lastIndexOf('\n', lineStart - 2) + 1;  // the ``` line
        String fenceLine = text.substring(fenceStart, lineStart - 1).trim();
        if (!fenceLine.startsWith("```") && !fenceLine.startsWith("~~~")) {
            return null;
        }
        String[] lines = text.substring(0, fenceStart).split("\n");
        int seen = 0;
        for (int k = lines.length - 1; k >= 0 && seen < 2; k--) {
            if (lines[k].isBlank()) {
                continue;
            }
            seen++;
            Matcher m = PATH_LINE.matcher(lines[k]);
            if (m.matches() && m.group(1).contains("/")) {
                return m.group(1);
            }
        }
        return null;
    }

    /**
     * A safe project-relative path ('/' separators, no "..", not absolute, no drive or scheme), or null.
     */
    public static String safePath(String raw) {
        if (raw == null) {
            return null;
        }
        String p = raw.trim().replace('\\', '/');
        while (p.startsWith("./")) {
            p = p.substring(2);
        }
        if (p.isEmpty() || p.startsWith("/") || p.contains(":") || p.endsWith("/") || p.contains("//")) {
            return null;
        }
        for (char ch : p.toCharArray()) {
            if (ch < 32 || ch == '<' || ch == '>' || ch == '"' || ch == '|' || ch == '?' || ch == '*') {
                return null;
            }
        }
        for (String seg : p.split("/")) {
            if (seg.equals("..") || seg.equals(".") || seg.isBlank()) {
                return null;
            }
        }
        return p;
    }

    /**
     * Why a full replacement of {@code oldText} by {@code newText} looks like a partial answer, or null.
     */
    public static String partialWarning(String oldText, String newText) {
        if (oldText == null) {
            return null;
        }
        String n = newText == null ? "" : newText;
        Matcher m = Pattern.compile("(?im)^\\s*(?://|#|/\\*|\\{\\{--|<!--)?\\s*\\.\\.\\.\\s*(?:\\(?\\s*)?(?:rest|existing|other|remaining|keep|unchanged|same|previous|resto|el resto)\\b")
                .matcher(n);
        if (m.find() || n.matches("(?s).*(?:rest of (?:the )?(?:code|file|methods)|existing code|remains unchanged|unchanged code).*")) {
            return "looks partial (has a \"rest unchanged\" comment)";
        }
        int oldLines = oldText.split("\n", -1).length;
        int newLines = n.split("\n", -1).length;
        if (oldLines >= 20 && newLines < oldLines * 0.4) {
            return "much shorter than the current file (" + newLines + " vs " + oldLines + " lines) - may be partial";
        }
        return null;
    }

    // ------------------------------------------------------------------ helpers

    /**
     * {@code text} without the block's code: the exact code, or else the lines from the code's first
     * non-blank line to its last non-blank line (whitespace may differ in the copied text).
     */
    static String removeCode(String text, String code) {
        String c = code.replace("\r\n", "\n").strip();
        if (c.isEmpty()) {
            return text;
        }
        int at = text.indexOf(c);
        if (at >= 0) {
            return text.substring(0, at) + "\n" + text.substring(at + c.length());
        }
        String[] lines = c.split("\n");
        String first = lines[0].strip();
        String last = lines[lines.length - 1].strip();
        String[] tl = text.split("\n", -1);
        for (int i = 0; i < tl.length; i++) {
            if (!tl[i].strip().equals(first)) {
                continue;
            }
            int limit = Math.min(tl.length, i + lines.length + 20);
            for (int j = i + Math.max(0, lines.length - 1 - 5); j < limit; j++) {
                if (j >= i && tl[j].strip().equals(last)) {
                    StringBuilder b = new StringBuilder();
                    for (int k = 0; k < tl.length; k++) {
                        if (k < i || k > j) {
                            b.append(tl[k]).append('\n');
                        }
                    }
                    return b.toString();
                }
            }
        }
        return text;
    }

    /** The lines without line {@code k}; leading blank lines are dropped when the marker came first. */
    private static String removeLine(String[] lines, int k) {
        List<String> keep = new ArrayList<>();
        for (int i = 0; i < lines.length; i++) {
            if (i != k) {
                keep.add(lines[i]);
            }
        }
        while (!keep.isEmpty() && keep.get(0).isBlank()) {
            keep.remove(0);
        }
        return String.join("\n", keep);
    }

    private static String trimTrailingBlankLines(String s) {
        int e = s.length();
        while (e > 0 && (s.charAt(e - 1) == '\n' || s.charAt(e - 1) == ' ' || s.charAt(e - 1) == '\t')) {
            e--;
        }
        return s.substring(0, e) + (e > 0 ? "\n" : "");
    }

    private static String firstNonBlankLine(String s) {
        for (String l : s.split("\n")) {
            if (!l.isBlank()) {
                return l;
            }
        }
        return "";
    }

    private static String stripEnd(String s) {
        int e = s.length();
        while (e > 0 && Character.isWhitespace(s.charAt(e - 1))) {
            e--;
        }
        return s.substring(0, e);
    }
}
