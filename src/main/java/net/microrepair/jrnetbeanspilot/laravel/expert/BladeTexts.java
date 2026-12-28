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

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 0.18.0: the visible texts of a Blade view that are not translated yet (the words between tags, and the placeholder,
 * title, alt and aria-label of elements), and the view with each one put in {{ __('...') }}. Expressions, directives,
 * comments, scripts, styles, code blocks and components' attributes are left alone.
 */
public final class BladeTexts {

    /** One text: where it is in the file and its key (the text with its spaces made single). */
    public static final class Hit {
        public final int start;
        public final int end;
        public final String key;
        /** True for an attribute's value (it is replaced inside its quotes). */
        public final boolean attribute;

        Hit(int start, int end, String key, boolean attribute) {
            this.start = start;
            this.end = end;
            this.key = key;
            this.attribute = attribute;
        }
    }

    private static final Set<String> RAW = Set.of("script", "style", "textarea", "pre", "code", "svg");
    private static final Pattern ATTR = Pattern.compile("(?i)\\s(placeholder|title|alt|aria-label)\\s*=\\s*(\"([^\"]*)\"|'([^']*)')");
    private static final Pattern LETTER = Pattern.compile("\\p{L}{2,}|\\p{L}\\s*\\p{L}");

    private BladeTexts() {
    }

    public static List<Hit> scan(String text) {
        List<Hit> hits = new ArrayList<>();
        int n = text.length();
        int i = 0;
        int run = 0;
        while (i < n) {
            int skip = skipAt(text, i);
            if (skip > i) {
                flush(text, run, i, hits);
                i = skip;
                run = i;
                continue;
            }
            char c = text.charAt(i);
            if (c == '<' && i + 1 < n && (Character.isLetter(text.charAt(i + 1)) || text.charAt(i + 1) == '/' || text.charAt(i + 1) == '!')) {
                flush(text, run, i, hits);
                int end = tagEnd(text, i);
                if (end < 0) {
                    return hits;
                }
                Matcher name = Pattern.compile("^</?([A-Za-z][\\w:.-]*)").matcher(text.substring(i, Math.min(n, i + 60)));
                String tag = name.find() ? name.group(1).toLowerCase(Locale.ROOT) : "";
                boolean closing = text.charAt(i + 1) == '/';
                if (!closing && !tag.startsWith("x-") && !tag.contains(":") && !tag.startsWith("livewire")) {
                    attributes(text, i, end, hits);
                }
                i = end;
                if (!closing && RAW.contains(tag) && text.charAt(end - 2) != '/') {
                    Matcher close = Pattern.compile("(?i)</" + tag + "\\s*>").matcher(text);
                    i = close.find(end) ? close.end() : n;
                }
                run = i;
                continue;
            }
            i++;
        }
        flush(text, run, n, hits);
        return hits;
    }

    /** Where a part to leave alone that starts at i ends (i when none starts there). */
    private static int skipAt(String t, int i) {
        if (t.startsWith("{{--", i)) {
            return after(t, "--}}", i + 4);
        }
        if (t.startsWith("{{", i)) {
            return after(t, "}}", i + 2);
        }
        if (t.startsWith("{!!", i)) {
            return after(t, "!!}", i + 3);
        }
        if (t.startsWith("<?php", i) || t.startsWith("<?=", i)) {
            return after(t, "?>", i + 2);
        }
        if (t.startsWith("<!--", i)) {
            return after(t, "-->", i + 4);
        }
        if (t.charAt(i) == '@' && i + 1 < t.length()) {
            if (t.charAt(i + 1) == '@') {
                int j = i + 2;
                while (j < t.length() && Character.isLetterOrDigit(t.charAt(j))) {
                    j++;
                }
                return j;
            }
            if (i > 0 && (Character.isLetterOrDigit(t.charAt(i - 1)) || t.charAt(i - 1) == '.')) {
                return i;
            }
            Matcher w = Pattern.compile("^@([A-Za-z]\\w*)").matcher(t.substring(i, Math.min(t.length(), i + 40)));
            if (!w.find()) {
                return i;
            }
            String word = w.group(1);
            if (word.equals("verbatim")) {
                return after(t, "@endverbatim", i);
            }
            int j = i + w.end();
            int k = j;
            while (k < t.length() && (t.charAt(k) == ' ' || t.charAt(k) == '\t')) {
                k++;
            }
            if (k < t.length() && t.charAt(k) == '(') {
                j = parenEnd(t, k);
            } else if (word.equals("php")) {
                return after(t, "@endphp", j);
            }
            return j;
        }
        return i;
    }

    private static int after(String t, String end, int from) {
        int e = t.indexOf(end, from);
        return e < 0 ? t.length() : e + end.length();
    }

    private static int parenEnd(String t, int open) {
        int depth = 0;
        char quote = 0;
        for (int i = open; i < t.length(); i++) {
            char c = t.charAt(i);
            if (quote != 0) {
                if (c == '\\') {
                    i++;
                } else if (c == quote) {
                    quote = 0;
                }
            } else if (c == '\'' || c == '"') {
                quote = c;
            } else if (c == '(') {
                depth++;
            } else if (c == ')' && --depth == 0) {
                return i + 1;
            }
        }
        return t.length();
    }

    /** The end of the tag starting at i (after its "&gt;"), quotes and {{ }} respected; -1 when it does not end. */
    static int tagEnd(String t, int i) {
        if (t.startsWith("<!", i)) {
            return after(t, ">", i);
        }
        char quote = 0;
        for (int k = i + 1; k < t.length(); k++) {
            char c = t.charAt(k);
            if (quote != 0) {
                if (c == quote) {
                    quote = 0;
                }
            } else if (t.startsWith("{{", k)) {
                k = after(t, "}}", k + 2) - 1;
            } else if (t.startsWith("{!!", k)) {
                k = after(t, "!!}", k + 3) - 1;
            } else if (c == '@' && k + 1 < t.length() && Character.isLetter(t.charAt(k + 1))) {
                // a directive in the tag (@class([...]), @if ($x > 1)): its arguments may hold quotes and ">"
                int w = k + 1;
                while (w < t.length() && Character.isLetterOrDigit(t.charAt(w))) {
                    w++;
                }
                int sp = w;
                while (sp < t.length() && (t.charAt(sp) == ' ' || t.charAt(sp) == '\t')) {
                    sp++;
                }
                k = (sp < t.length() && t.charAt(sp) == '(' ? parenEnd(t, sp) : w) - 1;
            } else if (c == '"' || c == '\'') {
                quote = c;
            } else if (c == '>') {
                return k + 1;
            }
        }
        return -1;
    }

    private static void attributes(String t, int start, int end, List<Hit> hits) {
        Matcher m = ATTR.matcher(t);
        m.region(start, end);
        while (m.find()) {
            int g = m.group(3) != null ? 3 : 4;
            String v = m.group(g);
            if (v.contains("{{") || v.contains("@") || v.contains("$") || !LETTER.matcher(v).find()) {
                continue;
            }
            String key = key(v);
            if (key != null) {
                hits.add(new Hit(m.start(g), m.end(g), key, true));
            }
        }
    }

    private static void flush(String t, int from, int to, List<Hit> hits) {
        if (to <= from) {
            return;
        }
        String s = t.substring(from, to);
        int a = 0;
        int b = s.length();
        while (a < b && Character.isWhitespace(s.charAt(a))) {
            a++;
        }
        while (b > a && Character.isWhitespace(s.charAt(b - 1))) {
            b--;
        }
        if (a >= b) {
            return;
        }
        String part = s.substring(a, b);
        if (!LETTER.matcher(part).find()) {
            return;
        }
        String key = key(part);
        if (key != null) {
            hits.add(new Hit(from + a, from + b, key, false));
        }
    }

    /** The key of a text (entities read, spaces made single), or null when it looks like code, not words. */
    static String key(String text) {
        String k = text.replace("&nbsp;", " ").replace("&amp;", "&").replace("&copy;", "\u00a9").replace("&quot;", "\"")
                .replace("&#39;", "'").replace("&rsquo;", "\u2019").replaceAll("\\s+", " ").strip();
        if (k.isEmpty() || k.length() > 300 || k.matches(".*(&[a-z#0-9]+;|=>|->|::|\\$\\w|[{}<>;]|https?://).*")
                || k.matches("[\\w.-]+@[\\w.-]+") || k.matches("[\\d\\s.,:%/+()-]+") || k.matches("(?i)[a-z]+(?:_[a-z]+)+")) {
            return null;
        }
        return k;
    }

    /** The view with each text in {{ __('...') }} (attributes keep their quotes). */
    public static String wrap(String text, List<Hit> hits) {
        StringBuilder b = new StringBuilder(text);
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit h = hits.get(i);
            b.replace(h.start, h.end, "{{ __('" + h.key.replace("\\", "\\\\").replace("'", "\\'") + "') }}");
        }
        return b.toString();
    }

    /** The keys of the texts already translated in a file: __('...'), @lang('...'), trans('...') (not group keys such as auth.failed). */
    public static Set<String> translated(String text) {
        Set<String> out = new LinkedHashSet<>();
        Matcher m = Pattern.compile("(?:__|@lang|trans|trans_choice|Lang::get)\\(\\s*(?:'((?:[^'\\\\]|\\\\.)*)'|\"((?:[^\"\\\\$]|\\\\.)*)\")").matcher(text);
        while (m.find()) {
            String k = m.group(1) != null ? m.group(1).replace("\\'", "'").replace("\\\\", "\\") : m.group(2).replace("\\\"", "\"");
            if (!k.isBlank() && !k.matches("[\\w-]+(?:\\.[\\w-]+)+") && !k.matches("[\\w-]+::[\\w.-]+")) {
                out.add(k);
            }
        }
        return out;
    }
}
