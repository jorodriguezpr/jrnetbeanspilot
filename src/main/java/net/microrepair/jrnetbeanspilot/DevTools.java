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

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * The outside tools the agent uses, always for reading or on the user's click: php -l, git, artisan
 * route:list. No NetBeans API (unit tested in DevToolsTest). Never call on the EDT.
 */
public final class DevTools {

    private DevTools() {
    }

    /** Exit code and the merged output of a command. */
    public static final class Result {
        public final int exit;
        public final String output;

        Result(int exit, String output) {
            this.exit = exit;
            this.output = output;
        }

        public boolean ok() {
            return exit == 0;
        }
    }

    /** Run a command in {@code dir}; exit -1 when it could not start or timed out. */
    public static Result run(List<String> cmd, Path dir, int timeoutSec) {
        try {
            ProcessBuilder pb = new ProcessBuilder(cmd).redirectErrorStream(true);
            if (dir != null) {
                pb.directory(dir.toFile());
            }
            Process p = pb.start();
            p.getOutputStream().close();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            Thread reader = new Thread(() -> {
                try (InputStream in = p.getInputStream()) {
                    in.transferTo(out);
                } catch (IOException ignored) {
                }
            }, "jrnetbeanspilot-tool");
            reader.setDaemon(true);
            reader.start();
            if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) {
                p.descendants().forEach(ProcessHandle::destroyForcibly);
                p.destroyForcibly();
                return new Result(-1, "timed out after " + timeoutSec + " s: " + String.join(" ", cmd));
            }
            reader.join(2000);
            return new Result(p.exitValue(), out.toString(StandardCharsets.UTF_8).replace("\r\n", "\n").strip());
        } catch (IOException e) {
            return new Result(-1, "could not run " + cmd.get(0) + ": " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return new Result(-1, "interrupted");
        }
    }

    // ------------------------------------------------------------------ PHP

    /** php -l: null when the file is fine (or is not a plain PHP file), else the error text. */
    public static String phpLint(String php, Path file) {
        String name = file.getFileName().toString().toLowerCase();
        if (!name.endsWith(".php") || name.endsWith(".blade.php")) {
            return null;
        }
        Result r = run(List.of(php, "-l", file.toString()), file.getParent(), 30);
        if (r.ok()) {
            return null;
        }
        if (r.exit == -1) {
            return "php -l could not run (" + r.output + "). Set the PHP path in Tools > Options > Copilot App.";
        }
        return r.output.replace("Errors parsing " + file, "").strip();
    }

    /**
     * Problems in the changed files: php -l errors, and Blade files whose @if/@foreach/@section... are not
     * closed. Returns "path: problem" lines; empty when all is fine.
     */
    public static List<String> check(String php, Path root, List<String> files) {
        List<String> out = new ArrayList<>();
        boolean phpMissing = false;
        for (String f : files) {
            Path p = root.resolve(f);
            if (!Files.isRegularFile(p)) {
                continue;
            }
            if (f.endsWith(".blade.php")) {
                try {
                    String b = bladeBalance(Files.readString(p, StandardCharsets.UTF_8));
                    if (b != null) {
                        out.add(f + ": " + b);
                    }
                } catch (IOException ignored) {
                }
                continue;
            }
            if (phpMissing) {
                continue;
            }
            String e = phpLint(php, p);
            if (e != null) {
                if (e.startsWith("php -l could not run")) {
                    phpMissing = true;
                }
                out.add(f + ": " + e);
            }
        }
        return out;
    }

    private static final String[][] BLADE_PAIRS = {
        {"if", "endif"}, {"foreach", "endforeach"}, {"for", "endfor"}, {"forelse", "endforelse"}, {"while", "endwhile"},
        {"unless", "endunless"}, {"isset", "endisset"}, {"auth", "endauth"}, {"guest", "endguest"}, {"switch", "endswitch"},
        {"push", "endpush"}, {"once", "endonce"}, {"php", "endphp"}, {"verbatim", "endverbatim"}, {"can", "endcan"},
        {"env", "endenv"}, {"production", "endproduction"}, {"error", "enderror"}, {"component", "endcomponent"},
    };

    /** A Blade file's first unbalanced directive pair, or null. Inline "@section('x', 'y')" is ignored. */
    public static String bladeBalance(String text) {
        String t = text.replaceAll("(?s)\\{\\{--.*?--\\}\\}", "").replaceAll("(?s)@verbatim.*?@endverbatim", "");
        for (String[] pair : BLADE_PAIRS) {
            if (pair[0].equals("verbatim")) {
                continue;
            }
            int open = count(t, "(?<![\\w@])@" + pair[0] + "(?![\\w])" + (pair[0].equals("php") ? "(?!\\s*\\()" : ""));
            int close = count(t, "(?<![\\w@])@" + pair[1] + "(?![\\w])");
            if (open != close) {
                return "@" + pair[0] + " opened " + open + " times but @" + pair[1] + " closed " + close + " times";
            }
        }
        int sections = count(t, "@section\\s*\\(\\s*['\"][^'\"]+['\"]\\s*\\)");
        int ends = count(t, "@(?:endsection|show|stop|append|overwrite)(?![\\w])");
        if (sections != ends) {
            return "@section opened " + sections + " times but closed (@endsection/@show/@stop) " + ends + " times";
        }
        return null;
    }

    private static int count(String text, String regex) {
        java.util.regex.Matcher m = java.util.regex.Pattern.compile(regex).matcher(text);
        int n = 0;
        while (m.find()) {
            n++;
        }
        return n;
    }

    // ------------------------------------------------------------------ Laravel

    /** php artisan route:list as compact lines (METHOD uri name action), or an error text starting "!". */
    @SuppressWarnings("unchecked")
    public static String artisanRoutes(String php, Path root) {
        Result r = run(List.of(php, "artisan", "route:list", "--json", "--no-ansi"), root, 60);
        if (!r.ok()) {
            return "!" + r.output;
        }
        String out = r.output;
        int start = out.indexOf('[');
        if (start < 0) {
            return "!no route list in the output";
        }
        try {
            Object v = Json.parse(out.substring(start));
            StringBuilder b = new StringBuilder();
            for (Object o : (List<Object>) v) {
                Map<String, Object> m = (Map<String, Object>) o;
                String method = String.valueOf(m.get("method")).replace("|HEAD", "");
                String uri = String.valueOf(m.get("uri"));
                if (uri.startsWith("_ignition") || uri.startsWith("_debugbar") || uri.startsWith("telescope")
                        || uri.startsWith("sanctum/") || uri.startsWith("livewire/") || uri.equals("up")) {
                    continue;
                }
                Object name = m.get("name");
                String action = String.valueOf(m.get("action")).replace("App\\Http\\Controllers\\", "");
                b.append(method).append(' ').append(uri);
                if (name != null && !"null".equals(String.valueOf(name))) {
                    b.append("  name=").append(name);
                }
                b.append("  -> ").append(action).append('\n');
            }
            return b.toString();
        } catch (RuntimeException e) {
            return "!could not read the route list: " + e.getMessage();
        }
    }

    // ------------------------------------------------------------------ git

    public static boolean isGitRepo(Path root) {
        return Files.exists(root.resolve(".git"));
    }

    /**
     * Save the current state as a stash entry WITHOUT touching the working tree (git stash create + store).
     * Untracked files are not in it. Returns a description, or an error text starting with "!".
     */
    public static String gitCheckpoint(Path root, String message) {
        Result c = run(List.of("git", "stash", "create", message), root, 60);
        if (!c.ok()) {
            return "!" + c.output;
        }
        // the output may also hold warnings (line endings...): take the commit id
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(?m)^([0-9a-f]{40})\\s*$").matcher(c.output);
        String sha = "";
        while (m.find()) {
            sha = m.group(1);
        }
        if (sha.isEmpty()) {
            Result h = run(List.of("git", "rev-parse", "--short", "HEAD"), root, 30);
            return h.ok() ? "no uncommitted changes; the last commit " + h.output.strip() + " is the checkpoint" : "!" + h.output;
        }
        Result s = run(List.of("git", "stash", "store", "-m", message, sha), root, 60);
        return s.ok() ? "saved as git stash " + sha.substring(0, Math.min(10, sha.length())) + " (git stash list)" : "!" + s.output;
    }

    /** Uncommitted changes (tracked files) plus the names of new files, at most {@code maxChars}. */
    public static String gitDiff(Path root, int maxChars) {
        Result d = run(List.of("git", "--no-pager", "diff", "HEAD", "--no-color", "--no-ext-diff"), root, 60);
        Result u = run(List.of("git", "ls-files", "--others", "--exclude-standard"), root, 60);
        if (!d.ok()) {
            return "!" + d.output;
        }
        String diff = d.output;
        if (diff.length() > maxChars) {
            diff = diff.substring(0, maxChars) + "\n... (diff cut: too long)";
        }
        String untracked = u.ok() ? u.output.strip() : "";
        return diff + (untracked.isEmpty() ? "" : "\n\nNew files not yet in git:\n" + untracked);
    }

    /** git add -A + git commit with the message (as the user's own git identity). */
    public static Result gitCommit(Path root, String message) {
        Result a = run(List.of("git", "add", "-A"), root, 120);
        if (!a.ok()) {
            return a;
        }
        try {
            Path f = Files.createTempFile("jrpilot-commit", ".txt");
            try {
                Files.writeString(f, message.strip() + "\n", StandardCharsets.UTF_8);
                return run(List.of("git", "commit", "-F", f.toString()), root, 120);
            } finally {
                Files.deleteIfExists(f);
            }
        } catch (IOException e) {
            return new Result(-1, e.getMessage());
        }
    }
}
