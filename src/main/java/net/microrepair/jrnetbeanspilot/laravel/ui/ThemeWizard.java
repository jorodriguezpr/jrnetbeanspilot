// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo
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
package net.microrepair.jrnetbeanspilot.laravel.ui;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.Insets;
import java.awt.Paint;
import java.awt.RenderingHints;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JColorChooser;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingWorker;
import net.microrepair.jrnetbeanspilot.laravel.expert.ThemeCss;
import net.microrepair.jrnetbeanspilot.laravel.expert.ThemeSpec;
import net.microrepair.jrnetbeanspilot.laravel.expert.ThemeStyler;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;

/**
 * 0.11.0: the Style expert's wizard: (1) what to style, (2) a look to start from or words that describe it, (3)
 * colors, (4) font and size, (5) shape, (6) the check (contrast) and a summary. A drawing on the right shows the
 * theme while it is chosen, and "Preview in the browser" shows it on a full sample page. Apply works at any step.
 */
public final class ThemeWizard {

    private ThemeWizard() {
    }

    /** A value of a setting and the words the developer sees. */
    private static final class Choice {
        final String value;
        final String label;

        Choice(String value, String label) {
            this.value = value;
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private static JComboBox<Choice> combo(String... valueLabel) {
        JComboBox<Choice> c = new JComboBox<>();
        for (int k = 0; k + 1 < valueLabel.length; k += 2) {
            c.addItem(new Choice(valueLabel[k], valueLabel[k + 1]));
        }
        return c;
    }

    private static void select(JComboBox<Choice> c, String value) {
        for (int k = 0; k < c.getItemCount(); k++) {
            if (c.getItemAt(k).value.equals(value)) {
                c.setSelectedIndex(k);
                return;
            }
        }
    }

    private static String value(JComboBox<Choice> c) {
        Choice ch = (Choice) c.getSelectedItem();
        return ch == null ? "" : ch.value;
    }

    static Color color(String css) {
        String h = ThemeSpec.hex(css);
        if (h != null) {
            return Color.decode(h);
        }
        Matcher m = Pattern.compile("rgba?\\(\\s*(\\d+)\\s*,\\s*(\\d+)\\s*,\\s*(\\d+)(?:\\s*,\\s*([\\d.]+))?").matcher(
                css == null ? "" : css);
        if (m.find()) {
            int a = m.group(4) == null ? 255 : (int) Math.round(Double.parseDouble(m.group(4)) * 255);
            return new Color(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)), Integer.parseInt(m.group(3)), a);
        }
        return new Color(0, 0, 0, 0);
    }

    private static String hex(Color c) {
        return String.format(Locale.ROOT, "#%02x%02x%02x", c.getRed(), c.getGreen(), c.getBlue());
    }

    private static final Set<String> INSTALLED = new HashSet<>(Arrays.asList(
            GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));

    /** The font for the drawing: the theme's font when this computer has it, else a similar one. */
    static Font awtFont(ThemeSpec.Font f, int style, int size) {
        String name = f.label.replaceAll(" \\(.*", "");
        if (INSTALLED.contains(name)) {
            return new Font(name, style, size);
        }
        boolean serif = f.stack.contains("serif") && !f.stack.contains("sans-serif");
        return new Font(serif ? Font.SERIF : Font.SANS_SERIF, style, size);
    }

    // ---------------------------------------------------------------- the drawing

    /** A small picture of the theme: a page with tabs, a form, buttons, a table and a modal. */
    static final class Picture extends JComponent {
        private ThemeSpec spec = new ThemeSpec();

        Picture() {
            setPreferredSize(new Dimension(430, 430));
        }

        void show(ThemeSpec s) {
            spec = s.copy();
            repaint();
        }

        private static int px(String v, int def) {
            Matcher m = Pattern.compile("(\\d+)px").matcher(v == null ? "" : v);
            return m.find() ? Math.min(24, Integer.parseInt(m.group(1))) : def;
        }

        @Override
        protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            ThemeCss.Palette p = ThemeCss.palette(spec);
            boolean dark = p.dark;
            int w = getWidth();
            int h = getHeight();
            Color surface = color(p.get("surface"));
            Color text = color(p.get("text"));
            Color muted = color(p.get("muted"));
            Color border = color(p.get("border"));
            Color soft = color(p.get("border-soft"));
            Color btn = color(p.get("btn"));
            Color btn2 = color(p.get("btn-2"));
            Color on = color(p.get("on-primary"));
            Color link = color(p.get("link"));
            int r = px(p.get("radius"), 8);
            int rl = px(p.get("radius-lg"), 12);
            int rb = p.get("radius-btn").equals("999px") ? 999 : px(p.get("radius-btn"), 8);
            // page background
            Paint bg;
            Color base = dark ? color(ThemeCss.mix(ThemeSpec.NEUTRALS.getOrDefault(spec.neutral, "#64748b"), "#000000", 0.82))
                    : new Color(0xeef1f6);
            if (spec.background.equals("gradient")) {
                Color c1 = color(dark ? ThemeCss.mix(hex(base), spec.primary, 0.18) : ThemeCss.mix(spec.primary, "#ffffff", 0.90));
                Color c2 = color(dark ? ThemeCss.mix(hex(base), spec.accent, 0.18) : ThemeCss.mix(spec.accent, "#ffffff", 0.90));
                bg = new GradientPaint(0, 0, c1, w, h, c2);
            } else if (spec.background.equals("tint")) {
                bg = color(dark ? ThemeCss.mix(hex(base), spec.primary, 0.07) : ThemeCss.mix(spec.primary, "#ffffff", 0.955));
            } else {
                bg = dark ? base : Color.WHITE;
            }
            g.setPaint(bg);
            g.fillRoundRect(0, 0, w, h, 14, 14);
            Font body = awtFont(spec.bodyFont(), Font.PLAIN, 12);
            Font bold = awtFont(spec.bodyFont(), Font.BOLD, 12);
            Font title = awtFont(spec.titleFont(), Font.BOLD, 19);
            int pad = spec.density.equals("compact") ? 12 : spec.density.equals("spacious") ? 20 : 16;
            int x = 16;
            int y = 16;
            g.setFont(title);
            g.setColor(color(p.get("heading")));
            g.drawString("Orders", x, y + 18);
            // header buttons
            int bx = w - 16 - 92;
            button(g, bx, y, 92, 28, rb, "primary", "+ New order", bold, p, btn, btn2, on, link);
            button(g, bx - 78, y, 70, 28, rb, "secondary", "Export", bold, p, btn, btn2, on, link);
            y += 44;
            // card with tabs and a form
            int cw = w - 32;
            int ch = 150;
            shadow(g, x, y, cw, ch, rl);
            g.setColor(surface);
            g.fillRoundRect(x, y, cw, ch, rl * 2, rl * 2);
            g.setColor(soft);
            g.drawRoundRect(x, y, cw, ch, rl * 2, rl * 2);
            int tx = x + pad;
            int ty = y + 12;
            g.setFont(bold);
            String[] tabs = {"Customer", "Items", "Notes"};
            if (spec.tabs.equals("boxed")) {
                g.setColor(color(p.get("surface-2")));
                g.fillRoundRect(tx - 4, ty - 4, 222, 30, r * 2 + 6, r * 2 + 6);
            }
            for (int k = 0; k < tabs.length; k++) {
                int tw = g.getFontMetrics().stringWidth(tabs[k]) + 22;
                boolean act = k == 0;
                if (act && spec.tabs.equals("pills")) {
                    g.setPaint(spec.buttons.equals("gradient") ? new GradientPaint(tx, 0, btn, tx + tw, 0, btn2) : btn);
                    g.fillRoundRect(tx, ty, tw, 22, 22, 22);
                } else if (act && spec.tabs.equals("boxed")) {
                    g.setColor(surface);
                    g.fillRoundRect(tx, ty, tw, 22, r * 2, r * 2);
                }
                g.setColor(act ? (spec.tabs.equals("pills") ? on : spec.tabs.equals("boxed") ? color(p.get("heading")) : link)
                        : muted);
                g.drawString(tabs[k], tx + 11, ty + 15);
                if (act && spec.tabs.equals("underline")) {
                    g.setColor(color(spec.primary));
                    g.fillRect(tx, ty + 22, tw, 2);
                }
                tx += tw + 6;
            }
            if (spec.tabs.equals("underline")) {
                g.setColor(soft);
                g.fillRect(x + pad, ty + 24, cw - 2 * pad, 1);
            }
            int fy = ty + 40;
            int fw = (cw - 2 * pad - 12) / 2;
            field(g, x + pad, fy, fw, "Customer name", "Ana Rivera", false, p, r, body);
            field(g, x + pad + fw + 12, fy, fw, "Email", "ana@example.com", true, p, r, body);
            int by = fy + 62;
            button(g, x + pad, by, 70, 28, rb, "primary", "Save", bold, p, btn, btn2, on, link);
            button(g, x + pad + 78, by, 74, 28, rb, "secondary", "Cancel", bold, p, btn, btn2, on, link);
            button(g, x + pad + 160, by, 70, 28, rb, "danger", "Delete", bold, p, btn, btn2, on, link);
            y += ch + 14;
            // table
            int rows = 3;
            int rh = spec.density.equals("compact") ? 22 : spec.density.equals("spacious") ? 30 : 26;
            int th = rh + 2;
            int tw = w - 32 - 150;
            boolean cards = spec.table.equals("cards");
            if (!cards) {
                shadow(g, x, y, tw, th + rows * rh, rl);
                g.setColor(surface);
                g.fillRoundRect(x, y, tw, th + rows * rh, rl * 2, rl * 2);
            }
            Graphics2D gc = (Graphics2D) g.create();
            if (!cards) {
                gc.clip(new java.awt.geom.RoundRectangle2D.Float(x, y, tw, th + rows * rh, rl * 2, rl * 2));
                gc.setColor(color(p.get("head-bg")));
                gc.fillRect(x, y, tw, th);
            }
            gc.setFont(awtFont(spec.bodyFont(), Font.BOLD, 10));
            gc.setColor(cards ? muted : color(p.get("head-text")));
            gc.drawString("ORDER", x + 10, y + th / 2 + 4);
            gc.drawString("STATUS", x + tw / 2, y + th / 2 + 4);
            String[][] data = {{"#1042", "Paid"}, {"#1043", "Open"}, {"#1044", "Shipped"}};
            for (int k = 0; k < rows; k++) {
                int ry = y + th + k * rh;
                if (cards) {
                    gc.setColor(surface);
                    gc.fillRoundRect(x, ry + 2, tw, rh - 4, r * 2, r * 2);
                    gc.setColor(soft);
                    gc.drawRoundRect(x, ry + 2, tw, rh - 4, r * 2, r * 2);
                } else if (spec.table.equals("striped") && k % 2 == 1) {
                    gc.setColor(color(p.get("stripe")));
                    gc.fillRect(x, ry, tw, rh);
                }
                if (!cards && k > 0) {
                    gc.setColor(soft);
                    gc.fillRect(x, ry, tw, 1);
                }
                gc.setFont(body);
                gc.setColor(link);
                gc.drawString(data[k][0], x + 10, ry + rh / 2 + 4);
                boolean paid = data[k][1].equals("Paid");
                gc.setFont(awtFont(spec.bodyFont(), Font.BOLD, 10));
                int bw = gc.getFontMetrics().stringWidth(data[k][1]) + 14;
                gc.setColor(paid ? btn : color(p.get("surface-2")));
                gc.fillRoundRect(x + tw / 2, ry + rh / 2 - 8, bw, 16, 16, 16);
                gc.setColor(paid ? on : text);
                gc.drawString(data[k][1], x + tw / 2 + 7, ry + rh / 2 + 4);
            }
            gc.dispose();
            if (!cards) {
                g.setColor(soft);
                g.drawRoundRect(x, y, tw, th + rows * rh, rl * 2, rl * 2);
            }
            // a modal
            int mx = x + tw + 12;
            int mw = w - 16 - mx;
            int mh = 118;
            shadow(g, mx, y, mw, mh, rl + 4);
            g.setColor(surface);
            g.fillRoundRect(mx, y, mw, mh, (rl + 4) * 2, (rl + 4) * 2);
            Graphics2D gm = (Graphics2D) g.create();
            gm.clip(new java.awt.geom.RoundRectangle2D.Float(mx, y, mw, mh, (rl + 4) * 2, (rl + 4) * 2));
            boolean band = spec.modal.equals("band");
            if (band) {
                gm.setPaint(spec.buttons.equals("gradient") || spec.background.equals("gradient")
                        ? new GradientPaint(mx, y, btn, mx + mw, y, btn2) : btn);
                gm.fillRect(mx, y, mw, 30);
            } else {
                gm.setColor(soft);
                gm.fillRect(mx, y + 30, mw, 1);
            }
            gm.setFont(awtFont(spec.titleFont(), Font.BOLD, 12));
            gm.setColor(band ? on : color(p.get("heading")));
            gm.drawString("Delete order?", mx + 10, y + 20);
            gm.setFont(awtFont(spec.bodyFont(), Font.PLAIN, 10));
            gm.setColor(text);
            gm.drawString("This cannot be undone.", mx + 10, y + 50);
            gm.setColor(color(p.get("surface-2")));
            gm.fillRect(mx, y + mh - 38, mw, 38);
            gm.dispose();
            button(g, mx + mw - 64, y + mh - 31, 56, 24, rb, "danger", "Delete", awtFont(spec.bodyFont(), Font.BOLD, 10), p,
                    btn, btn2, on, link);
            g.setColor(soft);
            g.drawRoundRect(mx, y, mw, mh, (rl + 4) * 2, (rl + 4) * 2);
            g.dispose();
        }

        private void shadow(Graphics2D g, int x, int y, int w, int h, int r) {
            if (spec.shadow.equals("flat")) {
                return;
            }
            boolean raised = spec.shadow.equals("raised");
            Color c = raised && !spec.mode.equals("dark") ? color(spec.primary) : Color.BLACK;
            int layers = raised ? 6 : 3;
            for (int k = layers; k > 0; k--) {
                g.setColor(new Color(c.getRed(), c.getGreen(), c.getBlue(), (raised ? 10 : 8) + (layers - k) * 2));
                g.fillRoundRect(x - k + 1, y + k + (raised ? 2 : 0), w + 2 * k - 2, h + k, r * 2 + k, r * 2 + k);
            }
        }

        private void field(Graphics2D g, int x, int y, int w, String label, String val, boolean focus, ThemeCss.Palette p,
                int r, Font body) {
            g.setFont(awtFont(spec.bodyFont(), Font.BOLD, 11));
            g.setColor(color(p.get("label")));
            g.drawString(label, x, y);
            int iy = y + 6;
            int ih = spec.density.equals("compact") ? 26 : spec.density.equals("spacious") ? 34 : 30;
            Color border = focus ? color(spec.primary) : color(p.get("border"));
            if (focus && !spec.inputs.equals("underlined")) {
                g.setColor(color(p.get("ring")));
                g.setStroke(new BasicStroke(4f));
                g.drawRoundRect(x - 1, iy - 1, w + 2, ih + 2, r * 2 + 2, r * 2 + 2);
                g.setStroke(new BasicStroke(1f));
            }
            switch (spec.inputs) {
                case "filled":
                    g.setColor(color(p.get("input-bg")));
                    g.fillRoundRect(x, iy, w, ih, r * 2, r * 2);
                    g.fillRect(x, iy + ih / 2, w, ih / 2);
                    g.setColor(border);
                    g.fillRect(x, iy + ih - 2, w, 2);
                    break;
                case "underlined":
                    g.setColor(border);
                    g.fillRect(x, iy + ih - 2, w, 2);
                    break;
                default:
                    g.setColor(color(p.get("input-bg")));
                    g.fillRoundRect(x, iy, w, ih, r * 2, r * 2);
                    g.setColor(border);
                    g.drawRoundRect(x, iy, w, ih, r * 2, r * 2);
            }
            g.setFont(body);
            g.setColor(color(p.get("text")));
            g.drawString(val, x + (spec.inputs.equals("underlined") ? 2 : 9), iy + ih / 2 + 5);
        }

        private void button(Graphics2D g, int x, int y, int w, int h, int r, String kind, String label, Font f,
                ThemeCss.Palette p, Color btn, Color btn2, Color on, Color link) {
            int arc = Math.min(r * 2, h);
            Color fg;
            if (kind.equals("primary")) {
                if (!spec.shadow.equals("flat") && !spec.buttons.equals("outline") && !spec.buttons.equals("soft")) {
                    g.setColor(new Color(btn.getRed(), btn.getGreen(), btn.getBlue(), spec.shadow.equals("raised") ? 70 : 30));
                    g.fillRoundRect(x + 1, y + 3, w - 2, h, arc, arc);
                }
                switch (spec.buttons) {
                    case "gradient":
                        g.setPaint(new GradientPaint(x, y, btn, x + w, y + h, btn2));
                        g.fillRoundRect(x, y, w, h, arc, arc);
                        fg = on;
                        break;
                    case "soft":
                        g.setColor(color(p.get("soft-bg")));
                        g.fillRoundRect(x, y, w, h, arc, arc);
                        fg = color(p.get("soft-text"));
                        break;
                    case "outline":
                        g.setColor(link);
                        g.setStroke(new BasicStroke(1.5f));
                        g.drawRoundRect(x, y, w, h, arc, arc);
                        g.setStroke(new BasicStroke(1f));
                        fg = link;
                        break;
                    default:
                        g.setColor(btn);
                        g.fillRoundRect(x, y, w, h, arc, arc);
                        fg = on;
                }
            } else if (kind.equals("danger")) {
                g.setColor(color(p.get("danger-btn")));
                g.fillRoundRect(x, y, w, h, arc, arc);
                fg = Color.WHITE;
            } else {
                g.setColor(color(p.get("surface")));
                g.fillRoundRect(x, y, w, h, arc, arc);
                g.setColor(color(p.get("border")));
                g.drawRoundRect(x, y, w, h, arc, arc);
                fg = color(p.get("text"));
            }
            g.setFont(f);
            g.setColor(fg);
            int sw = g.getFontMetrics().stringWidth(label);
            g.drawString(label, x + (w - sw) / 2, y + h / 2 + g.getFontMetrics().getAscent() / 2 - 2);
        }
    }

    /** Three dots with a look's colors, for its button. */
    private static Icon swatch(ThemeSpec s) {
        ThemeCss.Palette p = ThemeCss.palette(s);
        return new Icon() {
            @Override
            public void paintIcon(Component c, Graphics g0, int x, int y) {
                Graphics2D g = (Graphics2D) g0.create();
                g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(p.dark ? color(ThemeCss.mix(ThemeSpec.NEUTRALS.get(s.neutral), "#000000", 0.75)) : Color.WHITE);
                g.fillRoundRect(x, y, 58, 22, 10, 10);
                g.setColor(new Color(0, 0, 0, 40));
                g.drawRoundRect(x, y, 58, 22, 10, 10);
                g.setColor(color(p.get("btn")));
                g.fillOval(x + 5, y + 4, 14, 14);
                g.setColor(color(p.get("btn-2")));
                g.fillOval(x + 22, y + 4, 14, 14);
                g.setColor(color(p.get("text")));
                g.fillOval(x + 39, y + 4, 14, 14);
                g.dispose();
            }

            @Override
            public int getIconWidth() {
                return 60;
            }

            @Override
            public int getIconHeight() {
                return 24;
            }
        };
    }

    private static JButton colorButton() {
        JButton b = new JButton("      ");
        b.setPreferredSize(new Dimension(120, 26));
        return b;
    }

    private static void paintColorButton(JButton b, String hex) {
        Color c = color(hex);
        b.setBackground(c);
        b.setOpaque(true);
        b.setText(hex);
        b.setForeground(ThemeCss.contrast(hex, "#ffffff") >= 3 ? Color.WHITE : Color.BLACK);
    }

    private static JPanel form(Object... labelComponent) {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(4, 4, 4, 4);
        g.anchor = GridBagConstraints.WEST;
        for (int k = 0; k + 1 < labelComponent.length; k += 2) {
            g.gridy = k / 2;
            g.gridx = 0;
            g.weightx = 0;
            g.fill = GridBagConstraints.NONE;
            p.add(new JLabel(String.valueOf(labelComponent[k])), g);
            g.gridx = 1;
            g.weightx = 1;
            g.fill = GridBagConstraints.HORIZONTAL;
            p.add((Component) labelComponent[k + 1], g);
        }
        g.gridy++;
        g.weighty = 1;
        p.add(new JLabel(" "), g);
        return p;
    }

    private static JPanel step(String title, String help, JComponent body) {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        JLabel t = new JLabel("<html><b style='font-size: 1.1em'>" + title + "</b><br>" + help + "</html>");
        p.add(t, BorderLayout.NORTH);
        p.add(body, BorderLayout.CENTER);
        return p;
    }

    // ---------------------------------------------------------------- the wizard

    /**
     * The plan the developer accepted, or null. {@code words}: a description to start from ("" = none). {@code ai}:
     * asks Copilot (prompt -> answer) for words the rules do not understand; null when Copilot is off. On the EDT.
     */
    public static ThemeStyler.Plan show(ThemeStyler.Target t, String words, Function<String, String> ai) {
        ThemeSpec[] spec = {t.existing != null ? t.existing.copy() : ThemeSpec.preset("ocean").spec()};
        boolean[] updating = {false};
        Picture picture = new Picture();
        JTextArea checks = new JTextArea(5, 30);
        checks.setEditable(false);
        checks.setLineWrap(true);
        checks.setWrapStyleWord(true);
        checks.setOpaque(false);

        // 1. what
        JTextField name = new JTextField(t.suggestedName, 18);
        name.setToolTipText("The theme's class is jrt-NAME and its file public/css/jrtheme-NAME.css (letters, digits, dashes)");
        JRadioButton all = new JRadioButton("Everything listed: " + (t.kind.equals("module") ? "the module's pages, "
                : "the page, ") + "the files it includes and the modals", true);
        JRadioButton only = new JRadioButton("Only the file in the editor: " + t.selected.replaceFirst("^resources/views/", ""));
        ButtonGroup bg = new ButtonGroup();
        bg.add(all);
        bg.add(only);
        StringBuilder list = new StringBuilder();
        for (ThemeStyler.FileInfo f : t.files) {
            list.append(f.role.equals("page") ? "Page:      " : f.role.equals("part") ? "Included:  " : "Shared:    ")
                    .append(f.label()).append(f.outside && f.role.equals("part") ? "  [shown outside the page: own wrapper]"
                    : "").append(f.role.equals("shared") ? "  [other pages use it too: not changed]" : "").append('\n');
        }
        if (!t.components.isEmpty()) {
            list.append("Components (take the theme from the page, not changed): x-")
                    .append(String.join(", x-", t.components)).append('\n');
        }
        list.append("\nStylesheet: public/css/jrtheme-NAME.css, linked ")
                .append(t.stack.isEmpty() ? "from the page (the layout has no @stack for styles)"
                : "with @push('" + t.stack + "') (the layout's stack)").append('\n');
        if (!t.existingName.isEmpty()) {
            list.append("\nThese files already have the theme \"").append(t.existingName).append("\"")
                    .append(t.existing != null ? ": its settings are loaded." : ".").append('\n');
        }
        JTextArea files = new JTextArea(list.toString(), 12, 60);
        files.setEditable(false);
        files.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JPanel top = form("Theme name:", name);
        JPanel what = new JPanel(new BorderLayout(0, 6));
        JPanel radios = new JPanel(new GridLayout(0, 1));
        radios.add(all);
        radios.add(only);
        JPanel north = new JPanel(new BorderLayout());
        north.add(top, BorderLayout.NORTH);
        north.add(radios, BorderLayout.CENTER);
        what.add(north, BorderLayout.NORTH);
        what.add(new JScrollPane(files), BorderLayout.CENTER);

        // 3. colors
        JButton primary = colorButton();
        JButton accent = colorButton();
        JComboBox<Choice> neutral = combo("slate", "Slate (cool blue gray)", "gray", "Gray", "zinc", "Zinc (neutral)",
                "stone", "Stone (warm)", "blue-gray", "Blue gray");
        JComboBox<Choice> mode = combo("light", "Light", "dark", "Dark");
        JComboBox<Choice> background = combo("plain", "Plain (the app's own background)", "tint",
                "Soft tint of the main color", "gradient", "Gradient of the two colors");
        JComboBox<Choice> header = combo("light", "Light gray", "color", "Main color", "dark", "Dark");
        JPanel colors = form("Main color (buttons, links, focus):", primary, "Accent color (gradients, highlights):", accent,
                "Grays:", neutral, "Mode:", mode, "Page background:", background, "Table and list headers:", header);

        // 4. font
        JComboBox<ThemeSpec.Font> font = new JComboBox<>(ThemeSpec.FONTS.toArray(new ThemeSpec.Font[0]));
        List<Choice> heads = new ArrayList<>();
        heads.add(new Choice("same", "Same as the text"));
        for (ThemeSpec.Font f : ThemeSpec.FONTS) {
            heads.add(new Choice(f.key, f.label));
        }
        JComboBox<Choice> headingFont = new JComboBox<>(heads.toArray(new Choice[0]));
        JComboBox<Choice> size = combo("14", "14 px (more on screen)", "15", "15 px", "16", "16 px (easier to read)");
        JCheckBox google = new JCheckBox("Load the font from Google Fonts (else the browser uses a similar system font)");
        JLabel sample = new JLabel("The quick brown fox jumps over the lazy dog 0123456789");
        JPanel fontPanel = form("Text font:", font, "Titles font:", headingFont, "Text size:", size, "", google,
                "On this computer:", sample);

        // 5. shape
        JComboBox<Choice> radius = combo("sharp", "Square (4 px)", "rounded", "Rounded (8 px)", "soft", "Soft (12 px)",
                "pill", "Round (pill buttons)");
        JComboBox<Choice> density = combo("compact", "Compact (more rows on screen)", "comfortable", "Comfortable",
                "spacious", "Spacious");
        JComboBox<Choice> shadow = combo("flat", "Flat (no shadows)", "soft", "Soft shadows", "raised",
                "Raised (colored, deeper)");
        JComboBox<Choice> inputs = combo("outlined", "Outlined boxes", "filled", "Filled (gray, line below)",
                "underlined", "Line only");
        JComboBox<Choice> buttons = combo("solid", "Solid", "gradient", "Gradient (main to accent)", "soft",
                "Soft (tinted)", "outline", "Outline");
        JComboBox<Choice> table = combo("striped", "Striped rows", "lined", "Lines between rows", "cards",
                "Each row as a card");
        JComboBox<Choice> tabs = combo("underline", "Underlined", "pills", "Pills", "boxed", "Boxed (segmented)");
        JComboBox<Choice> modal = combo("clean", "Clean", "band", "Colored header", "glass", "Glass (blurred background)");
        JCheckBox motion = new JCheckBox("Smooth hover and focus effects");
        JPanel shape = form("Corners:", radius, "Spacing:", density, "Shadows:", shadow, "Inputs:", inputs, "Buttons:",
                buttons, "Tables:", table, "Tabs:", tabs, "Modals:", modal, "", motion);

        // 6. summary
        JTextArea summary = new JTextArea(14, 60);
        summary.setEditable(false);
        summary.setLineWrap(true);
        summary.setWrapStyleWord(true);

        Runnable[] load = new Runnable[1];
        Runnable refresh = () -> {
            picture.show(spec[0]);
            ThemeCss.Palette pal = ThemeCss.palette(spec[0]);
            checks.setText(String.join("\n", pal.checks));
            ThemeStyler.Plan pl = new ThemeStyler.Plan();
            pl.name = ThemeStyler.slug(name.getText());
            pl.spec = spec[0];
            pl.onlySelected = only.isSelected();
            summary.setText(ThemeStyler.describe(t, pl).replace("**", "") + "\n\nChecks:\n" + String.join("\n", pal.checks));
            summary.setCaretPosition(0);
            sample.setFont(awtFont(spec[0].bodyFont(), Font.PLAIN, 14));
        };
        Runnable read = () -> {
            if (updating[0]) {
                return;
            }
            ThemeSpec s = spec[0];
            s.neutral = value(neutral);
            s.mode = value(mode);
            s.background = value(background);
            s.header = value(header);
            s.font = ((ThemeSpec.Font) font.getSelectedItem()).key;
            s.headingFont = value(headingFont);
            s.size = Integer.parseInt(value(size));
            s.googleFonts = google.isSelected();
            s.radius = value(radius);
            s.density = value(density);
            s.shadow = value(shadow);
            s.inputs = value(inputs);
            s.buttons = value(buttons);
            s.table = value(table);
            s.tabs = value(tabs);
            s.modal = value(modal);
            s.motion = motion.isSelected();
            refresh.run();
        };
        load[0] = () -> {
            updating[0] = true;
            ThemeSpec s = spec[0];
            paintColorButton(primary, s.primary);
            paintColorButton(accent, s.accent);
            select(neutral, s.neutral);
            select(mode, s.mode);
            select(background, s.background);
            select(header, s.header);
            font.setSelectedItem(s.bodyFont());
            select(headingFont, s.headingFont);
            select(size, String.valueOf(s.size));
            google.setSelected(s.googleFonts);
            select(radius, s.radius);
            select(density, s.density);
            select(shadow, s.shadow);
            select(inputs, s.inputs);
            select(buttons, s.buttons);
            select(table, s.table);
            select(tabs, s.tabs);
            select(modal, s.modal);
            motion.setSelected(s.motion);
            updating[0] = false;
            refresh.run();
        };
        for (JComboBox<?> c : List.of(neutral, mode, background, header, font, headingFont, size, radius, density, shadow,
                inputs, buttons, table, tabs, modal)) {
            c.addActionListener(e -> read.run());
        }
        google.addActionListener(e -> read.run());
        motion.addActionListener(e -> read.run());
        only.addActionListener(e -> refresh.run());
        all.addActionListener(e -> refresh.run());
        name.addActionListener(e -> refresh.run());
        primary.addActionListener(e -> {
            Color c = JColorChooser.showDialog(primary, "Main color", color(spec[0].primary));
            if (c != null) {
                spec[0].primary = hex(c);
                paintColorButton(primary, spec[0].primary);
                refresh.run();
            }
        });
        accent.addActionListener(e -> {
            Color c = JColorChooser.showDialog(accent, "Accent color", color(spec[0].accent));
            if (c != null) {
                spec[0].accent = hex(c);
                paintColorButton(accent, spec[0].accent);
                refresh.run();
            }
        });

        // 2. looks
        JPanel grid = new JPanel(new GridLayout(0, 2, 6, 6));
        ButtonGroup looks = new ButtonGroup();
        for (ThemeSpec.Preset pr : ThemeSpec.PRESETS) {
            JToggleButton b = new JToggleButton("<html><b>" + pr.label + "</b><br><span style='font-size: 0.92em'>" + pr.about
                    + "</span></html>", swatch(pr.spec()));
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setIconTextGap(10);
            b.setSelected(pr.key.equals(spec[0].preset));
            b.addActionListener(e -> {
                ThemeSpec keep = spec[0];
                ThemeSpec n = pr.spec();
                n.size = keep.size;
                n.googleFonts = keep.googleFonts;
                n.motion = keep.motion;
                spec[0] = n;
                load[0].run();
            });
            looks.add(b);
            grid.add(b);
        }
        JTextField describe = new JTextField(words == null ? "" : words, 40);
        describe.setToolTipText("For example: modern dark purple with round buttons; elegante azul marino; corporate compact");
        JLabel understood = new JLabel(" ");
        JButton useWords = new JButton("Use my words");
        JButton askAi = new JButton("Ask Copilot");
        askAi.setVisible(ai != null);
        askAi.setToolTipText("Copilot chooses the settings from your words (only the words are sent)");
        Runnable applyWords = () -> {
            ThemeSpec n = spec[0].copy();
            ThemeSpec.Words w = n.describe(describe.getText());
            if (w.any()) {
                spec[0] = n;
                load[0].run();
                understood.setText("<html>Understood: " + String.join(", ", w.understood) + "</html>");
            } else {
                understood.setText(ai != null ? "No words I know here. Try Ask Copilot, or choose a look above."
                        : "No words I know here (colors, dark, light, round, compact, elegant, corporate ...): choose a look above.");
            }
        };
        useWords.addActionListener(e -> applyWords.run());
        describe.addActionListener(e -> applyWords.run());
        askAi.addActionListener(e -> {
            String text = describe.getText().strip();
            if (text.isEmpty()) {
                understood.setText("Write how it should look first.");
                return;
            }
            askAi.setEnabled(false);
            understood.setText("Asking Copilot ...");
            String prompt = "Choose the settings of a web page theme for a Laravel app. It must look professional, "
                    + "modern and consistent, with readable text. The look the developer wants: \"" + text + "\".\n"
                    + "Answer with only one JSON object, using only these keys and values:\n" + ThemeSpec.aiCatalog();
            new SwingWorker<String, Void>() {
                @Override
                protected String doInBackground() {
                    return ai.apply(prompt);
                }

                @Override
                protected void done() {
                    askAi.setEnabled(true);
                    try {
                        Map<String, Object> m = ThemeSpec.fromAnswer(get());
                        if (m == null) {
                            understood.setText("Copilot's answer had no settings. Try other words or choose a look.");
                            return;
                        }
                        spec[0] = spec[0].copy().merge(m);
                        load[0].run();
                        understood.setText("Copilot chose the settings: check them in the next steps.");
                    } catch (Exception ex) {
                        understood.setText("Copilot did not answer: " + ex.getMessage());
                    }
                }
            }.execute();
        });
        JPanel wordsRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        wordsRow.add(new JLabel("Or describe it:"));
        wordsRow.add(describe);
        wordsRow.add(useWords);
        wordsRow.add(askAi);
        JPanel lookPanel = new JPanel(new BorderLayout(0, 6));
        lookPanel.add(new JScrollPane(grid), BorderLayout.CENTER);
        JPanel south = new JPanel(new BorderLayout());
        south.add(wordsRow, BorderLayout.NORTH);
        south.add(understood, BorderLayout.SOUTH);
        lookPanel.add(south, BorderLayout.SOUTH);

        // the steps
        CardLayout cards = new CardLayout();
        JPanel deck = new JPanel(cards);
        String[] titles = {"1. What to style", "2. Start from a look", "3. Colors", "4. Font and size", "5. Shape",
            "6. Check and apply"};
        deck.add(step(titles[0], "The theme goes on all of these together, so they look the same.", what), "0");
        deck.add(step(titles[1], "Pick the look closest to what you want; the next steps fine-tune it.", lookPanel), "1");
        deck.add(step(titles[2], "Two colors are enough: the main one and an accent. Text stays readable whatever you pick.",
                colors), "2");
        deck.add(step(titles[3], "One font for every control, label and table; titles may use another.", fontPanel), "3");
        deck.add(step(titles[4], "Corners, spacing and shadows are the same on inputs, buttons, tables and modals.", shape),
                "4");
        deck.add(step(titles[5], "Apply shows every change for you to accept; Undo takes all of it back.",
                new JScrollPane(summary)), "5");
        int[] at = {0};
        JButton back = new JButton("< Back");
        JButton next = new JButton("Next >");
        JLabel where = new JLabel();
        Runnable go = () -> {
            cards.show(deck, String.valueOf(at[0]));
            back.setEnabled(at[0] > 0);
            next.setEnabled(at[0] < titles.length - 1);
            where.setText("Step " + (at[0] + 1) + " of " + titles.length);
        };
        back.addActionListener(e -> {
            at[0] = Math.max(0, at[0] - 1);
            go.run();
        });
        next.addActionListener(e -> {
            at[0] = Math.min(titles.length - 1, at[0] + 1);
            go.run();
        });
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        nav.add(where);
        nav.add(back);
        nav.add(next);

        JButton browser = new JButton("Preview in the browser");
        browser.setToolTipText("A sample page with a form, tabs, a table, a modal and alerts in this theme");
        browser.addActionListener(e -> {
            try {
                String n = ThemeStyler.slug(name.getText());
                Path dir = Path.of(System.getProperty("java.io.tmpdir"), "jrnetbeanspilot-theme-preview");
                Files.createDirectories(dir);
                Path f = dir.resolve(n + ".html");
                Files.writeString(f, ThemeCss.preview(n, spec[0], t.title), StandardCharsets.UTF_8);
                java.awt.Desktop.getDesktop().browse(f.toUri());
            } catch (Exception ex) {
                checks.setText("The preview did not open: " + ex.getMessage());
            }
        });
        JPanel right = new JPanel(new BorderLayout(0, 6));
        right.setBorder(BorderFactory.createTitledBorder("How it looks"));
        right.add(picture, BorderLayout.CENTER);
        JPanel rs = new JPanel(new BorderLayout(0, 4));
        rs.add(checks, BorderLayout.CENTER);
        rs.add(browser, BorderLayout.SOUTH);
        right.add(rs, BorderLayout.SOUTH);

        JPanel left = new JPanel(new BorderLayout());
        left.add(deck, BorderLayout.CENTER);
        left.add(nav, BorderLayout.SOUTH);
        JPanel root = new JPanel(new BorderLayout(10, 0));
        root.add(left, BorderLayout.CENTER);
        root.add(right, BorderLayout.EAST);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(1100, 640));
        load[0].run();
        go.run();
        if (words != null && !words.isBlank()) {
            applyWords.run();
        }

        JButton apply = new JButton("Apply");
        JButton remove = new JButton("Remove the theme");
        JButton cancel = new JButton("Cancel");
        Object[] options = t.existingName.isEmpty() ? new Object[] {apply, cancel} : new Object[] {apply, remove, cancel};
        DialogDescriptor dd = new DialogDescriptor(root, "Style expert: " + t.title, true, options, apply,
                DialogDescriptor.DEFAULT_ALIGN, null, null);
        dd.setClosingOptions(options);
        Object r = DialogDisplayer.getDefault().notify(dd);
        if (r != apply && r != remove) {
            return null;
        }
        ThemeStyler.Plan plan = new ThemeStyler.Plan();
        plan.remove = r == remove;
        plan.name = r == remove ? t.existingName : ThemeStyler.slug(name.getText());
        plan.spec = spec[0];
        plan.onlySelected = only.isSelected();
        return plan;
    }
}
