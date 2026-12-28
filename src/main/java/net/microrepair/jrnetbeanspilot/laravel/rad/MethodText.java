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

import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.14.0: one function of a PHP class as text, for the API function editor: from its doc comment (when it has one
 * right above it) to its closing brace. Putting the edited text back checks that the file did not change meanwhile
 * (the old text must still be there, exactly) and that the new text is one complete function.
 */
public final class MethodText {

    /** Where a function is in a file. */
    public static final class Part {
        public final int start;
        public final int end;
        public final String text;
        /** 1-based line of the part's first line. */
        public final int line;

        Part(int start, int end, String text, int line) {
            this.start = start;
            this.end = end;
            this.text = text;
            this.line = line;
        }
    }

    private MethodText() {
    }

    /** The function of this name with its doc comment (whole lines), or null. */
    public static Part find(String php, String name) {
        PhpSource.Method m = PhpSource.method(PhpSource.methods(php), name);
        if (m == null) {
            return null;
        }
        int from = m.start;
        int docEnd = php.lastIndexOf("*/", m.start);
        if (docEnd >= 0 && php.substring(docEnd + 2, m.start).isBlank()) {
            int docStart = php.lastIndexOf("/**", docEnd);
            if (docStart >= 0 && !php.substring(docStart, docEnd).contains("}")) {
                from = docStart;
            }
        }
        int start = php.lastIndexOf('\n', from - 1) + 1;
        if (!php.substring(start, from).isBlank()) {
            start = from;
        }
        int end = m.bodyEnd + 1;
        return new Part(start, end, php.substring(start, end), PhpSource.lineOf(php, start));
    }

    private static final Pattern FUNCTION = Pattern.compile("(?m)^[ \\t]*(?:(?:public|protected|private|static|final|abstract)\\s+)*function\\s+&?\\s*(\\w+)\\s*\\(");

    /** A problem of an edited function ("" when it is fine): it must be exactly one complete function. */
    public static String check(String function) {
        String code = PhpSource.code(function);
        Matcher m = FUNCTION.matcher(code);
        if (!m.find()) {
            return "The text must hold the function (public function name(...) { ... }).";
        }
        List<PhpSource.Method> methods = PhpSource.methods(function);
        if (methods.isEmpty()) {
            return "The function is not complete: a bracket { } or ( ) is missing.";
        }
        if (methods.size() > 1) {
            return "Keep one function here: add other functions with the editor of the file.";
        }
        PhpSource.Method f = methods.get(0);
        String after = code.substring(f.bodyEnd + 1).strip();
        String before = code.substring(0, f.start).strip();
        if (!after.isEmpty()) {
            return "There is text after the function's closing brace: " + shorten(after);
        }
        if (!before.isEmpty()) {
            return "There is code before the function (only its doc comment can be there): " + shorten(before);
        }
        int depth = 0;
        for (int i = 0; i < code.length(); i++) {
            char c = code.charAt(i);
            if (c == '\'' || c == '"' || c == '`') {
                i = PhpSource.stringEnd(code, i);
            } else if (c == '{') {
                depth++;
            } else if (c == '}') {
                depth--;
            }
        }
        if (depth != 0) {
            return "The brackets { } do not match.";
        }
        return "";
    }

    /** The name of the function in an edited text ("" when none). */
    public static String nameOf(String function) {
        Matcher m = FUNCTION.matcher(PhpSource.code(function));
        return m.find() ? m.group(1) : "";
    }

    /**
     * The file with the function replaced. {@code oldText}: the function as it was read; when the file no longer has
     * it exactly, IllegalStateException (the file was changed meanwhile: read it again).
     */
    public static String replace(String php, String name, String oldText, String newText) {
        String problem = check(newText);
        if (!problem.isEmpty()) {
            throw new IllegalArgumentException(problem);
        }
        String nl = php.contains("\r\n") ? "\r\n" : "\n";
        String clean = newText.replace("\r\n", "\n").replaceAll("[ \\t]+\\n", "\n").replaceAll("\\s+$", "");
        Part now = find(php, name);
        if (now == null || !now.text.replace("\r\n", "\n").equals(oldText.replace("\r\n", "\n"))) {
            throw new IllegalStateException("The function " + name + "() changed in the file since it was opened here: open it again.");
        }
        String renamed = nameOf(clean);
        if (!renamed.equalsIgnoreCase(name) && PhpSource.method(PhpSource.methods(php), renamed) != null) {
            throw new IllegalArgumentException("The class already has a function " + renamed + "().");
        }
        return php.substring(0, now.start) + clean.replace("\n", nl) + php.substring(now.end);
    }

    private static String shorten(String s) {
        String one = s.replaceAll("\\s+", " ");
        return one.length() > 60 ? one.substring(0, 57) + "..." : one;
    }
}
