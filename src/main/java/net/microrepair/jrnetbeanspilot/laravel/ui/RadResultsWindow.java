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
package net.microrepair.jrnetbeanspilot.laravel.ui;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.nio.file.Path;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;
import javax.swing.WindowConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;
import org.openide.windows.WindowManager;

/**
 * 0.12.0: the rows of a trace or a check in a window that stays open beside the editor: each row has its text and
 * where it is; double-click (or Enter) opens the file at that line. Colors come from the IDE's look and feel.
 */
final class RadResultsWindow {

    /** One row: its kind (for the color and the mark), text, indentation, file and line. */
    static final class Row {
        final String kind;
        final String text;
        final int depth;
        final String file;
        final int line;

        Row(String kind, String text, int depth, String file, int line) {
            this.kind = kind;
            this.text = text;
            this.depth = depth;
            this.file = file;
            this.line = line;
        }
    }

    private RadResultsWindow() {
    }

    /** Shows the rows (on the event thread). {@code text}: the whole result for "Copy". */
    static void show(String title, String summary, List<Row> rows, Path root, String text) {
        JDialog d = new JDialog(WindowManager.getDefault().getMainWindow(), title, false);
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JTable table = new JTable(new AbstractTableModel() {
            @Override
            public int getRowCount() {
                return rows.size();
            }

            @Override
            public int getColumnCount() {
                return 2;
            }

            @Override
            public String getColumnName(int c) {
                return c == 0 ? "What" : "Where";
            }

            @Override
            public Object getValueAt(int r, int c) {
                Row row = rows.get(r);
                if (c == 1) {
                    return row.file.isEmpty() ? "" : row.file + (row.line > 0 ? ":" + row.line : "");
                }
                return "    ".repeat(row.depth) + mark(row.kind) + row.text;
            }
        });
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 6);
        table.getColumnModel().getColumn(0).setPreferredWidth(720);
        table.getColumnModel().getColumn(1).setPreferredWidth(320);
        Color error = color("nb.errorForeground", new Color(0xD3, 0x2F, 0x2F));
        Color warning = color("nb.warningForeground", new Color(0xC0, 0x7A, 0x00));
        table.setDefaultRenderer(Object.class, new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected, boolean focus, int r, int c) {
                Component comp = super.getTableCellRendererComponent(t, value, selected, focus, r, c);
                Row row = rows.get(r);
                if (!selected) {
                    comp.setForeground(row.kind.equals("gap") || row.kind.equals("error") ? error : row.kind.equals("warning")
                            ? warning : t.getForeground());
                }
                setToolTipText(row.text + (row.file.isEmpty() ? "" : "  (" + row.file + (row.line > 0 ? ":" + row.line : "") + ")"));
                return comp;
            }
        });
        Runnable open = () -> {
            int r = table.getSelectedRow();
            if (r >= 0 && !rows.get(r).file.isEmpty()) {
                new NbIde().open(root.resolve(rows.get(r).file), Math.max(1, rows.get(r).line));
            }
        };
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    open.run();
                }
            }
        });
        table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "jrOpen");
        table.getActionMap().put("jrOpen", new javax.swing.AbstractAction() {
            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                open.run();
            }
        });
        JLabel head = new JLabel("<html>" + esc(summary).replace("\n", "<br>") + "<br><small>Double-click a row (or press Enter) to open "
                + "the file at that line.</small></html>");
        head.setBorder(BorderFactory.createEmptyBorder(8, 10, 8, 10));
        JButton copy = new JButton("Copy as Text");
        copy.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null));
        JButton close = new JButton("Close");
        close.addActionListener(e -> d.dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.add(copy);
        buttons.add(close);
        JPanel p = new JPanel(new BorderLayout());
        p.add(head, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(table);
        sp.setPreferredSize(new Dimension(1060, Math.min(560, 60 + rows.size() * table.getRowHeight())));
        p.add(sp, BorderLayout.CENTER);
        p.add(buttons, BorderLayout.SOUTH);
        d.setContentPane(p);
        d.getRootPane().registerKeyboardAction(e -> d.dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);
        d.pack();
        d.setLocationRelativeTo(d.getOwner());
        d.setVisible(true);
        if (!rows.isEmpty()) {
            table.setRowSelectionInterval(0, 0);
        }
    }

    private static String mark(String kind) {
        switch (kind) {
            case "gap":
            case "error":
                return "\u2716 ";
            case "warning":
                return "\u26A0 ";
            case "route":
                return "\u2192 ";
            case "controller":
                return "\u25B6 ";
            case "section":
                return "\u25A0 ";
            case "model":
                return "\u25C6 ";
            default:
                return "";
        }
    }

    private static Color color(String key, Color fallback) {
        Color c = UIManager.getColor(key);
        return c == null ? fallback : c;
    }

    static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
