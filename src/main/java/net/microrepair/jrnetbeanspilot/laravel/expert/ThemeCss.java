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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 0.11.0: the stylesheet of a theme. Every rule is inside the theme's class ({@code .jrt-NAME}), so only the
 * styled page, its included files and its modals change; the rest of the app keeps its look. The class is written
 * twice ({@code .jrt-NAME.jrt-NAME}) so the theme wins over Bootstrap and Tailwind classes without !important
 * (only DataTables' paging buttons need it). Colors are checked for contrast: text on buttons and links stay
 * readable (WCAG 4.5:1) whatever colors are chosen.
 */
public final class ThemeCss {

    private ThemeCss() {
    }

    // ---------------------------------------------------------------- colors

    static int[] rgb(String hex) {
        String h = ThemeSpec.hex(hex);
        if (h == null) {
            h = "#000000";
        }
        return new int[] {Integer.parseInt(h.substring(1, 3), 16), Integer.parseInt(h.substring(3, 5), 16),
            Integer.parseInt(h.substring(5, 7), 16)};
    }

    static String hex(int[] c) {
        return String.format(Locale.ROOT, "#%02x%02x%02x", clamp(c[0]), clamp(c[1]), clamp(c[2]));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(255, v));
    }

    /** {@code a} mixed with {@code b}: t = 0 is a, t = 1 is b. */
    public static String mix(String a, String b, double t) {
        int[] x = rgb(a);
        int[] y = rgb(b);
        return hex(new int[] {(int) Math.round(x[0] + (y[0] - x[0]) * t), (int) Math.round(x[1] + (y[1] - x[1]) * t),
            (int) Math.round(x[2] + (y[2] - x[2]) * t)});
    }

    static String rgba(String hex, double alpha) {
        int[] c = rgb(hex);
        return "rgba(" + c[0] + ", " + c[1] + ", " + c[2] + ", " + String.format(Locale.ROOT, "%.2f", alpha) + ")";
    }

    static String rgbList(String hex) {
        int[] c = rgb(hex);
        return c[0] + ", " + c[1] + ", " + c[2];
    }

    private static double channel(int v) {
        double s = v / 255.0;
        return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
    }

    static double luminance(String hex) {
        int[] c = rgb(hex);
        return 0.2126 * channel(c[0]) + 0.7152 * channel(c[1]) + 0.0722 * channel(c[2]);
    }

    /** The WCAG contrast ratio of two colors (1 to 21). */
    public static double contrast(String a, String b) {
        double x = luminance(a);
        double y = luminance(b);
        return (Math.max(x, y) + 0.05) / (Math.min(x, y) + 0.05);
    }

    /** {@code c} made darker (or lighter when {@code lighter}) until it has {@code ratio} against {@code bg}. */
    static String until(String c, String bg, double ratio, boolean lighter) {
        String out = c;
        for (int k = 0; k < 20 && contrast(out, bg) < ratio; k++) {
            out = mix(out, lighter ? "#ffffff" : "#000000", 0.08);
        }
        return out;
    }

    // ---------------------------------------------------------------- the palette

    /** The colors and sizes of a theme, as CSS values (one place, so the CSS, the preview and the checks agree). */
    public static final class Palette {
        public final boolean dark;
        public final Map<String, String> v = new LinkedHashMap<>();
        /** "Text on buttons 7.1:1" ... */
        public final List<String> checks = new ArrayList<>();

        Palette(ThemeSpec s) {
            dark = s.mode.equals("dark");
            String p = s.primary;
            String a = s.accent;
            String n = ThemeSpec.NEUTRALS.getOrDefault(s.neutral, "#64748b");
            String white = "#ffffff";
            String ink = "#0b1220";
            String surface;
            String canvas;
            if (!dark) {
                surface = white;
                String text = mix(n, "#000000", 0.62);
                v.put("text", text);
                v.put("heading", mix(text, p, 0.15));
                v.put("muted", until(mix(n, "#000000", 0.10), white, 4.5, false));
                v.put("label", mix(n, "#000000", 0.45));
                v.put("surface", surface);
                v.put("surface-2", mix(n, white, 0.95));
                v.put("border", mix(n, white, 0.62));
                v.put("border-soft", mix(n, white, 0.82));
                canvas = s.background.equals("tint") ? mix(p, white, 0.955)
                        : s.background.equals("gradient") ? "linear-gradient(135deg, " + mix(p, white, 0.92) + " 0%, "
                        + white + " 48%, " + mix(a, white, 0.92) + " 100%)" : "transparent";
                v.put("input-bg", s.inputs.equals("filled") ? mix(n, white, 0.93) : s.inputs.equals("underlined")
                        ? "transparent" : white);
                v.put("link", until(p, white, 4.5, false));
                v.put("stripe", mix(p, white, 0.972));
                v.put("hover", mix(p, white, 0.93));
                v.put("success", "#15803d");
                v.put("success-bg", mix("#16a34a", white, 0.90));
                v.put("danger", "#b91c1c");
                v.put("danger-bg", mix("#dc2626", white, 0.92));
                v.put("warning", "#a16207");
                v.put("warning-bg", mix("#f59e0b", white, 0.88));
                v.put("info", until(p, mix(p, white, 0.9), 4.5, false));
                v.put("info-bg", mix(p, white, 0.9));
            } else {
                String bg0 = mix(n, "#000000", 0.82);
                surface = mix(n, "#000000", 0.73);
                v.put("text", mix(n, white, 0.86));
                v.put("heading", mix(n, white, 0.96));
                v.put("muted", until(mix(n, white, 0.42), surface, 4.5, true));
                v.put("label", mix(n, white, 0.70));
                v.put("surface", surface);
                v.put("surface-2", mix(n, "#000000", 0.64));
                v.put("border", mix(n, "#000000", 0.42));
                v.put("border-soft", mix(n, "#000000", 0.56));
                canvas = s.background.equals("tint") ? mix(bg0, p, 0.07)
                        : s.background.equals("gradient") ? "linear-gradient(135deg, " + mix(bg0, p, 0.16) + " 0%, " + bg0
                        + " 50%, " + mix(bg0, a, 0.16) + " 100%)" : bg0;
                v.put("input-bg", s.inputs.equals("filled") ? mix(n, "#000000", 0.62) : s.inputs.equals("underlined")
                        ? "transparent" : mix(n, "#000000", 0.79));
                v.put("link", until(p, surface, 4.5, true));
                v.put("stripe", "rgba(255, 255, 255, 0.025)");
                v.put("hover", rgba(p, 0.12));
                v.put("success", "#4ade80");
                v.put("success-bg", "rgba(22, 163, 74, 0.16)");
                v.put("danger", "#f87171");
                v.put("danger-bg", "rgba(220, 38, 38, 0.16)");
                v.put("warning", "#fbbf24");
                v.put("warning-bg", "rgba(245, 158, 11, 0.16)");
                v.put("info", until(p, surface, 4.5, true));
                v.put("info-bg", rgba(p, 0.16));
            }
            v.put("canvas", canvas);
            // buttons: white text when the main color allows it, dark text on bright colors (amber, cyan, lime)
            boolean whiteText = contrast(white, p) >= 3.0;
            String on = whiteText ? white : ink;
            String btn = whiteText ? until(p, white, 4.5, false) : until(p, ink, 4.5, true);
            String btn2 = whiteText ? until(a, white, 4.5, false) : until(a, ink, 4.5, true);
            v.put("primary", p);
            v.put("accent", a);
            v.put("on-primary", on);
            v.put("btn", btn);
            v.put("btn-2", btn2);
            v.put("btn-hover", whiteText ? mix(btn, "#000000", 0.12) : mix(btn, white, 0.12));
            String softBg = dark ? rgba(p, 0.16) : mix(p, white, 0.86);
            v.put("soft-bg", softBg);
            v.put("soft-hover", dark ? rgba(p, 0.26) : mix(p, white, 0.78));
            v.put("soft-text", dark ? v.get("link") : until(p, mix(p, white, 0.86), 4.5, false));
            v.put("ring", rgba(p, dark ? 0.35 : 0.22));
            v.put("danger-btn", "#dc2626");
            v.put("success-btn", "#15803d");
            v.put("link-hover", dark ? mix(v.get("link"), white, 0.2) : mix(v.get("link"), "#000000", 0.18));
            switch (s.header) {
                case "color":
                    v.put("head-bg", btn);
                    v.put("head-text", on);
                    break;
                case "dark":
                    v.put("head-bg", dark ? mix(n, "#000000", 0.86) : mix(n, "#000000", 0.70));
                    v.put("head-text", dark ? v.get("label") : "#f8fafc");
                    break;
                default:
                    v.put("head-bg", v.get("surface-2"));
                    v.put("head-text", v.get("label"));
            }
            // shape and space
            String[] r = s.radius.equals("sharp") ? new String[] {"4px", "6px", "4px"} : s.radius.equals("soft")
                    ? new String[] {"12px", "18px", "12px"} : s.radius.equals("pill") ? new String[] {"10px", "16px", "999px"}
                    : new String[] {"8px", "12px", "8px"};
            v.put("radius", r[0]);
            v.put("radius-lg", r[1]);
            v.put("radius-btn", r[2]);
            String[] d = s.density.equals("compact") ? new String[] {".42rem", ".7rem", "2.3rem", ".5rem", ".75rem", "1rem",
                "1rem", ".75rem"} : s.density.equals("spacious") ? new String[] {".75rem", "1rem", "3rem", "1rem", "1.25rem",
                "1.9rem", "2.25rem", "1.35rem"} : new String[] {".6rem", ".85rem", "2.65rem", ".8rem", "1rem", "1.4rem",
                "1.5rem", "1rem"};
            String[] dn = {"pad-y", "pad-x", "control-h", "cell-y", "cell-x", "card-pad", "page-pad", "gap"};
            for (int k = 0; k < dn.length; k++) {
                v.put(dn[k], d[k]);
            }
            String ps = rgba(p, 0.28);
            if (s.shadow.equals("flat")) {
                v.put("shadow", "none");
                v.put("shadow-lg", dark ? "0 20px 50px -12px rgba(0, 0, 0, 0.7)" : "0 20px 40px -12px rgba(15, 23, 42, 0.22)");
                v.put("shadow-btn", "none");
            } else if (s.shadow.equals("raised")) {
                v.put("shadow", dark ? "0 16px 40px -12px rgba(0, 0, 0, 0.7), 0 0 0 1px rgba(255, 255, 255, 0.03)"
                        : "0 2px 4px rgba(15, 23, 42, 0.04), 0 14px 32px -12px " + ps);
                v.put("shadow-lg", dark ? "0 30px 70px -10px rgba(0, 0, 0, 0.8)" : "0 30px 60px -15px " + rgba(p, 0.35));
                v.put("shadow-btn", "0 8px 18px -8px " + rgba(p, dark ? 0.6 : 0.65));
            } else {
                v.put("shadow", dark ? "0 1px 2px rgba(0, 0, 0, 0.4), 0 8px 24px -8px rgba(0, 0, 0, 0.6)"
                        : "0 1px 2px rgba(15, 23, 42, 0.05), 0 6px 16px -6px rgba(15, 23, 42, 0.10)");
                v.put("shadow-lg", dark ? "0 30px 70px -10px rgba(0, 0, 0, 0.8)" : "0 24px 48px -12px rgba(15, 23, 42, 0.25)");
                v.put("shadow-btn", "0 1px 2px rgba(15, 23, 42, 0.12)");
            }
            v.put("font", s.bodyFont().stack);
            v.put("font-head", s.titleFont().stack);
            v.put("size", s.size + "px");
            v.put("speed", s.motion ? ".18s" : "0s");
            // checks the developer sees in the wizard
            checks.add(String.format(Locale.ROOT, "Text on main buttons: %.1f:1 %s", contrast(on, btn), ok(contrast(on, btn))));
            checks.add(String.format(Locale.ROOT, "Links on the page: %.1f:1 %s", contrast(v.get("link"), surface),
                    ok(contrast(v.get("link"), surface))));
            checks.add(String.format(Locale.ROOT, "Body text: %.1f:1 %s", contrast(v.get("text"), surface),
                    ok(contrast(v.get("text"), surface))));
            checks.add(String.format(Locale.ROOT, "Labels and hints: %.1f:1 %s", contrast(v.get("muted"), surface),
                    ok(contrast(v.get("muted"), surface))));
            if (!btn.equals(p)) {
                checks.add("The main color was made " + (whiteText ? "a little darker" : "a little lighter")
                        + " on buttons so their text stays readable (" + btn + ").");
            }
        }

        private static String ok(double r) {
            return r >= 4.5 ? "(easy to read)" : r >= 3 ? "(readable for large text)" : "(too low)";
        }

        public String get(String k) {
            return v.get(k);
        }
    }

    public static Palette palette(ThemeSpec s) {
        return new Palette(s);
    }

    // ---------------------------------------------------------------- the stylesheet

    /** The Google Fonts address for the theme's fonts, or "" (system fonts, or downloads turned off). */
    public static String fontsUrl(ThemeSpec s) {
        if (!s.googleFonts) {
            return "";
        }
        List<String> fams = new ArrayList<>();
        for (ThemeSpec.Font f : List.of(s.bodyFont(), s.titleFont())) {
            if (!f.google.isEmpty() && !fams.contains(f.google)) {
                fams.add(f.google);
            }
        }
        if (fams.isEmpty()) {
            return "";
        }
        return "https://fonts.googleapis.com/css2?family=" + String.join("&family=", fams) + "&display=swap";
    }

    /** The class of a theme: "jrt-orders". */
    public static String scope(String name) {
        return "jrt-" + name;
    }

    private static final String FIELD = "input:not([type=checkbox]):not([type=radio]):not([type=range]):not([type=color])"
            + ":not([type=file]):not([type=submit]):not([type=button]):not([type=reset]):not([type=hidden]):not([type=image]),"
            + " select, textarea, .form-control, .form-select";
    /** Never styled as buttons: close icons, tabs, menu items, page links, text buttons. */
    private static final String NOT_BTN = ":not(:where(.btn-close, [aria-label=Close], [aria-label=close], "
            + "[data-bs-dismiss], [data-dismiss], [role=tab], .nav-link, .dropdown-item, .page-link, .navbar-toggler, "
            + ".accordion-button, .btn-link, .paginate_button, .dt-paging-button, .select2-selection__choice__remove, "
            + "[class*=\"text-\"]:not([class*=\"bg-\"]):not(.btn):not([class*=\"border\"])))";
    private static final String PRIMARY = ".btn-primary, button[type=submit], input[type=submit], "
            + "button:not([type]):not([class]), button[class*=\"bg-indigo-\"], a[class*=\"bg-indigo-\"], "
            + "button[class*=\"bg-blue-\"], a[class*=\"bg-blue-\"], button[class*=\"bg-violet-\"], a[class*=\"bg-violet-\"], "
            + "button[class*=\"bg-purple-\"], a[class*=\"bg-purple-\"], button[class*=\"bg-sky-\"], a[class*=\"bg-sky-\"], "
            + "button[class*=\"bg-primary\"], a[class*=\"bg-primary\"], .button-primary, .jrt-btn";
    private static final String SECONDARY = ".btn-secondary, .btn-outline-secondary, .btn-light, .btn-outline-dark, "
            + ".btn-default, button[type=button]:not([class]), button[type=reset], input[type=button], input[type=reset], "
            + "button[class~=\"bg-white\"], a[class~=\"bg-white\"][class*=\"border\"], button[class*=\"bg-gray-1\"], "
            + "button[class*=\"bg-gray-2\"], button[class*=\"bg-slate-1\"], button[class*=\"bg-slate-2\"]";
    private static final String OUTLINE = ".btn-outline-primary, .btn-outline-info";
    private static final String DANGER = ".btn-danger, button[class*=\"bg-red-\"], a[class*=\"bg-red-\"], "
            + "button[class*=\"bg-rose-\"], a[class*=\"bg-rose-\"]";
    private static final String SUCCESS = ".btn-success, button[class*=\"bg-green-\"], a[class*=\"bg-green-\"], "
            + "button[class*=\"bg-emerald-\"], a[class*=\"bg-emerald-\"]";
    private static final String TAB = ".nav-tabs .nav-link, .nav-pills .nav-link, [role=tab]";
    private static final String TAB_ON = ".active, [aria-selected=\"true\"], [class*=\"border-indigo-6\"], "
            + "[class*=\"border-blue-6\"], [class*=\"border-primary\"]";

    /** The whole stylesheet of a theme named {@code name} ("orders"). */
    public static String css(String name, ThemeSpec s) {
        Palette pal = palette(s);
        String sc = "." + scope(name);
        String st = sc + sc;
        StringBuilder b = new StringBuilder();
        b.append("/* jrtheme:").append(s.toJson()).append(" */\n");
        b.append("/*\n * Theme \"").append(name).append("\" made by the Style expert of JR NetBeans Pilot.\n")
                .append(" * Change it with Tools > Laravel Tools > Style a Page, Form or Module: your settings are in the\n")
                .append(" * first line, and the rest of this file is made again from them (edits by hand are replaced).\n")
                .append(" * Only elements inside class=\"").append(scope(name)).append("\" change.\n */\n");
        String fonts = fontsUrl(s);
        if (!fonts.isEmpty()) {
            b.append("@import url(\"").append(fonts).append("\");\n");
        }
        b.append('\n');

        // variables
        b.append(sc).append(" {\n");
        for (Map.Entry<String, String> e : pal.v.entrySet()) {
            b.append("    --jrt-").append(e.getKey()).append(": ").append(e.getValue()).append(";\n");
        }
        b.append("    /* Bootstrap 5 reads these: its utility classes follow the theme here */\n");
        b.append("    --bs-primary: ").append(pal.get("btn")).append(";\n");
        b.append("    --bs-primary-rgb: ").append(rgbList(pal.get("btn"))).append(";\n");
        b.append("    --bs-link-color: ").append(pal.get("link")).append(";\n");
        b.append("    --bs-link-color-rgb: ").append(rgbList(pal.get("link"))).append(";\n");
        b.append("    --bs-link-hover-color: ").append(pal.get("link-hover")).append(";\n");
        b.append("    --bs-link-hover-color-rgb: ").append(rgbList(pal.get("link-hover"))).append(";\n");
        b.append("    --bs-danger-rgb: ").append(rgbList(pal.dark ? "#f87171" : "#dc2626")).append(";\n");
        b.append("    --bs-success-rgb: ").append(rgbList(pal.dark ? "#4ade80" : "#15803d")).append(";\n");
        b.append("    --bs-body-font-family: var(--jrt-font);\n");
        b.append("    --bs-body-color: var(--jrt-text);\n");
        b.append("    --bs-body-color-rgb: ").append(rgbList(pal.get("text"))).append(";\n");
        b.append("    --bs-body-bg: var(--jrt-surface);\n");
        b.append("    --bs-emphasis-color: var(--jrt-heading);\n");
        b.append("    --bs-secondary-color: var(--jrt-muted);\n");
        b.append("    --bs-secondary-bg: var(--jrt-surface-2);\n");
        b.append("    --bs-tertiary-bg: var(--jrt-surface-2);\n");
        b.append("    --bs-border-color: var(--jrt-border-soft);\n");
        b.append("    --bs-border-radius: var(--jrt-radius);\n");
        b.append("    --bs-border-radius-lg: var(--jrt-radius-lg);\n");
        b.append("    --bs-focus-ring-color: var(--jrt-ring);\n");
        b.append("    font-family: var(--jrt-font);\n    font-size: var(--jrt-size);\n    line-height: 1.55;\n")
                .append("    color: var(--jrt-text);\n    -webkit-font-smoothing: antialiased;\n");
        if (pal.dark) {
            b.append("    color-scheme: dark;\n");
        }
        b.append("}\n\n");

        // the page: its background
        if (pal.dark || !s.background.equals("plain")) {
            b.append(sc).append(".jrt-page {\n    background: var(--jrt-canvas);\n    padding: var(--jrt-page-pad);\n")
                    .append("    border-radius: var(--jrt-radius-lg);\n}\n");
            b.append("@media (max-width: 640px) {\n    ").append(sc).append(".jrt-page {\n")
                    .append("        padding: calc(var(--jrt-page-pad) / 2);\n        border-radius: 0;\n    }\n}\n\n");
        }

        Rules r = new Rules(b, st);
        r.section("Text");
        r.rule("& :is(input, select, textarea, button, optgroup)", "font-family: inherit;");
        r.rule("& :is(h1, h2, h3, h4, h5, h6, .h1, .h2, .h3, .h4, .h5, .h6)", "font-family: var(--jrt-font-head);",
                "color: var(--jrt-heading);", "font-weight: 700;", "letter-spacing: -0.015em;", "line-height: 1.25;");
        String link = "& a:not(.btn):not([class*=\"bg-\"]):not(.nav-link):not(.page-link):not(.dropdown-item)"
                + ":not([role=tab]):not(.list-group-item):not(.paginate_button):not(.dt-paging-button)";
        r.rule(link, "color: var(--jrt-link);", "text-underline-offset: 2px;", "transition: color var(--jrt-speed);");
        r.rule(link + ":hover", "color: var(--jrt-link-hover);");
        r.rule("& :is(.text-muted, .text-secondary, .form-text, small, .text-gray-400, .text-gray-500, .text-gray-600, "
                + ".text-slate-400, .text-slate-500, .text-slate-600, .text-zinc-500, .text-neutral-500)",
                "color: var(--jrt-muted);");
        r.rule("& :is(.text-gray-700, .text-gray-800, .text-gray-900, .text-slate-700, .text-slate-800, .text-slate-900, "
                + ".text-dark, .text-body, .text-black)", "color: var(--jrt-text);");
        r.rule("& hr", "border-color: var(--jrt-border-soft);", "opacity: 1;");
        r.rule("& :is(.border, .border-b, .border-t, .border-l, .border-r, .border-bottom, .border-top, .border-gray-100, "
                + ".border-gray-200, .border-gray-300, .border-slate-200, .border-slate-300)",
                "border-color: var(--jrt-border-soft);");
        r.rule("& :is(.divide-y, .divide-x, .divide-gray-100, .divide-gray-200) > * + *",
                "border-color: var(--jrt-border-soft);");

        r.section("Panels and cards");
        r.rule("& :is(.bg-white, .bg-body)", "background-color: var(--jrt-surface)" + (pal.dark ? " !important;" : ";"));
        r.rule("& :is(.bg-gray-50, .bg-gray-100, .bg-slate-50, .bg-slate-100, .bg-light, .bg-body-tertiary)",
                "background-color: var(--jrt-surface-2)" + (pal.dark ? " !important;" : ";"));
        r.rule("& :is(.card, .panel, .box, fieldset, .shadow, .shadow-sm, .shadow-md, .shadow-lg, .rounded-lg.border, "
                + ".rounded-md.border, .rounded-xl.border, :is(.table-responsive, .overflow-x-auto):has(> table))"
                + ":not(:where(table, .modal-content, .dropdown-menu, button, a, .btn, input, select, textarea, dialog, "
                + ".modal, .badge, .alert, [role=alert], [class*=\"bg-\"]:not([class~=\"bg-white\"])))",
                "background-color: var(--jrt-surface);", "border: 1px solid var(--jrt-border-soft);",
                "border-radius: var(--jrt-radius-lg);", "box-shadow: var(--jrt-shadow);");
        r.rule("& :is(.card-body, fieldset)", "padding: var(--jrt-card-pad);");
        r.rule("& :is(.card-header, .card-footer)", "background-color: var(--jrt-surface-2);",
                "border-color: var(--jrt-border-soft);", "padding: calc(var(--jrt-card-pad) * 0.6) var(--jrt-card-pad);",
                "color: var(--jrt-heading);", "font-weight: 600;");
        r.rule("& .card-header:first-child", "border-radius: var(--jrt-radius-lg) var(--jrt-radius-lg) 0 0;");
        r.rule("& legend", "font-family: var(--jrt-font-head);", "font-weight: 700;", "color: var(--jrt-heading);",
                "font-size: 1.05em;", "padding: 0 0.4em;", "width: auto;", "float: none;");

        r.section("Labels and inputs");
        r.rule("& :is(label, .form-label, .col-form-label):not(.form-check-label):not(.btn)",
                "color: var(--jrt-label);", "font-weight: 600;", "font-size: 0.9em;", "letter-spacing: 0.01em;");
        r.rule("& .form-label", "margin-bottom: 0.4rem;");
        r.rule("& :is(.form-check-label, label:has(> input[type=checkbox]), label:has(> input[type=radio]))",
                "color: var(--jrt-text);", "font-weight: 500;");
        r.rule("& :is(" + FIELD + ")", "box-sizing: border-box;", "background-color: var(--jrt-input-bg);",
                "color: var(--jrt-text);",
                s.inputs.equals("outlined") ? "border: 1px solid var(--jrt-border);" : s.inputs.equals("filled")
                ? "border: 1px solid transparent; border-bottom: 2px solid var(--jrt-border);"
                : "border: 0; border-bottom: 2px solid var(--jrt-border);",
                s.inputs.equals("outlined") ? "border-radius: var(--jrt-radius);" : s.inputs.equals("filled")
                ? "border-radius: var(--jrt-radius) var(--jrt-radius) 0 0;" : "border-radius: 0;",
                s.inputs.equals("underlined") ? "padding: var(--jrt-pad-y) 2px;" : "padding: var(--jrt-pad-y) var(--jrt-pad-x);",
                "min-height: var(--jrt-control-h);", "line-height: 1.4;", "box-shadow: none;",
                "transition: border-color var(--jrt-speed), box-shadow var(--jrt-speed), background-color var(--jrt-speed);");
        r.rule("& :is(select, .form-select):not([multiple])", "padding-right: calc(var(--jrt-pad-x) + 1.6rem);");
        r.rule("& :is(textarea, select[multiple])", "min-height: calc(var(--jrt-control-h) * 2.2);", "line-height: 1.5;");
        r.rule("& :is(" + FIELD + "):hover:not(:disabled):not(:focus)", s.inputs.equals("outlined")
                ? "border-color: var(--jrt-muted);" : "border-bottom-color: var(--jrt-muted);");
        r.rule("& :is(" + FIELD + "):focus", "outline: none;", s.inputs.equals("underlined")
                ? "border-bottom-color: var(--jrt-primary); box-shadow: 0 2px 0 0 var(--jrt-primary);"
                : "border-color: var(--jrt-primary); box-shadow: 0 0 0 4px var(--jrt-ring);",
                s.inputs.equals("underlined") ? "" : "background-color: var(--jrt-surface);");
        r.rule("& :is(input, textarea)::placeholder", "color: var(--jrt-muted);", "opacity: 0.75;");
        r.rule("& :is(" + FIELD + "):disabled", "background-color: var(--jrt-surface-2);", "color: var(--jrt-muted);",
                "cursor: not-allowed;");
        r.rule("& :is(.is-invalid, [aria-invalid=\"true\"], .border-red-500, .border-red-300, .border-danger)",
                "border-color: var(--jrt-danger) !important;");
        r.rule("& :is(.is-invalid, [aria-invalid=\"true\"]):focus", "box-shadow: 0 0 0 4px var(--jrt-danger-bg);");
        r.rule("& :is(.invalid-feedback, .text-danger, .text-red-500, .text-red-600, .text-red-700, .error)",
                "color: var(--jrt-danger);");
        r.rule("& :is(.invalid-feedback, .error, .help-block)", "font-size: 0.85em;", "font-weight: 500;");
        r.rule("& :is(input[type=checkbox], input[type=radio]):not(.form-switch input)", "accent-color: var(--jrt-primary);",
                "width: 1.1em;", "height: 1.1em;", "vertical-align: -0.15em;", "cursor: pointer;");
        r.rule("& :is(input[type=checkbox], input[type=radio])[class*=\"text-\"]", "color: var(--jrt-primary);");
        r.rule("& .form-check-input", "border-color: var(--jrt-border);", "background-color: var(--jrt-input-bg);");
        r.rule("& .form-check-input:checked", "background-color: var(--jrt-primary);", "border-color: var(--jrt-primary);");
        r.rule("& .form-check-input:focus", "border-color: var(--jrt-primary);", "box-shadow: 0 0 0 4px var(--jrt-ring);");
        r.rule("& input[type=range]", "accent-color: var(--jrt-primary);");
        r.rule("& input[type=file]", "color: var(--jrt-muted);", "max-width: 100%;");
        r.rule("& input[type=file]::file-selector-button", "margin-right: 0.75em;", "border: 1px solid var(--jrt-border);",
                "background-color: var(--jrt-surface-2);", "color: var(--jrt-text);", "border-radius: var(--jrt-radius);",
                "padding: calc(var(--jrt-pad-y) * 0.8) var(--jrt-pad-x);", "font: inherit;", "font-weight: 600;",
                "cursor: pointer;", "transition: background-color var(--jrt-speed);");
        r.rule("& input[type=file]::file-selector-button:hover", "background-color: var(--jrt-hover);");
        r.rule("& :is(.select2-container--default .select2-selection--single, .select2-container--default "
                + ".select2-selection--multiple, .ts-control)", "background-color: var(--jrt-input-bg);",
                "border: 1px solid var(--jrt-border);", "border-radius: var(--jrt-radius);",
                "min-height: var(--jrt-control-h);", "display: flex;", "align-items: center;");
        r.rule("& :is(.select2-container--focus .select2-selection, .select2-container--open .select2-selection, "
                + ".ts-control.focus)", "border-color: var(--jrt-primary);", "box-shadow: 0 0 0 4px var(--jrt-ring);");
        r.rule("& .select2-selection__rendered", "color: var(--jrt-text) !important;");
        r.rule("& .select2-selection__arrow", "height: 100% !important;");

        r.section("Buttons");
        String all = "& :is(.btn, button, input[type=submit], input[type=button], input[type=reset], "
                + "a[class*=\"bg-\"][class*=\"px-\"])" + NOT_BTN;
        r.rule(all, "font-family: inherit;", "font-weight: 600;", "border-radius: var(--jrt-radius-btn);",
                "line-height: 1.3;", "cursor: pointer;", "transition: background-color var(--jrt-speed), "
                + "border-color var(--jrt-speed), color var(--jrt-speed), box-shadow var(--jrt-speed), "
                + "transform var(--jrt-speed), filter var(--jrt-speed);");
        r.rule(all.replace(NOT_BTN, "") + ":not(.btn-sm):not(.btn-lg):not([class*=\"text-xs\"])" + NOT_BTN,
                "padding: calc(var(--jrt-pad-y) * 1.05) calc(var(--jrt-pad-x) * 1.4);");
        r.rule(all + ":focus-visible", "outline: none;", "box-shadow: 0 0 0 4px var(--jrt-ring);");
        r.rule(all + ":disabled", "opacity: 0.55;", "cursor: not-allowed;", "transform: none;");
        String pr = "& :is(" + PRIMARY + ")" + NOT_BTN;
        switch (s.buttons) {
            case "gradient":
                r.rule(pr, "background-color: var(--jrt-btn);",
                        "background-image: linear-gradient(135deg, var(--jrt-btn) 0%, var(--jrt-btn-2) 100%);",
                        "color: var(--jrt-on-primary);", "border: 1px solid transparent;", "box-shadow: var(--jrt-shadow-btn);");
                r.rule(pr + ":hover:not(:disabled)", "color: var(--jrt-on-primary);", "filter: brightness(1.07) saturate(1.1);",
                        s.motion ? "transform: translateY(-1px);" : "");
                break;
            case "soft":
                r.rule(pr, "background-color: var(--jrt-soft-bg);", "background-image: none;", "color: var(--jrt-soft-text);",
                        "border: 1px solid transparent;", "box-shadow: none;");
                r.rule(pr + ":hover:not(:disabled)", "background-color: var(--jrt-soft-hover);", "color: var(--jrt-soft-text);");
                break;
            case "outline":
                r.rule(pr, "background-color: transparent;", "background-image: none;", "color: var(--jrt-link);",
                        "border: 1.5px solid var(--jrt-link);", "box-shadow: none;");
                r.rule(pr + ":hover:not(:disabled)", "background-color: var(--jrt-btn);", "border-color: var(--jrt-btn);",
                        "color: var(--jrt-on-primary);");
                break;
            default:
                r.rule(pr, "background-color: var(--jrt-btn);", "background-image: none;", "color: var(--jrt-on-primary);",
                        "border: 1px solid var(--jrt-btn);", "box-shadow: var(--jrt-shadow-btn);");
                r.rule(pr + ":hover:not(:disabled)", "background-color: var(--jrt-btn-hover);",
                        "border-color: var(--jrt-btn-hover);", "color: var(--jrt-on-primary);",
                        s.motion ? "transform: translateY(-1px);" : "");
        }
        r.rule(pr + ":active", "transform: none;");
        String se = "& :is(" + SECONDARY + ")" + NOT_BTN;
        r.rule(se, "background-color: var(--jrt-surface);", "background-image: none;", "color: var(--jrt-text);",
                "border: 1px solid var(--jrt-border);", "box-shadow: none;");
        r.rule(se + ":hover:not(:disabled)", "background-color: var(--jrt-hover);", "border-color: var(--jrt-muted);",
                "color: var(--jrt-heading);");
        String ou = "& :is(" + OUTLINE + ")" + NOT_BTN;
        r.rule(ou, "background-color: transparent;", "color: var(--jrt-link);", "border: 1.5px solid var(--jrt-link);");
        r.rule(ou + ":hover:not(:disabled)", "background-color: var(--jrt-btn);", "border-color: var(--jrt-btn);",
                "color: var(--jrt-on-primary);");
        String da = "& :is(" + DANGER + ")" + NOT_BTN;
        r.rule(da, "background-color: var(--jrt-danger-btn);", "background-image: none;", "color: #ffffff;",
                "border: 1px solid var(--jrt-danger-btn);");
        r.rule(da + ":hover:not(:disabled)", "filter: brightness(0.92);", "color: #ffffff;");
        r.rule("& .btn-outline-danger", "background-color: transparent;", "color: var(--jrt-danger);",
                "border: 1.5px solid var(--jrt-danger);");
        r.rule("& .btn-outline-danger:hover", "background-color: var(--jrt-danger-btn);", "color: #ffffff;");
        String su = "& :is(" + SUCCESS + ")" + NOT_BTN;
        r.rule(su, "background-color: var(--jrt-success-btn);", "background-image: none;", "color: #ffffff;",
                "border: 1px solid var(--jrt-success-btn);");
        r.rule(su + ":hover:not(:disabled)", "filter: brightness(0.92);", "color: #ffffff;");
        r.rule("& .btn-warning", "background-color: #f59e0b;", "border-color: #f59e0b;", "color: #1f2937;");
        r.rule("& :is(button, a)[class*=\"text-red-\"]:not([class*=\"bg-\"]):not(.btn)", "color: var(--jrt-danger);",
                "font-weight: 600;");
        r.rule("& .btn-link", "color: var(--jrt-link);", "font-weight: 600;");

        r.section("Tables and lists");
        boolean cards = s.table.equals("cards");
        r.rule("& table", "width: 100%;", "color: var(--jrt-text);", "border-collapse: separate;",
                cards ? "border-spacing: 0 0.55rem;" : "border-spacing: 0;",
                cards ? "background-color: transparent;" : "background-color: var(--jrt-surface);",
                cards ? "border: 0;" : "border: 1px solid var(--jrt-border-soft);",
                "border-radius: var(--jrt-radius-lg);", cards ? "" : "overflow: hidden;",
                cards ? "box-shadow: none;" : "box-shadow: var(--jrt-shadow);");
        r.rule("& :is(.table-responsive, .overflow-x-auto, .dataTables_scrollBody) > table", "border: 0;",
                "box-shadow: none;", cards ? "" : "border-radius: 0;", "margin-bottom: 0;");
        r.rule("& .table", "--bs-table-bg: transparent;", "--bs-table-color: var(--jrt-text);",
                "--bs-table-striped-bg: transparent;", "--bs-table-striped-color: var(--jrt-text);",
                "--bs-table-hover-bg: transparent;", "--bs-table-hover-color: var(--jrt-text);",
                "--bs-table-active-bg: transparent;", "--bs-table-accent-bg: transparent;",
                "--bs-table-border-color: var(--jrt-border-soft);");
        // ".jrt-cell" is never in a page: it only lifts the rule over Tailwind's text color classes on th
        r.rule("& thead :is(th, td, .jrt-cell)", cards ? "background-color: transparent;" : "background-color: var(--jrt-head-bg);",
                cards ? "color: var(--jrt-muted);" : "color: var(--jrt-head-text);", "font-weight: 700;",
                "font-size: 0.78em;", "text-transform: uppercase;", "letter-spacing: 0.06em;",
                "padding: var(--jrt-cell-y) var(--jrt-cell-x);",
                cards ? "border: 0;" : "border-bottom: 1px solid var(--jrt-border-soft);", "white-space: nowrap;",
                "vertical-align: middle;", "box-shadow: none;");
        r.rule("& tbody :is(td, th)", "padding: var(--jrt-cell-y) var(--jrt-cell-x);", "vertical-align: middle;",
                "box-shadow: none;", cards ? "background-color: var(--jrt-surface);"
                : "border-bottom: 1px solid var(--jrt-border-soft);", "color: inherit;",
                "transition: background-color var(--jrt-speed);");
        if (cards) {
            r.rule("& tbody :is(td, th)", "border-top: 1px solid var(--jrt-border-soft);",
                    "border-bottom: 1px solid var(--jrt-border-soft);");
            r.rule("& tbody tr > :first-child", "border-left: 1px solid var(--jrt-border-soft);",
                    "border-radius: var(--jrt-radius) 0 0 var(--jrt-radius);");
            r.rule("& tbody tr > :last-child", "border-right: 1px solid var(--jrt-border-soft);",
                    "border-radius: 0 var(--jrt-radius) var(--jrt-radius) 0;");
            r.rule("& tbody tr", "box-shadow: var(--jrt-shadow);", "border-radius: var(--jrt-radius);");
        } else {
            r.rule("& tbody tr:last-child > :is(td, th)", "border-bottom: 0;");
        }
        if (s.table.equals("striped")) {
            r.rule("& tbody tr:nth-child(even) > :is(td, th)", "background-color: var(--jrt-stripe);");
        }
        r.rule("& tbody tr:hover > :is(td, th)", "background-color: var(--jrt-hover);");
        r.rule("& tfoot :is(td, th)", "background-color: var(--jrt-surface-2);", "font-weight: 600;",
                "padding: var(--jrt-cell-y) var(--jrt-cell-x);", "border-top: 1px solid var(--jrt-border-soft);");
        r.rule("& caption", "color: var(--jrt-muted);");
        r.rule("& :is(.dataTables_wrapper, .dt-container)", "color: var(--jrt-muted);");
        r.rule("& :is(.dataTables_filter, .dt-search, .dataTables_length, .dt-length) :is(input, select)",
                "margin: 0 0.4em;", "min-height: calc(var(--jrt-control-h) * 0.85);");
        r.rule("& :is(.dataTables_wrapper, .dt-container) :is(.dataTables_filter, .dt-search, .dataTables_length, "
                + ".dt-length, .dataTables_info, .dt-info, .dataTables_paginate, .dt-paging)", "margin: 0.5rem 0;");
        r.rule("& :is(.dataTables_paginate .paginate_button, .dt-paging .dt-paging-button)",
                "border: 1px solid var(--jrt-border-soft) !important;", "background: var(--jrt-surface) !important;",
                "color: var(--jrt-text) !important;", "border-radius: var(--jrt-radius) !important;",
                "margin: 0 0.15em !important;", "padding: 0.35em 0.8em !important;", "box-shadow: none !important;");
        r.rule("& :is(.dataTables_paginate .paginate_button.current, .dt-paging .dt-paging-button.current)",
                "background: var(--jrt-btn) !important;", "border-color: var(--jrt-btn) !important;",
                "color: var(--jrt-on-primary) !important;");
        r.rule("& :is(.dataTables_paginate .paginate_button:not(.current):not(.disabled):hover, "
                + ".dt-paging .dt-paging-button:not(.current):not(.disabled):hover)",
                "background: var(--jrt-hover) !important;", "color: var(--jrt-link) !important;");
        r.rule("& :is(.paginate_button.disabled, .dt-paging-button.disabled)", "opacity: 0.45;");
        r.rule("& :is(table.dataTable tbody tr.selected > *, table.dataTable tbody > tr.selected > *)",
                "box-shadow: inset 0 0 0 9999px var(--jrt-ring) !important;", "color: inherit !important;");
        r.rule("& :is(.dataTables_processing, .dt-processing)", "background: var(--jrt-surface);",
                "color: var(--jrt-text);", "border-radius: var(--jrt-radius);", "box-shadow: var(--jrt-shadow-lg);");
        r.rule("& .pagination", "gap: 0.3rem;", "flex-wrap: wrap;");
        r.rule("& .page-item .page-link", "color: var(--jrt-link);", "background-color: var(--jrt-surface);",
                "border: 1px solid var(--jrt-border-soft);", "border-radius: var(--jrt-radius);", "margin: 0;",
                "padding: 0.4em 0.85em;", "transition: background-color var(--jrt-speed);");
        r.rule("& .page-item .page-link:hover", "background-color: var(--jrt-hover);");
        r.rule("& .page-item .page-link:focus", "box-shadow: 0 0 0 4px var(--jrt-ring);");
        r.rule("& .page-item.active .page-link", "background-color: var(--jrt-btn);", "border-color: var(--jrt-btn);",
                "color: var(--jrt-on-primary);");
        r.rule("& .page-item.disabled .page-link", "color: var(--jrt-muted);", "background-color: var(--jrt-surface-2);");
        r.rule("& nav[role=navigation] :is(a, span > span)[class*=\"border\"]", "background-color: var(--jrt-surface);",
                "color: var(--jrt-text);", "border-color: var(--jrt-border-soft);", "border-radius: var(--jrt-radius);",
                "margin-left: 0.3rem;");
        r.rule("& nav[role=navigation] [aria-current=page] > span[class]", "background-color: var(--jrt-btn);",
                "border-color: var(--jrt-btn);", "color: var(--jrt-on-primary);");
        r.rule("& nav[role=navigation] a[class*=\"border\"]:hover", "background-color: var(--jrt-hover);",
                "color: var(--jrt-link);");
        r.rule("& .list-group-item", "background-color: var(--jrt-surface);", "border-color: var(--jrt-border-soft);",
                "color: var(--jrt-text);");
        r.rule("& .list-group-item.active", "background-color: var(--jrt-btn);", "border-color: var(--jrt-btn);",
                "color: var(--jrt-on-primary);");
        r.rule("& dt", "color: var(--jrt-muted);", "font-weight: 600;", "font-size: 0.8em;", "text-transform: uppercase;",
                "letter-spacing: 0.05em;");
        r.rule("& dd", "color: var(--jrt-text);");

        r.section("Tabs");
        String tab = "& :is(" + TAB + ")";
        r.rule("& :is(.nav-tabs, .nav-pills, [role=tablist])", "display: flex;", "flex-wrap: wrap;",
                "margin-bottom: 1rem;", s.tabs.equals("underline") ? "gap: 0.25rem; border-bottom: 2px solid var(--jrt-border-soft);"
                : s.tabs.equals("pills") ? "gap: 0.4rem; border-bottom: 0;"
                : "display: inline-flex; gap: 0.25rem; padding: 0.3rem; background-color: var(--jrt-surface-2); "
                + "border: 1px solid var(--jrt-border-soft); border-radius: calc(var(--jrt-radius) + 0.3rem);");
        r.rule(tab, "background: transparent;", "color: var(--jrt-muted);", "font-weight: 600;", "cursor: pointer;",
                "transition: color var(--jrt-speed), background-color var(--jrt-speed), border-color var(--jrt-speed);",
                s.tabs.equals("underline") ? "border: 0; border-bottom: 2px solid transparent; margin-bottom: -2px; "
                + "padding: 0.65em 1.05em; border-radius: var(--jrt-radius) var(--jrt-radius) 0 0;"
                : s.tabs.equals("pills") ? "border: 0; border-radius: 999px; padding: 0.5em 1.1em;"
                : "border: 0; border-radius: var(--jrt-radius); padding: 0.45em 1em;");
        r.rule(tab + ":hover", "color: var(--jrt-link);", s.tabs.equals("boxed") ? "" : "background-color: var(--jrt-hover);");
        String on = tab + ":is(" + TAB_ON + ")";
        if (s.tabs.equals("underline")) {
            r.rule(on, "color: var(--jrt-link);", "border-bottom-color: var(--jrt-primary);", "background: transparent;");
        } else if (s.tabs.equals("pills")) {
            r.rule(on, "color: var(--jrt-on-primary);", "background-color: var(--jrt-btn);",
                    s.buttons.equals("gradient") ? "background-image: linear-gradient(135deg, var(--jrt-btn), var(--jrt-btn-2));"
                    : "", "box-shadow: var(--jrt-shadow-btn);");
        } else {
            r.rule(on, "color: var(--jrt-heading);", "background-color: var(--jrt-surface);", "box-shadow: var(--jrt-shadow);");
        }
        r.rule("& .tab-content", "border-color: var(--jrt-border-soft);");

        r.section("Modals and dialogs");
        String box = "& .modal-content, & dialog, dialog" + st;
        r.rule(box, "background-color: var(--jrt-surface);", "color: var(--jrt-text);",
                "border: 1px solid var(--jrt-border-soft);", "border-radius: calc(var(--jrt-radius-lg) + 4px);",
                "box-shadow: var(--jrt-shadow-lg);", "overflow: hidden;");
        if (s.modal.equals("glass")) {
            r.rule(box, "background-color: color-mix(in srgb, var(--jrt-surface) 84%, transparent);",
                    "backdrop-filter: blur(14px) saturate(1.4);", "-webkit-backdrop-filter: blur(14px) saturate(1.4);",
                    pal.dark ? "border-color: rgba(255, 255, 255, 0.08);" : "border-color: rgba(255, 255, 255, 0.55);");
        }
        r.rule("& .modal-header", "background-color: transparent;", "border-bottom: 1px solid var(--jrt-border-soft);",
                "padding: calc(var(--jrt-card-pad) * 0.8) var(--jrt-card-pad);");
        r.rule("& .modal-title", "font-family: var(--jrt-font-head);", "font-weight: 700;", "color: var(--jrt-heading);",
                "font-size: 1.15em;");
        r.rule("& .modal-body", "padding: var(--jrt-card-pad);");
        r.rule("& .modal-footer", "background-color: var(--jrt-surface-2);", "border-top: 1px solid var(--jrt-border-soft);",
                "padding: calc(var(--jrt-card-pad) * 0.7) var(--jrt-card-pad);", "gap: 0.5rem;");
        String dialogHead = ":is(" + st + " dialog, dialog" + st + ") > :first-child:has(:is(h1, h2, h3, h4, h5, h6))";
        if (s.modal.equals("band")) {
            String bandBg = s.buttons.equals("gradient") || s.background.equals("gradient")
                    ? "linear-gradient(135deg, var(--jrt-btn) 0%, var(--jrt-btn-2) 100%)" : "var(--jrt-btn)";
            r.rule("& .modal-header, " + dialogHead, "background: " + bandBg + ";", "color: var(--jrt-on-primary);",
                    "border-bottom: 0;");
            r.rule("& .modal-header :is(.modal-title, h1, h2, h3, h4, h5, h6), " + dialogHead + " :is(h1, h2, h3, h4, h5, h6, "
                    + "button)", "color: var(--jrt-on-primary);");
            if (pal.get("on-primary").equals("#ffffff")) {
                r.rule("& .modal-header .btn-close, " + dialogHead + " .btn-close",
                        "filter: invert(1) grayscale(1) brightness(2);", "opacity: 0.85;");
            }
        }
        if (pal.dark) {
            r.rule("& .btn-close", "filter: invert(1) grayscale(1) brightness(2);");
            r.rule("& select option", "background-color: var(--jrt-surface);", "color: var(--jrt-text);");
        }
        b.append(":is(").append(st).append(" dialog, dialog").append(st).append(")::backdrop {\n")
                .append("    background: rgba(15, 23, 42, 0.55);\n")
                .append(s.modal.equals("glass") ? "    backdrop-filter: blur(6px);\n" : "").append("}\n");
        b.append("body:has(").append(sc).append(".modal.show, ").append(sc).append(" .modal.show) > .modal-backdrop.show {\n")
                .append("    background-color: rgb(15, 23, 42);\n    opacity: 0.55;\n")
                .append(s.modal.equals("glass") ? "    backdrop-filter: blur(6px);\n" : "").append("}\n");
        if (s.motion) {
            String kf = "jrt-" + name + "-pop";
            b.append(":is(").append(st).append(" dialog, dialog").append(st).append(")[open] {\n    animation: ").append(kf)
                    .append(" 0.2s ease-out;\n}\n");
            b.append("@keyframes ").append(kf).append(" {\n    from {\n        opacity: 0;\n")
                    .append("        transform: translateY(8px) scale(0.98);\n    }\n}\n");
        }

        r.section("Alerts, badges, menus");
        r.rule("& :is(.alert, [role=alert])", "border-radius: var(--jrt-radius);", "border: 1px solid transparent;",
                "border-left-width: 4px;", "padding: calc(var(--jrt-pad-y) * 1.4) calc(var(--jrt-pad-x) * 1.2);",
                "font-weight: 500;");
        String[][] tones = {
            {"success", ".alert-success, [class~=\"bg-green-50\"], [class~=\"bg-emerald-50\"]"},
            {"danger", ".alert-danger, [class~=\"bg-red-50\"], [class~=\"bg-rose-50\"]"},
            {"warning", ".alert-warning, [class~=\"bg-yellow-50\"], [class~=\"bg-amber-50\"]"},
            {"info", ".alert-info, .alert-primary, [class~=\"bg-blue-50\"], [class~=\"bg-indigo-50\"], [class~=\"bg-sky-50\"]"}};
        for (String[] t : tones) {
            r.rule("& :is(" + t[1] + ")", "background-color: var(--jrt-" + t[0] + "-bg);", "color: var(--jrt-" + t[0] + ");",
                    "border-color: color-mix(in srgb, var(--jrt-" + t[0] + ") 25%, transparent);",
                    "border-left: 4px solid var(--jrt-" + t[0] + ");", "border-radius: var(--jrt-radius);");
        }
        r.rule("& :is(.badge, .tag, .chip)", "border-radius: 999px;", "font-weight: 600;", "font-size: 0.75em;",
                "letter-spacing: 0.02em;", "padding: 0.35em 0.75em;");
        r.rule("& .badge:is(.bg-primary, .text-bg-primary)", "background-color: var(--jrt-btn) !important;",
                "color: var(--jrt-on-primary) !important;");
        r.rule("& .progress-bar", "background-color: var(--jrt-btn);");
        r.rule("& .dropdown-menu", "background-color: var(--jrt-surface);", "border: 1px solid var(--jrt-border-soft);",
                "border-radius: var(--jrt-radius);", "box-shadow: var(--jrt-shadow-lg);", "padding: 0.35rem;");
        r.rule("& .dropdown-item", "border-radius: calc(var(--jrt-radius) - 2px);", "color: var(--jrt-text);",
                "padding: 0.45em 0.8em;");
        r.rule("& .dropdown-item:is(:hover, :focus)", "background-color: var(--jrt-hover);", "color: var(--jrt-link);");
        r.rule("& .dropdown-item:is(.active, :active)", "background-color: var(--jrt-btn);", "color: var(--jrt-on-primary);");

        b.append("\n@media (prefers-reduced-motion: reduce) {\n    ").append(sc).append(", ").append(sc).append(" * {\n")
                .append("        transition: none !important;\n        animation: none !important;\n    }\n}\n");
        b.append("@media print {\n    ").append(sc).append(".jrt-page {\n        background: none;\n        padding: 0;\n    }\n    ")
                .append(st).append(" :is(table, .card) {\n        box-shadow: none;\n    }\n}\n");
        return b.toString();
    }

    /** Writes rules with "&" as the theme's (doubled) class; empty declarations are left out. */
    private static final class Rules {
        private final StringBuilder b;
        private final String st;

        Rules(StringBuilder b, String st) {
            this.b = b;
            this.st = st;
        }

        void section(String title) {
            b.append("\n/* ").append(title).append(" */\n");
        }

        void rule(String selector, String... decls) {
            b.append(selector.replace("&", st)).append(" {\n");
            for (String d : decls) {
                if (d == null || d.isBlank()) {
                    continue;
                }
                for (String one : d.split(";\\s*")) {
                    if (!one.isBlank()) {
                        b.append("    ").append(one.strip()).append(";\n");
                    }
                }
            }
            b.append("}\n");
        }
    }

    // ---------------------------------------------------------------- preview

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    /**
     * A page that shows the theme on every kind of control (form, tabs, table with paging, modal, alerts), with
     * the same class names Bootstrap and Laravel's generators use, for the browser. No framework is loaded: what
     * shows is the theme alone.
     */
    public static String preview(String name, ThemeSpec s, String title) {
        String sc = scope(name);
        boolean dark = s.mode.equals("dark");
        StringBuilder h = new StringBuilder();
        h.append("<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n<meta charset=\"utf-8\">\n")
                .append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n<title>Theme preview: ")
                .append(esc(name)).append("</title>\n<style>\n")
                .append("body { margin: 0; padding: 24px; background: ").append(dark ? "#020617" : "#eef1f6")
                .append("; font-family: system-ui, sans-serif; }\n")
                .append(".pv-note { max-width: 1100px; margin: 0 auto 12px; color: ").append(dark ? "#94a3b8" : "#475569")
                .append("; font-size: 13px; }\n")
                .append(".pv-wrap { max-width: 1100px; margin: 0 auto; }\n")
                .append(".pv-row { display: flex; flex-wrap: wrap; gap: 20px; align-items: flex-start; }\n")
                .append(".pv-row > * { flex: 1 1 320px; min-width: 0; }\n")
                .append(".pv-head { display: flex; justify-content: space-between; align-items: center; gap: 12px; ")
                .append("margin-bottom: 18px; flex-wrap: wrap; }\n")
                .append(".pv-head h1 { margin: 0; font-size: 1.6em; }\n.pv-btns { display: flex; gap: 8px; flex-wrap: wrap; }\n")
                .append(".mb { margin-bottom: 14px; } .pv-grid2 { display: grid; grid-template-columns: 1fr 1fr; gap: 12px; }\n")
                .append(".pv-grid2 > div { display: flex; flex-direction: column; gap: 4px; }\n")
                .append(".card { margin-bottom: 20px; } .card-body > * + * { margin-top: 12px; }\n")
                .append(".pv-checks { display: flex; gap: 16px; flex-wrap: wrap; } .pv-checks label { display: flex; gap: 6px; ")
                .append("align-items: center; }\n")
                .append(".modal-dialog { margin: 0; } .modal-content { display: block; }\n")
                .append(".pagination { display: flex; list-style: none; padding: 0; margin: 12px 0 0; }\n")
                .append(".page-link { display: block; text-decoration: none; }\n")
                .append(".modal-header, .modal-footer { display: flex; justify-content: space-between; align-items: center; }\n")
                .append(".modal-footer { justify-content: flex-end; } .modal-title { margin: 0; }\n")
                .append(".nav-tabs { list-style: none; padding: 0; } .nav-tabs .nav-link { display: block; text-decoration: none; }\n")
                .append(".pv-pane { display: none; } .pv-pane.active { display: block; }\n")
                .append("dialog .pv-d-body { padding: 18px 20px; } dialog > div:first-child { display: flex; ")
                .append("justify-content: space-between; align-items: center; padding: 14px 20px; }\n")
                .append("dialog > div:first-child h2 { margin: 0; font-size: 1.15em; }\n")
                .append("dialog .pv-d-foot { display: flex; justify-content: flex-end; gap: 8px; padding: 0 20px 18px; }\n")
                .append(".form-control, .form-select { width: 100%; } th { text-align: left; }\n")
                .append(".form-label { display: block; } .pv-badge { color: var(--jrt-text); background: var(--jrt-surface-2); }\n")
                .append(".btn-close { background: none; border: 0; font-size: 1.4em; line-height: 1; cursor: pointer; color: inherit; }\n")
                .append("</style>\n<style>\n").append(css(name, s)).append("</style>\n</head>\n<body>\n")
                .append("<p class=\"pv-note\">Preview of the theme \"").append(esc(name)).append("\" for ")
                .append(esc(title)).append(". Only the theme is loaded here; your pages also keep their own layout. ")
                .append("Close this tab when done.</p>\n")
                .append("<div class=\"pv-wrap\"><div class=\"").append(sc).append(" jrt-page\">\n")
                .append("<div class=\"pv-head\"><h1>Orders</h1><div class=\"pv-btns\">")
                .append("<button type=\"button\" class=\"btn btn-secondary\">Export</button>")
                .append("<button type=\"button\" class=\"btn btn-outline-primary\">Filters</button>")
                .append("<button type=\"button\" class=\"btn btn-primary\" onclick=\"document.getElementById('pvDialog').showModal()\">")
                .append("+ New order</button></div></div>\n")
                .append("<div class=\"alert alert-success mb\" role=\"alert\">The order was saved.</div>\n")
                .append("<div class=\"pv-row\">\n<div>\n")
                .append("<ul class=\"nav nav-tabs\" role=\"tablist\">")
                .append("<li><a class=\"nav-link active\" role=\"tab\" href=\"#\" data-pv=\"a\">Customer</a></li>")
                .append("<li><a class=\"nav-link\" role=\"tab\" href=\"#\" data-pv=\"b\">Items</a></li>")
                .append("<li><a class=\"nav-link\" role=\"tab\" href=\"#\" data-pv=\"c\">Notes</a></li></ul>\n")
                .append("<div class=\"card\"><div class=\"card-header\">Order details</div><div class=\"card-body\">\n")
                .append("<div class=\"pv-pane active\" id=\"pv-a\"><form onsubmit=\"return false\">\n")
                .append("<div class=\"pv-grid2 mb\"><div><label class=\"form-label\" for=\"pv1\">Customer name</label>")
                .append("<input id=\"pv1\" class=\"form-control\" value=\"Ana Rivera\"></div>")
                .append("<div><label class=\"form-label\" for=\"pv2\">Email</label>")
                .append("<input id=\"pv2\" type=\"email\" class=\"form-control is-invalid\" value=\"ana@\">")
                .append("<div class=\"invalid-feedback\">Write a whole email address.</div></div>")
                .append("<div><label class=\"form-label\" for=\"pv3\">Status</label><select id=\"pv3\" class=\"form-select\">")
                .append("<option>Open</option><option>Paid</option><option>Shipped</option></select></div>")
                .append("<div><label class=\"form-label\" for=\"pv4\">Date</label><input id=\"pv4\" type=\"date\" ")
                .append("class=\"form-control\" value=\"2026-12-24\"></div></div>\n")
                .append("<div class=\"mb\"><label class=\"form-label\" for=\"pv5\">Notes</label><textarea id=\"pv5\" ")
                .append("class=\"form-control\" placeholder=\"Anything the warehouse should know\"></textarea>")
                .append("<div class=\"form-text\">Shown on the packing slip.</div></div>\n")
                .append("<div class=\"pv-checks mb\"><label class=\"form-check-label\"><input type=\"checkbox\" ")
                .append("class=\"form-check-input\" checked> Gift wrap</label><label class=\"form-check-label\">")
                .append("<input type=\"radio\" name=\"pvr\" class=\"form-check-input\" checked> Standard</label>")
                .append("<label class=\"form-check-label\"><input type=\"radio\" name=\"pvr\" class=\"form-check-input\"> ")
                .append("Express</label></div>\n")
                .append("<div class=\"mb\"><label class=\"form-label\" for=\"pv6\">Invoice</label><input id=\"pv6\" ")
                .append("type=\"file\" class=\"form-control\"></div>\n")
                .append("<div class=\"pv-btns\"><button type=\"submit\" class=\"btn btn-primary\">Save</button>")
                .append("<button type=\"button\" class=\"btn btn-secondary\">Cancel</button>")
                .append("<button type=\"button\" class=\"btn btn-danger\">Delete</button></div>\n</form></div>\n")
                .append("<div class=\"pv-pane\" id=\"pv-b\"><p>Line items go here.</p></div>\n")
                .append("<div class=\"pv-pane\" id=\"pv-c\"><p class=\"text-muted\">No notes yet.</p></div>\n")
                .append("</div></div>\n</div>\n<div>\n")
                .append("<div class=\"modal-dialog mb\"><div class=\"modal-content\"><div class=\"modal-header\">")
                .append("<h5 class=\"modal-title\">Delete the order?</h5><button type=\"button\" class=\"btn-close\" ")
                .append("aria-label=\"Close\">&times;</button></div><div class=\"modal-body\"><p>This cannot be undone. ")
                .append("The customer gets an email.</p><label class=\"form-label\" for=\"pv7\">Reason</label>")
                .append("<input id=\"pv7\" class=\"form-control\" placeholder=\"Optional\"></div>")
                .append("<div class=\"modal-footer\"><button type=\"button\" class=\"btn btn-secondary\">Keep it</button>")
                .append("<button type=\"button\" class=\"btn btn-danger\">Delete</button></div></div></div>\n")
                .append("<div class=\"alert alert-warning\" role=\"alert\">2 orders wait for payment.</div>\n")
                .append("</div>\n</div>\n")
                .append("<div class=\"table-responsive\"><table class=\"table\"><thead><tr><th>Order</th><th>Customer</th>")
                .append("<th>Status</th><th>Total</th><th></th></tr></thead><tbody>\n");
        String[][] rows = {{"#1042", "Ana Rivera", "Paid", "$120.00"}, {"#1043", "Luis Ortiz", "Open", "$89.50"},
            {"#1044", "Carmen Diaz", "Shipped", "$310.25"}, {"#1045", "Pedro Santos", "Open", "$45.00"},
            {"#1046", "Maria Lopez", "Paid", "$76.80"}};
        for (String[] r : rows) {
            h.append("<tr><td><a href=\"#\">").append(r[0]).append("</a></td><td>").append(r[1])
                    .append("</td><td><span class=\"badge ").append(r[2].equals("Paid") ? "bg-primary" : "pv-badge")
                    .append("\">").append(r[2]).append("</span></td><td>").append(r[3])
                    .append("</td><td style=\"text-align: right\"><button type=\"button\" class=\"btn btn-sm ")
                    .append("btn-outline-primary\">Edit</button></td></tr>\n");
        }
        h.append("</tbody></table></div>\n")
                .append("<ul class=\"pagination\"><li class=\"page-item disabled\"><a class=\"page-link\" href=\"#\">")
                .append("Previous</a></li><li class=\"page-item active\"><a class=\"page-link\" href=\"#\">1</a></li>")
                .append("<li class=\"page-item\"><a class=\"page-link\" href=\"#\">2</a></li><li class=\"page-item\">")
                .append("<a class=\"page-link\" href=\"#\">Next</a></li></ul>\n")
                .append("<dialog id=\"pvDialog\" aria-labelledby=\"pvDialogTitle\" style=\"width: 100%; max-width: 520px; ")
                .append("padding: 0\"><div><h2 id=\"pvDialogTitle\">New order</h2><form method=\"dialog\">")
                .append("<button type=\"submit\" class=\"btn-close\" aria-label=\"Close\">&times;</button></form></div>")
                .append("<div class=\"pv-d-body\"><label class=\"form-label\" for=\"pv8\">Customer</label>")
                .append("<input id=\"pv8\" class=\"form-control\" autofocus></div><form method=\"dialog\" ")
                .append("class=\"pv-d-foot\"><button type=\"submit\" class=\"btn btn-secondary\" value=\"no\">Cancel</button>")
                .append("<button type=\"submit\" class=\"btn btn-primary\">Create</button></form></dialog>\n")
                .append("</div></div>\n<script>\n")
                .append("document.querySelectorAll('[data-pv]').forEach(function (a) {\n")
                .append("  a.addEventListener('click', function (e) {\n    e.preventDefault();\n")
                .append("    document.querySelectorAll('[data-pv]').forEach(function (x) { x.classList.remove('active'); ")
                .append("x.setAttribute('aria-selected', 'false'); });\n")
                .append("    document.querySelectorAll('.pv-pane').forEach(function (x) { x.classList.remove('active'); });\n")
                .append("    a.classList.add('active');\n    a.setAttribute('aria-selected', 'true');\n")
                .append("    document.getElementById('pv-' + a.dataset.pv).classList.add('active');\n  });\n});\n")
                .append("</script>\n</body>\n</html>\n");
        return h.toString();
    }
}
