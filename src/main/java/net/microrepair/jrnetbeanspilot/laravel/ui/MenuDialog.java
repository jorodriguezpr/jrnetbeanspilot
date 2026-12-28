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
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.AbstractTableModel;
import net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/** 0.17.0: the Menu Editor: the links (label, page or URL, group), their order, the brand and the layout it goes in. */
final class MenuDialog {

    private static final String NO_LAYOUT = "(do not put it in a layout)";

    private MenuDialog() {
    }

    /**
     * Shows the dialog (EDT). {@code pages}: route name -&gt; URL of the pages a menu can link to; {@code hasNav}: does
     * a layout have @include('layouts.navigation').
     */
    static MenuBuilder.Spec show(MenuBuilder.Spec current, Map<String, String> pages, List<String> layouts, Function<String, Boolean> hasNav) {
        List<MenuBuilder.Item> items = new ArrayList<>();
        for (MenuBuilder.Item i : current.items) {
            MenuBuilder.Item x = new MenuBuilder.Item(i.label, i.route, i.group);
            x.url = i.url;
            items.add(x);
        }
        boolean fresh = items.isEmpty();
        if (fresh) {
            for (String r : pages.keySet()) {
                items.add(new MenuBuilder.Item(MenuBuilder.labelOf(r), r, ""));
            }
        }
        String[] cols = {"Label", "Page (route name)", "or a URL", "Group (a menu of the bar)", "Opens"};
        AbstractTableModel tm = new AbstractTableModel() {
            @Override
            public int getRowCount() {
                return items.size();
            }

            @Override
            public int getColumnCount() {
                return cols.length;
            }

            @Override
            public String getColumnName(int c) {
                return cols[c];
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                return c < 4;
            }

            @Override
            public Object getValueAt(int r, int c) {
                MenuBuilder.Item i = items.get(r);
                switch (c) {
                    case 0: return i.label;
                    case 1: return i.route;
                    case 2: return i.url;
                    case 3: return i.group;
                    default:
                        return !i.route.isEmpty() ? pages.getOrDefault(i.route, "(not a page now: left out of the menu)") : i.url;
                }
            }

            @Override
            public void setValueAt(Object v, int r, int c) {
                MenuBuilder.Item i = items.get(r);
                String s = String.valueOf(v == null ? "" : v).strip();
                switch (c) {
                    case 0: i.label = s; break;
                    case 1:
                        i.route = s;
                        if (!s.isEmpty()) {
                            i.url = "";
                            if (i.label.isEmpty()) {
                                i.label = MenuBuilder.labelOf(s);
                            }
                        }
                        break;
                    case 2:
                        i.url = s;
                        if (!s.isEmpty()) {
                            i.route = "";
                        }
                        break;
                    default: i.group = s; break;
                }
                fireTableRowsUpdated(r, r);
            }
        };
        JTable table = new JTable(tm);
        table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 6);
        JComboBox<String> routeBox = new JComboBox<>(pages.keySet().toArray(new String[0]));
        routeBox.setEditable(true);
        table.getColumnModel().getColumn(1).setCellEditor(new DefaultCellEditor(routeBox));
        int[] w = {170, 200, 160, 160, 260};
        for (int k = 0; k < w.length; k++) {
            table.getColumnModel().getColumn(k).setPreferredWidth(w[k]);
        }
        JButton up = new JButton("Up");
        JButton down = new JButton("Down");
        JButton add = new JButton("Add a link");
        JButton remove = new JButton("Remove");
        JButton missing = new JButton("Add the pages not in it");
        up.addActionListener(e -> move(table, items, tm, -1));
        down.addActionListener(e -> move(table, items, tm, 1));
        add.addActionListener(e -> {
            int at = table.getSelectedRow() < 0 ? items.size() : table.getSelectedRow() + 1;
            items.add(at, new MenuBuilder.Item("", "", at > 0 ? items.get(at - 1).group : ""));
            tm.fireTableDataChanged();
            table.setRowSelectionInterval(at, at);
            table.editCellAt(at, 1);
        });
        remove.addActionListener(e -> {
            int[] sel = table.getSelectedRows();
            for (int k = sel.length - 1; k >= 0; k--) {
                items.remove(sel[k]);
            }
            tm.fireTableDataChanged();
        });
        missing.addActionListener(e -> {
            for (String r : pages.keySet()) {
                if (items.stream().noneMatch(i -> i.route.equals(r))) {
                    items.add(new MenuBuilder.Item(MenuBuilder.labelOf(r), r, ""));
                }
            }
            tm.fireTableDataChanged();
        });

        JTextField brand = new JTextField(current.brand, 20);
        JComboBox<String> layout = new JComboBox<>();
        layout.addItem(NO_LAYOUT);
        for (String l : layouts) {
            layout.addItem(l);
        }
        layout.setSelectedItem(current.layout.isEmpty() ? (layouts.isEmpty() ? NO_LAYOUT : layouts.get(0)) : current.layout);
        JCheckBox replace = new JCheckBox("Use it in place of the layout's navigation (layouts.navigation)", false);
        Runnable nav = () -> {
            Object l = layout.getSelectedItem();
            boolean has = l != null && !NO_LAYOUT.equals(l) && hasNav.apply(String.valueOf(l));
            replace.setEnabled(has);
            if (!has) {
                replace.setSelected(false);
            }
        };
        layout.addActionListener(e -> nav.run());
        nav.run();
        JCheckBox tests = new JCheckBox("Feature tests", true);

        JPanel top = new JPanel(new GridBagLayout());
        int y = 0;
        y = row(top, y, "Brand (left of the bar):", flow(brand, new JLabel("empty: the app's name")));
        y = row(top, y, "Put it in the layout:", flow(layout));
        y = row(top, y, "", flow(replace));
        row(top, y, "", flow(tests));
        JPanel mid = new JPanel(new BorderLayout(0, 4));
        mid.add(new JScrollPane(table), BorderLayout.CENTER);
        mid.add(flow(up, down, add, remove, missing, new JLabel("Links with the same group open as one menu of the bar.")), BorderLayout.SOUTH);
        mid.setBorder(BorderFactory.createTitledBorder(fresh ? "Links (the app's pages, to arrange)" : "Links"));
        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.add(top, BorderLayout.NORTH);
        root.add(mid, BorderLayout.CENTER);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(1000, 620));

        while (true) {
            DialogDescriptor dd = new DialogDescriptor(root, "Menu Editor");
            if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
                return null;
            }
            if (table.isEditing()) {
                table.getCellEditor().stopCellEditing();
            }
            MenuBuilder.Spec s = new MenuBuilder.Spec();
            s.brand = brand.getText().strip();
            s.items.addAll(items);
            s.layout = NO_LAYOUT.equals(layout.getSelectedItem()) || layout.getSelectedItem() == null ? "" : String.valueOf(layout.getSelectedItem());
            s.replaceNav = replace.isSelected();
            s.tests = tests.isSelected();
            String problem = "";
            for (MenuBuilder.Item i : items) {
                if (i.label.isBlank()) {
                    problem = "Every link needs a label.";
                } else if (i.route.isBlank() && i.url.isBlank()) {
                    problem = "\"" + i.label + "\" needs a page (route name) or a URL.";
                }
            }
            if (problem.isEmpty()) {
                return s;
            }
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(problem, NotifyDescriptor.WARNING_MESSAGE));
        }
    }

    private static void move(JTable table, List<MenuBuilder.Item> items, AbstractTableModel tm, int by) {
        int r = table.getSelectedRow();
        int to = r + by;
        if (r < 0 || to < 0 || to >= items.size()) {
            return;
        }
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        items.add(to, items.remove(r));
        tm.fireTableDataChanged();
        table.setRowSelectionInterval(to, to);
    }

    private static JPanel flow(JComponent... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        for (JComponent x : cs) {
            p.add(x);
        }
        return p;
    }

    private static int row(JPanel p, int y, String label, JComponent c) {
        GridBagConstraints a = new GridBagConstraints();
        a.gridx = 0;
        a.gridy = y;
        a.anchor = GridBagConstraints.WEST;
        a.insets = new Insets(3, 4, 3, 8);
        p.add(new JLabel(label), a);
        GridBagConstraints b = new GridBagConstraints();
        b.gridx = 1;
        b.gridy = y;
        b.weightx = 1;
        b.fill = GridBagConstraints.HORIZONTAL;
        b.insets = new Insets(3, 0, 3, 4);
        p.add(c, b);
        return y + 1;
    }
}
