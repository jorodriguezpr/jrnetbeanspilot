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

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.12.0: small readers for PHP source text, by rules (no PHP is run): comments blanked out with their offsets kept,
 * matching brackets past strings and comments, the methods of a class with their bodies, the string values of its
 * properties, its namespace and imports, and the parts of a PHP string expression.
 */
public final class PhpSource {

    private PhpSource() {
    }

    /** One method of a class. */
    public static final class Method {
        public final String name;
        public final String visibility;
        /** Offset of the "function" line's first character, of the body's '{' and of its '}'. */
        public final int start;
        public final int bodyStart;
        public final int bodyEnd;
        public final int line;
        public final String params;

        Method(String name, String visibility, int start, int bodyStart, int bodyEnd, int line, String params) {
            this.name = name;
            this.visibility = visibility;
            this.start = start;
            this.bodyStart = bodyStart;
            this.bodyEnd = bodyEnd;
            this.line = line;
            this.params = params;
        }
    }

    /** The text with comments (//, #, /* *&#47;) replaced by spaces; strings, offsets and line breaks are kept. */
    public static String code(String s) {
        StringBuilder b = new StringBuilder(s);
        int n = s.length();
        int i = 0;
        while (i < n) {
            char c = s.charAt(i);
            if (c == '\'' || c == '"') {
                i = stringEnd(s, i) + 1;
            } else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '*') {
                int e = s.indexOf("*/", i + 2);
                e = e < 0 ? n : e + 2;
                blank(b, i, e);
                i = e;
            } else if (c == '/' && i + 1 < n && s.charAt(i + 1) == '/' || c == '#' && (i + 1 >= n || s.charAt(i + 1) != '[')) {
                int e = i;
                while (e < n && s.charAt(e) != '\n' && !s.startsWith("?>", e)) {
                    e++;
                }
                blank(b, i, e);
                i = e;
            } else {
                i++;
            }
        }
        return b.toString();
    }

    private static void blank(StringBuilder b, int from, int to) {
        for (int k = from; k < to && k < b.length(); k++) {
            if (b.charAt(k) != '\n' && b.charAt(k) != '\r') {
                b.setCharAt(k, ' ');
            }
        }
    }

    /** The offset of the quote that closes the string starting at {@code start} (or the text's last offset). */
    public static int stringEnd(String s, int start) {
        char q = s.charAt(start);
        for (int i = start + 1; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\\') {
                i++;
            } else if (c == q) {
                return i;
            }
        }
        return s.length() - 1;
    }

    /** The offset of the bracket that closes the one at {@code open} ((, [ or {), past strings; -1 when none. */
    public static int matching(String s, int open) {
        char o = s.charAt(open);
        char c = o == '(' ? ')' : o == '[' ? ']' : '}';
        int depth = 0;
        for (int i = open; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\'' || ch == '"' || ch == '`') {
                i = stringEnd(s, i);
            } else if (ch == o) {
                depth++;
            } else if (ch == c) {
                depth--;
                if (depth == 0) {
                    return i;
                }
            }
        }
        return -1;
    }

    /** 1-based line of an offset. */
    public static int lineOf(String s, int offset) {
        int line = 1;
        for (int i = 0; i < offset && i < s.length(); i++) {
            if (s.charAt(i) == '\n') {
                line++;
            }
        }
        return line;
    }

    /** Offset of the first character of a 1-based line (the text's length when it has fewer lines). */
    public static int lineStart(String s, int line) {
        int at = 0;
        for (int l = 1; l < line; l++) {
            int nl = s.indexOf('\n', at);
            if (nl < 0) {
                return s.length();
            }
            at = nl + 1;
        }
        return at;
    }

    private static final Pattern FUNCTION = Pattern.compile("(?m)^[ \\t]*((?:(?:public|protected|private|static|final|abstract)"
            + "\\s+)*)function\\s+&?\\s*(\\w+)\\s*\\(");

    /** The methods of the class text (abstract ones, without a body, are left out). */
    public static List<Method> methods(String php) {
        String c = code(php);
        List<Method> out = new ArrayList<>();
        Matcher m = FUNCTION.matcher(c);
        int from = 0;
        while (m.find(from)) {
            int paren = m.end() - 1;
            int close = matching(c, paren);
            if (close < 0) {
                break;
            }
            int brace = close + 1;
            while (brace < c.length() && c.charAt(brace) != '{' && c.charAt(brace) != ';') {
                brace++;
            }
            if (brace >= c.length() || c.charAt(brace) == ';') {
                from = Math.min(c.length(), brace + 1);
                continue;
            }
            int end = matching(c, brace);
            if (end < 0) {
                break;
            }
            String mods = m.group(1);
            String vis = mods.contains("private") ? "private" : mods.contains("protected") ? "protected" : "public";
            out.add(new Method(m.group(2), vis, m.start(), brace, end, lineOf(php, m.start(2)), php.substring(paren + 1, close)));
            from = end + 1;
        }
        return out;
    }

    /** The method of this name (any case, as PHP), or null. */
    public static Method method(List<Method> methods, String name) {
        for (Method m : methods) {
            if (m.name.equalsIgnoreCase(name)) {
                return m;
            }
        }
        return null;
    }

    private static final Pattern PROP = Pattern.compile("(?:public|protected|private|var)\\s+(?:static\\s+)?(?:\\??[\\w\\\\]+\\s+)?"
            + "\\$(\\w+)\\s*=\\s*(['\"])((?:[^'\"\\\\]|\\\\.)*)\\2\\s*;");
    private static final Pattern ASSIGN = Pattern.compile("\\$this\\s*->\\s*(\\w+)\\s*=\\s*(['\"])((?:[^'\"\\\\]|\\\\.)*)\\2\\s*;");
    private static final Pattern CONST = Pattern.compile("const\\s+(\\w+)\\s*=\\s*(['\"])((?:[^'\"\\\\]|\\\\.)*)\\2\\s*;");

    /**
     * The string values the class gives its properties and constants: {@code protected $table = 'orders';},
     * {@code $this->status = 'Open';} (in the constructor or anywhere, the first one counts), {@code const OPEN = 'Open';}
     * (as "self::OPEN" and "static::OPEN").
     */
    public static Map<String, String> strings(String php) {
        String c = code(php);
        Map<String, String> out = new LinkedHashMap<>();
        Matcher p = PROP.matcher(c);
        while (p.find()) {
            out.putIfAbsent(p.group(1), unescape(p.group(3)));
        }
        Matcher a = ASSIGN.matcher(c);
        while (a.find()) {
            out.putIfAbsent(a.group(1), unescape(a.group(3)));
        }
        Matcher k = CONST.matcher(c);
        while (k.find()) {
            out.putIfAbsent("self::" + k.group(1), unescape(k.group(3)));
            out.putIfAbsent("static::" + k.group(1), unescape(k.group(3)));
        }
        return out;
    }

    static String unescape(String s) {
        return s.replace("\\'", "'").replace("\\\"", "\"").replace("\\\\", "\\");
    }

    private static final Pattern NAMESPACE = Pattern.compile("(?m)^\\s*namespace\\s+([\\w\\\\]+)\\s*;");
    private static final Pattern USE = Pattern.compile("(?m)^\\s*use\\s+([\\w\\\\]+)(?:\\s+as\\s+(\\w+))?\\s*;");
    private static final Pattern CLASS = Pattern.compile("(?m)^\\s*(?:final\\s+|abstract\\s+|readonly\\s+)*class\\s+(\\w+)");

    public static String namespace(String php) {
        Matcher m = NAMESPACE.matcher(php);
        return m.find() ? m.group(1) : "";
    }

    /** The short class name declared in the text, or "". */
    public static String className(String php) {
        Matcher m = CLASS.matcher(code(php));
        return m.find() ? m.group(1) : "";
    }

    /** Imported class: short name (or alias) -> full name. */
    public static Map<String, String> uses(String php) {
        Map<String, String> out = new LinkedHashMap<>();
        Matcher m = USE.matcher(php);
        while (m.find()) {
            String full = m.group(1).replaceFirst("^\\\\", "");
            out.put(m.group(2) != null ? m.group(2) : full.replaceFirst("^.*\\\\", ""), full);
        }
        return out;
    }

    /**
     * The value of a PHP expression made of string literals, known properties ($this->x), constants and '.'
     * joins; a part that is not known becomes {@code unknown}. Returns null when nothing in it is a string.
     */
    public static String value(String expr, Map<String, String> known, String unknown) {
        StringBuilder b = new StringBuilder();
        boolean any = false;
        String e = expr.strip();
        int i = 0;
        while (i < e.length()) {
            char c = e.charAt(i);
            if (Character.isWhitespace(c) || c == '.') {
                i++;
                continue;
            }
            if (c == '\'' || c == '"') {
                int end = stringEnd(e, i);
                String lit = e.substring(i + 1, end);
                if (c == '"') {
                    lit = interpolate(lit, known, unknown);
                }
                b.append(unescape(lit));
                any = true;
                i = end + 1;
                continue;
            }
            int j = i;
            int depth = 0;
            while (j < e.length()) {
                char d = e.charAt(j);
                if (d == '(' || d == '[') {
                    depth++;
                } else if (d == ')' || d == ']') {
                    depth--;
                } else if (d == '\'' || d == '"') {
                    j = stringEnd(e, j);
                } else if (depth == 0 && (d == '.' && (j + 1 >= e.length() || !Character.isDigit(e.charAt(j + 1)))
                        || Character.isWhitespace(d))) {
                    break;
                }
                j++;
            }
            String part = e.substring(i, j).strip();
            String v = known == null ? null : known.get(part.replaceFirst("^\\$this\\s*->\\s*", "").replaceFirst("^\\$", ""));
            if (v == null && known != null && part.matches("(?:self|static)::\\w+")) {
                v = known.get(part);
            }
            if (v != null && (part.startsWith("$this") || part.contains("::"))) {
                b.append(v);
                any = true;
            } else {
                b.append(unknown);
            }
            i = Math.max(j, i + 1);
        }
        return any ? b.toString() : null;
    }

    private static String interpolate(String lit, Map<String, String> known, String unknown) {
        Matcher m = Pattern.compile("\\{?\\$this->(\\w+)\\}?|\\{?\\$\\w+(?:->\\w+|\\[[^\\]]*\\])*\\}?").matcher(lit);
        StringBuilder b = new StringBuilder();
        while (m.find()) {
            String v = m.group(1) != null && known != null ? known.get(m.group(1)) : null;
            m.appendReplacement(b, Matcher.quoteReplacement(v != null ? v : unknown));
        }
        m.appendTail(b);
        return b.toString();
    }

    /** The arguments of a call between {@code open} (its '(') and the matching ')', split at top-level commas. */
    public static List<String> args(String s, int open) {
        List<String> out = new ArrayList<>();
        int close = matching(s, open);
        if (close < 0) {
            return out;
        }
        int depth = 0;
        int from = open + 1;
        for (int i = open + 1; i < close; i++) {
            char c = s.charAt(i);
            if (c == '\'' || c == '"' || c == '`') {
                i = stringEnd(s, i);
            } else if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            } else if (c == ',' && depth == 0) {
                out.add(s.substring(from, i).strip());
                from = i + 1;
            }
        }
        String last = s.substring(from, close).strip();
        if (!last.isEmpty() || !out.isEmpty()) {
            out.add(last);
        }
        return out;
    }

    /** The literal string of an argument ('x' or "x" alone), or null. */
    public static String literal(String arg) {
        String a = arg == null ? "" : arg.strip();
        if (a.length() >= 2 && (a.charAt(0) == '\'' || a.charAt(0) == '"') && stringEnd(a, 0) == a.length() - 1) {
            String v = a.substring(1, a.length() - 1);
            return a.charAt(0) == '"' && v.contains("$") ? null : unescape(v);
        }
        return null;
    }

    /**
     * The top-level entries of an array literal ({@code ['a' => 1, 'b' => $x]} or {@code array(...)}): key (or "" when
     * the entry has none) -> value text. Null when the text is not an array literal.
     */
    public static List<String[]> arrayEntries(String arr) {
        String a = arr == null ? "" : arr.strip();
        int open;
        if (a.startsWith("[")) {
            open = 0;
        } else if (a.matches("(?is)array\\s*\\(.*")) {
            open = a.indexOf('(');
        } else {
            return null;
        }
        if (matching(a, open) != a.length() - 1) {
            return null;
        }
        String inner = a.charAt(open) == '[' ? "(" + a.substring(1, a.length() - 1) + ")" : a.substring(open);
        List<String[]> out = new ArrayList<>();
        for (String part : args(inner, 0)) {
            if (part.isEmpty()) {
                continue;
            }
            int arrow = topLevel(part, "=>");
            if (arrow < 0) {
                out.add(new String[] {"", part});
            } else {
                out.add(new String[] {part.substring(0, arrow).strip(), part.substring(arrow + 2).strip()});
            }
        }
        return out;
    }

    /** Offset of {@code token} outside strings and brackets, or -1. */
    static int topLevel(String s, String token) {
        int depth = 0;
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\'' || c == '"' || c == '`') {
                i = stringEnd(s, i);
            } else if (c == '(' || c == '[' || c == '{') {
                depth++;
            } else if (c == ')' || c == ']' || c == '}') {
                depth--;
            } else if (depth == 0 && s.startsWith(token, i)) {
                return i;
            }
        }
        return -1;
    }

    /** The indentation unit of a PHP file: a tab or the smallest run of leading spaces (4 when not known). */
    public static String indentUnit(String php) {
        int tabs = 0;
        int spaces = 0;
        int min = 99;
        for (String l : php.split("\n")) {
            if (l.startsWith("\t")) {
                tabs++;
            } else if (l.startsWith(" ") && !l.isBlank() && !l.stripLeading().startsWith("*")) {
                spaces++;
                int n = l.length() - l.stripLeading().length();
                min = Math.min(min, n);
            }
        }
        if (tabs > spaces) {
            return "\t";
        }
        return " ".repeat(min == 99 || min < 2 ? 4 : min);
    }

    /** The line break of a text: "\r\n" when it has any, else "\n". */
    public static String newline(String text) {
        return text.contains("\r\n") ? "\r\n" : "\n";
    }
}
