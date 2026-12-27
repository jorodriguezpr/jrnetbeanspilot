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
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.microrepair.jrnetbeanspilot.laravel.Json;

/**
 * 0.11.0: the settings of a theme of the Style expert (colors, font, shape, spacing). Every choice has a small
 * fixed list of values, so any mix of them still looks consistent: the stylesheet is made from these settings only.
 * The settings are kept as JSON in the first line of the theme's stylesheet, so the wizard can open them again.
 */
public final class ThemeSpec {

    /** A font the wizard offers: its name, the CSS font stack and the Google Fonts family ("" = system font). */
    public static final class Font {
        public final String key;
        public final String label;
        public final String stack;
        public final String google;

        Font(String key, String label, String stack, String google) {
            this.key = key;
            this.label = label;
            this.stack = stack;
            this.google = google;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static final String SANS = "ui-sans-serif, system-ui, -apple-system, \"Segoe UI\", Roboto, \"Helvetica Neue\", "
            + "Arial, sans-serif";
    private static final String SERIF = "Georgia, Cambria, \"Times New Roman\", Times, serif";

    public static final List<Font> FONTS = List.of(
            new Font("system", "System font (no download)", SANS, ""),
            new Font("inter", "Inter", "\"Inter\", " + SANS, "Inter:wght@400;500;600;700"),
            new Font("poppins", "Poppins", "\"Poppins\", " + SANS, "Poppins:wght@400;500;600;700"),
            new Font("nunito", "Nunito", "\"Nunito\", " + SANS, "Nunito:wght@400;500;600;700"),
            new Font("roboto", "Roboto", "\"Roboto\", " + SANS, "Roboto:wght@400;500;700"),
            new Font("open-sans", "Open Sans", "\"Open Sans\", " + SANS, "Open+Sans:wght@400;500;600;700"),
            new Font("lato", "Lato", "\"Lato\", " + SANS, "Lato:wght@400;700"),
            new Font("montserrat", "Montserrat", "\"Montserrat\", " + SANS, "Montserrat:wght@400;500;600;700"),
            new Font("dm-sans", "DM Sans", "\"DM Sans\", " + SANS, "DM+Sans:wght@400;500;600;700"),
            new Font("manrope", "Manrope", "\"Manrope\", " + SANS, "Manrope:wght@400;500;600;700"),
            new Font("plus-jakarta", "Plus Jakarta Sans", "\"Plus Jakarta Sans\", " + SANS,
                    "Plus+Jakarta+Sans:wght@400;500;600;700"),
            new Font("source-sans", "Source Sans 3", "\"Source Sans 3\", " + SANS, "Source+Sans+3:wght@400;500;600;700"),
            new Font("merriweather", "Merriweather (serif)", "\"Merriweather\", " + SERIF, "Merriweather:wght@400;700"),
            new Font("playfair", "Playfair Display (serif, for titles)", "\"Playfair Display\", " + SERIF,
                    "Playfair+Display:wght@500;600;700"),
            new Font("georgia", "Georgia (serif, no download)", SERIF, ""));

    /** The gray family of borders, text and backgrounds. */
    public static final Map<String, String> NEUTRALS = new LinkedHashMap<>();

    static {
        NEUTRALS.put("slate", "#64748b");
        NEUTRALS.put("gray", "#6b7280");
        NEUTRALS.put("zinc", "#71717a");
        NEUTRALS.put("stone", "#78716c");
        NEUTRALS.put("blue-gray", "#5b6b84");
    }

    public static final List<String> MODES = List.of("light", "dark");
    public static final List<String> BACKGROUNDS = List.of("plain", "tint", "gradient");
    public static final List<String> SIZES = List.of("14", "15", "16");
    public static final List<String> RADII = List.of("sharp", "rounded", "soft", "pill");
    public static final List<String> DENSITIES = List.of("compact", "comfortable", "spacious");
    public static final List<String> SHADOWS = List.of("flat", "soft", "raised");
    public static final List<String> INPUTS = List.of("outlined", "filled", "underlined");
    public static final List<String> BUTTONS = List.of("solid", "gradient", "soft", "outline");
    public static final List<String> TABLES = List.of("striped", "lined", "cards");
    public static final List<String> HEADERS = List.of("light", "color", "dark");
    public static final List<String> TABS = List.of("underline", "pills", "boxed");
    public static final List<String> MODALS = List.of("clean", "band", "glass");

    // the settings
    public String preset = "ocean";
    public String primary = "#2563eb";
    public String accent = "#06b6d4";
    public String neutral = "slate";
    public String mode = "light";
    public String background = "tint";
    public String font = "inter";
    /** "same" = the body font. */
    public String headingFont = "same";
    public boolean googleFonts = true;
    public int size = 15;
    public String radius = "rounded";
    public String density = "comfortable";
    public String shadow = "soft";
    public String inputs = "outlined";
    public String buttons = "solid";
    public String table = "striped";
    public String header = "light";
    public String tabs = "underline";
    public String modal = "band";
    public boolean motion = true;

    /** A look to start from. */
    public static final class Preset {
        public final String key;
        public final String label;
        public final String about;
        final Map<String, Object> values;

        Preset(String key, String label, String about, Object... kv) {
            this.key = key;
            this.label = label;
            this.about = about;
            this.values = Json.obj(kv);
        }

        public ThemeSpec spec() {
            ThemeSpec s = new ThemeSpec();
            s.merge(values);
            s.preset = key;
            return s;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public static final List<Preset> PRESETS = List.of(
            new Preset("ocean", "Ocean", "Blue and cyan, light and fresh: a safe choice for most apps",
                    "primary", "#2563eb", "accent", "#06b6d4", "neutral", "slate", "background", "tint", "font", "inter",
                    "buttons", "solid", "header", "light", "tabs", "underline", "modal", "band", "radius", "rounded"),
            new Preset("royal", "Royal", "Indigo and violet with gradient buttons: modern and bold",
                    "primary", "#4f46e5", "accent", "#a855f7", "neutral", "slate", "background", "gradient", "font",
                    "plus-jakarta", "buttons", "gradient", "header", "color", "tabs", "pills", "modal", "band", "radius",
                    "soft", "shadow", "raised"),
            new Preset("forest", "Forest", "Emerald and teal, calm and natural",
                    "primary", "#059669", "accent", "#0d9488", "neutral", "stone", "background", "tint", "font", "nunito",
                    "buttons", "solid", "header", "light", "tabs", "boxed", "modal", "clean", "radius", "soft"),
            new Preset("sunset", "Sunset", "Orange and pink, warm and lively",
                    "primary", "#ea580c", "accent", "#db2777", "neutral", "stone", "background", "gradient", "font",
                    "poppins", "buttons", "gradient", "header", "color", "tabs", "pills", "modal", "band", "radius", "pill",
                    "shadow", "raised"),
            new Preset("candy", "Candy", "Pink and purple, playful with round shapes",
                    "primary", "#db2777", "accent", "#8b5cf6", "neutral", "zinc", "background", "gradient", "font", "nunito",
                    "buttons", "soft", "header", "color", "tabs", "pills", "modal", "glass", "radius", "pill"),
            new Preset("corporate", "Corporate", "Navy and slate, serious and clean: for business and finance",
                    "primary", "#1e40af", "accent", "#0f766e", "neutral", "slate", "background", "plain", "font",
                    "source-sans", "buttons", "solid", "header", "dark", "tabs", "underline", "modal", "clean", "radius",
                    "sharp", "shadow", "soft", "density", "compact", "table", "lined"),
            new Preset("clinic", "Clinic", "Teal and sky, light and clear: for health and care apps",
                    "primary", "#0f766e", "accent", "#0284c7", "neutral", "blue-gray", "background", "tint", "font",
                    "open-sans", "buttons", "solid", "header", "light", "tabs", "boxed", "modal", "band", "radius", "rounded",
                    "density", "spacious"),
            new Preset("midnight", "Midnight", "Dark mode with cyan and violet accents",
                    "primary", "#06b6d4", "accent", "#8b5cf6", "neutral", "slate", "mode", "dark", "background", "gradient",
                    "font", "inter", "buttons", "gradient", "header", "dark", "tabs", "pills", "modal", "glass", "radius",
                    "soft", "shadow", "raised"),
            new Preset("graphite", "Graphite", "Dark gray with an amber accent, quiet and elegant",
                    "primary", "#f59e0b", "accent", "#f97316", "neutral", "zinc", "mode", "dark", "background", "plain",
                    "font", "dm-sans", "buttons", "solid", "header", "dark", "tabs", "underline", "modal", "clean", "radius",
                    "rounded"),
            new Preset("elegant", "Elegant", "Plum with serif titles, refined",
                    "primary", "#7e22ce", "accent", "#be185d", "neutral", "stone", "background", "tint", "font", "lato",
                    "headingFont", "playfair", "buttons", "outline", "header", "light", "tabs", "underline", "modal",
                    "clean", "radius", "sharp", "density", "spacious"));

    public static Preset preset(String key) {
        for (Preset p : PRESETS) {
            if (p.key.equals(key)) {
                return p;
            }
        }
        return PRESETS.get(0);
    }

    public static Font fontOf(String key) {
        for (Font f : FONTS) {
            if (f.key.equals(key)) {
                return f;
            }
        }
        return FONTS.get(0);
    }

    public Font bodyFont() {
        return fontOf(font);
    }

    public Font titleFont() {
        return headingFont == null || headingFont.equals("same") ? bodyFont() : fontOf(headingFont);
    }

    public ThemeSpec copy() {
        ThemeSpec s = new ThemeSpec();
        s.merge(toMap());
        return s;
    }

    public Map<String, Object> toMap() {
        return Json.obj("preset", preset, "primary", primary, "accent", accent, "neutral", neutral, "mode", mode,
                "background", background, "font", font, "headingFont", headingFont, "googleFonts", googleFonts, "size",
                size, "radius", radius, "density", density, "shadow", shadow, "inputs", inputs, "buttons", buttons,
                "table", table, "header", header, "tabs", tabs, "modal", modal, "motion", motion);
    }

    public String toJson() {
        return Json.write(toMap());
    }

    private static final Pattern HEX = Pattern.compile("#?([0-9a-fA-F]{6}|[0-9a-fA-F]{3})");

    /** "#abc" or "aabbcc" -> "#aabbcc"; null when it is not a color. */
    public static String hex(String v) {
        if (v == null) {
            return null;
        }
        Matcher m = HEX.matcher(v.strip());
        if (!m.matches()) {
            return null;
        }
        String h = m.group(1).toLowerCase(Locale.ROOT);
        if (h.length() == 3) {
            h = "" + h.charAt(0) + h.charAt(0) + h.charAt(1) + h.charAt(1) + h.charAt(2) + h.charAt(2);
        }
        return "#" + h;
    }

    private static String pick(Object v, List<String> allowed, String def) {
        String s = v == null ? "" : String.valueOf(v).strip().toLowerCase(Locale.ROOT);
        return allowed.contains(s) ? s : def;
    }

    /** Takes the known keys with allowed values from {@code m}; anything else is ignored. */
    public ThemeSpec merge(Map<String, Object> m) {
        if (m == null) {
            return this;
        }
        if (m.get("preset") != null) {
            preset = String.valueOf(m.get("preset"));
        }
        String p = hex(m.get("primary") == null ? null : String.valueOf(m.get("primary")));
        primary = p == null ? primary : p;
        String a = hex(m.get("accent") == null ? null : String.valueOf(m.get("accent")));
        accent = a == null ? accent : a;
        neutral = pick(m.get("neutral"), new ArrayList<>(NEUTRALS.keySet()), neutral);
        mode = pick(m.get("mode"), MODES, mode);
        background = pick(m.get("background"), BACKGROUNDS, background);
        List<String> fontKeys = new ArrayList<>();
        FONTS.forEach(f -> fontKeys.add(f.key));
        font = pick(m.get("font"), fontKeys, font);
        List<String> heads = new ArrayList<>(fontKeys);
        heads.add("same");
        headingFont = pick(m.get("headingFont"), heads, headingFont);
        if (m.get("googleFonts") instanceof Boolean) {
            googleFonts = (Boolean) m.get("googleFonts");
        }
        size = Integer.parseInt(pick(m.get("size") instanceof Number ? String.valueOf(((Number) m.get("size")).intValue())
                : m.get("size"), SIZES, String.valueOf(size)));
        radius = pick(m.get("radius"), RADII, radius);
        density = pick(m.get("density"), DENSITIES, density);
        shadow = pick(m.get("shadow"), SHADOWS, shadow);
        inputs = pick(m.get("inputs"), INPUTS, inputs);
        buttons = pick(m.get("buttons"), BUTTONS, buttons);
        table = pick(m.get("table"), TABLES, table);
        header = pick(m.get("header"), HEADERS, header);
        tabs = pick(m.get("tabs"), TABS, tabs);
        modal = pick(m.get("modal"), MODALS, modal);
        if (m.get("motion") instanceof Boolean) {
            motion = (Boolean) m.get("motion");
        }
        return this;
    }

    /** The settings of a theme stylesheet (its first comment), or null when it has none. */
    public static ThemeSpec fromCss(String css) {
        if (css == null) {
            return null;
        }
        Matcher m = Pattern.compile("/\\*\\s*jrtheme:(\\{.*?\\})\\s*\\*/").matcher(css);
        if (!m.find()) {
            return null;
        }
        Map<String, Object> map = Json.parseObjectOrNull(m.group(1));
        return map == null ? null : new ThemeSpec().merge(map);
    }

    // ---------------------------------------------------------------- words

    private static final Object[][] COLOR_WORDS = {
        {"(?:navy|marino)", "#1e3a8a"}, {"(?:sky|celeste)", "#0284c7"}, {"(?:blue|azul)", "#2563eb"},
        {"(?:indigo|[ií]ndigo|a[nñ]il)", "#4f46e5"}, {"(?:violet|violeta)", "#7c3aed"},
        {"(?:purple|morado|p[uú]rpura|lila)", "#9333ea"}, {"(?:plum|ciruela)", "#7e22ce"},
        {"(?:pink|rosa|rosado|fucsia|fuchsia|magenta)", "#db2777"}, {"(?:red|rojo|roja)", "#dc2626"},
        {"(?:wine|vino|burgundy|bordeaux|granate)", "#9f1239"}, {"(?:orange|naranja|anaranjado)", "#ea580c"},
        {"(?:amber|[aá]mbar|gold|dorado|oro)", "#d97706"}, {"(?:yellow|amarillo)", "#ca8a04"},
        {"(?:lime|lima)", "#65a30d"}, {"(?:green|verde)", "#16a34a"}, {"(?:emerald|esmeralda)", "#059669"},
        {"(?:teal|turquesa|verde azulado)", "#0d9488"}, {"(?:cyan|cian|aqua)", "#0891b2"},
        {"(?:brown|marr[oó]n|caf[eé]|chocolate)", "#92400e"}, {"(?:gr[ae]y|gris|silver|plata)", "#475569"},
        {"(?:black|negro|negra)", "#111827"}};

    private static String k(int colorWord) {
        return (String) COLOR_WORDS[colorWord][1];
    }

    /** What {@link #describe} understood and changed. */
    public static final class Words {
        public final List<String> understood = new ArrayList<>();
        public boolean any() {
            return !understood.isEmpty();
        }
    }

    /**
     * Applies the words of a description ("modern dark purple with round buttons", "elegante azul marino") to these
     * settings, without AI: looks, colors (first = main, second = accent), light/dark, fonts, corners, spacing,
     * buttons, tables. Unknown words are ignored.
     */
    public Words describe(String text) {
        Words w = new Words();
        String t = " " + SpecParser.plain(text == null ? "" : text).toLowerCase(Locale.ROOT) + " ";
        for (Preset p : PRESETS) {
            if (Pattern.compile("\\b" + p.key + "\\b").matcher(t).find()) {
                merge(p.values);
                preset = p.key;
                w.understood.add("the " + p.label + " look");
            }
        }
        Object[][] moods = {
            {"(?:corporat\\w*|business|empresa\\w*|serious|serio|formal|professional|profesional|bank|banco|finan\\w*)",
                "corporate"},
            {"(?:playful|fun|divertid\\w*|kids?|ni[nñ][oa]s|infantil|candy)", "candy"},
            {"(?:elegan\\w*|luxury|lujo\\w*|refined|refinad\\w*|classy)", "elegant"},
            {"(?:medical|m[eé]dic\\w*|clinic\\w*|cl[ií]nic\\w*|health|salud|hospital|care)", "clinic"},
            {"(?:nature|natural|eco|green ?tech|fresh|fresco)", "forest"},
            {"(?:warm|c[aá]lid\\w*|vibrant\\w*|vibrante|energ\\w*)", "sunset"}};
        for (Object[] mo : moods) {
            if (!w.understood.toString().contains("look") && Pattern.compile("\\b" + mo[0] + "\\b").matcher(t).find()) {
                Preset p = preset((String) mo[1]);
                merge(p.values);
                preset = p.key;
                w.understood.add("the " + p.label + " look");
            }
        }
        if (Pattern.compile("\\b(?:dark|oscur\\w*|night|noche|negro)\\b").matcher(t).find()) {
            mode = "dark";
            w.understood.add("dark mode");
        } else if (Pattern.compile("\\b(?:light|claro|clara|white|blanco|bright)\\b").matcher(t).find()) {
            mode = "light";
            w.understood.add("light mode");
        }
        List<int[]> found = new ArrayList<>();
        for (int k = 0; k < COLOR_WORDS.length; k++) {
            Matcher m = Pattern.compile("\\b" + COLOR_WORDS[k][0] + "\\b").matcher(t);
            if (m.find()) {
                found.add(new int[] {m.start(), k});
            }
        }
        found.sort((x, y) -> Integer.compare(x[0], y[0]));
        // "azul marino", "navy blue", "sky blue": the compound color, not plain blue
        if (found.stream().anyMatch(f -> k(f[1]).equals("#1e3a8a") || k(f[1]).equals("#0284c7"))) {
            found.removeIf(f -> k(f[1]).equals("#2563eb"));
        }
        // "black" only sets the mode when it is the only color
        if (found.size() > 1) {
            found.removeIf(f -> ((String) COLOR_WORDS[f[1]][1]).equals("#111827"));
        }
        if (!found.isEmpty()) {
            primary = (String) COLOR_WORDS[found.get(0)[1]][1];
            w.understood.add("main color " + primary);
            if (found.size() > 1) {
                accent = (String) COLOR_WORDS[found.get(1)[1]][1];
                w.understood.add("accent color " + accent);
            }
        }
        Matcher hx = Pattern.compile("#[0-9a-f]{6}\\b|#[0-9a-f]{3}\\b").matcher(t);
        List<String> hexes = new ArrayList<>();
        while (hx.find()) {
            hexes.add(hex(hx.group()));
        }
        if (!hexes.isEmpty()) {
            primary = hexes.get(0);
            w.understood.add("main color " + primary);
            if (hexes.size() > 1) {
                accent = hexes.get(1);
                w.understood.add("accent color " + accent);
            }
        }
        for (Font f : FONTS) {
            String name = f.label.replaceAll(" \\(.*", "").toLowerCase(Locale.ROOT);
            if (!f.key.equals("system") && t.contains(" " + name + " ")) {
                font = f.key;
                w.understood.add("font " + f.label);
            }
        }
        if (Pattern.compile("\\bserif\\b|\\bcon serifa").matcher(t).find() && !t.contains("sans")) {
            headingFont = "playfair";
            w.understood.add("serif titles");
        }
        Object[][] simple = {
            {"(?:round\\w*|redond\\w*|pill|p[ií]ldora|soft corners|curv\\w*)", "radius", "pill", "round shapes"},
            {"(?:square|cuadrad\\w*|sharp|rect\\w*|straight)", "radius", "sharp", "square corners"},
            {"(?:compact\\w*|dense|dens[oa]|tight|apretad\\w*)", "density", "compact", "compact spacing"},
            {"(?:spacious|espacios\\w*|airy|roomy|amplio|amplia|aireado)", "density", "spacious", "more space"},
            {"(?:gradient\\w*|degradad\\w*)", "buttons", "gradient", "gradient buttons"},
            {"(?:outline\\w*|bordes? solo|contorno)", "buttons", "outline", "outline buttons"},
            {"(?:flat|plan[oa]|minimal\\w*|m[ií]nim\\w*)", "shadow", "flat", "flat (no shadows)"},
            {"(?:shadow\\w*|sombra\\w*|depth|profundidad|3d)", "shadow", "raised", "deeper shadows"},
            {"(?:striped|rayad\\w*|zebra|cebra)", "table", "striped", "striped tables"},
            {"(?:card ?rows|filas? como tarjetas|cards)", "table", "cards", "rows as cards"},
            {"(?:glass\\w*|blur|vidrio|cristal)", "modal", "glass", "glass modals"},
            {"(?:big|larger|grande|bigger|legible|readable)", "size", "16", "bigger text"},
            {"(?:small text|small font|letra peque\\w*|smaller)", "size", "14", "smaller text"},
            {"(?:filled inputs?|campos rellen\\w*)", "inputs", "filled", "filled inputs"},
            {"(?:underlined?|subrayad\\w*|material)", "inputs", "underlined", "underlined inputs"}};
        for (Object[] s : simple) {
            if (Pattern.compile("\\b" + s[0] + "\\b").matcher(t).find()) {
                merge(Json.obj((String) s[1], s[1].equals("size") ? Integer.valueOf((String) s[2]) : s[2]));
                w.understood.add((String) s[3]);
            }
        }
        return w;
    }

    /** The JSON keys and values Copilot may answer with (for a description the words do not cover). */
    public static String aiCatalog() {
        StringBuilder b = new StringBuilder();
        b.append("primary, accent: colors as #rrggbb\n");
        b.append("neutral: ").append(String.join("|", NEUTRALS.keySet())).append('\n');
        b.append("mode: ").append(String.join("|", MODES)).append('\n');
        b.append("background: ").append(String.join("|", BACKGROUNDS)).append('\n');
        List<String> keys = new ArrayList<>();
        FONTS.forEach(f -> keys.add(f.key));
        b.append("font: ").append(String.join("|", keys)).append('\n');
        b.append("headingFont: same|").append(String.join("|", keys)).append('\n');
        b.append("size: 14|15|16\n");
        b.append("radius: ").append(String.join("|", RADII)).append('\n');
        b.append("density: ").append(String.join("|", DENSITIES)).append('\n');
        b.append("shadow: ").append(String.join("|", SHADOWS)).append('\n');
        b.append("inputs: ").append(String.join("|", INPUTS)).append('\n');
        b.append("buttons: ").append(String.join("|", BUTTONS)).append('\n');
        b.append("table: ").append(String.join("|", TABLES)).append('\n');
        b.append("header: ").append(String.join("|", HEADERS)).append('\n');
        b.append("tabs: ").append(String.join("|", TABS)).append('\n');
        b.append("modal: ").append(String.join("|", MODALS)).append('\n');
        return b.toString();
    }

    /** The settings Copilot answered (the first JSON object in the text), or null. */
    public static Map<String, Object> fromAnswer(String answer) {
        if (answer == null) {
            return null;
        }
        int a = answer.indexOf('{');
        int z = answer.lastIndexOf('}');
        return a < 0 || z <= a ? null : Json.parseObjectOrNull(answer.substring(a, z + 1));
    }
}
