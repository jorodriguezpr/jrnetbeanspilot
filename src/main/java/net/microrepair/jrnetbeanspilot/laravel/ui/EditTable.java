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

import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;

/** 0.18.0: what the Query builder, Dashboard and Languages dialogs share: a table of objects, combo cells, layout helpers. */
final class EditTable {

    private EditTable() {
    }

    /** A table model over a list of objects: one column per getter (and setter, when it can be changed). */
    static final class Rows<T> extends AbstractTableModel {
        final List<T> items;
        private final List<String> names = new ArrayList<>();
        private final List<Function<T, Object>> getters = new ArrayList<>();
        private final List<BiConsumer<T, Object>> setters = new ArrayList<>();
        private final List<Class<?>> types = new ArrayList<>();
        Runnable changed = () -> {
        };

        Rows(List<T> items) {
            this.items = items;
        }

        Rows<T> col(String name, Function<T, Object> get, BiConsumer<T, Object> set) {
            return col(name, String.class, get, set);
        }

        Rows<T> col(String name, Class<?> type, Function<T, Object> get, BiConsumer<T, Object> set) {
            names.add(name);
            getters.add(get);
            setters.add(set);
            types.add(type);
            return this;
        }

        @Override
        public int getRowCount() {
            return items.size();
        }

        @Override
        public int getColumnCount() {
            return names.size();
        }

        @Override
        public String getColumnName(int c) {
            return names.get(c);
        }

        @Override
        public Class<?> getColumnClass(int c) {
            return types.get(c);
        }

        @Override
        public boolean isCellEditable(int r, int c) {
            return setters.get(c) != null;
        }

        @Override
        public Object getValueAt(int r, int c) {
            Object v = getters.get(c).apply(items.get(r));
            return v == null && types.get(c) == String.class ? "" : v;
        }

        @Override
        public void setValueAt(Object v, int r, int c) {
            if (setters.get(c) != null) {
                setters.get(c).accept(items.get(r), types.get(c) == String.class ? String.valueOf(v == null ? "" : v).strip() : v);
                fireTableRowsUpdated(r, r);
                changed.run();
            }
        }
    }

    static JTable table(AbstractTableModel m, int... widths) {
        JTable t = new JTable(m);
        t.setRowHeight(t.getFontMetrics(t.getFont()).getHeight() + 6);
        t.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        for (int k = 0; k < widths.length && k < t.getColumnCount(); k++) {
            t.getColumnModel().getColumn(k).setPreferredWidth(widths[k]);
        }
        return t;
    }

    /** A combo cell whose choices are made when the cell is edited (they follow the rest of the dialog). */
    static void combo(JTable t, int column, boolean editable, Supplier<List<String>> choices) {
        JComboBox<String> box = new JComboBox<>();
        box.setEditable(editable);
        t.getColumnModel().getColumn(column).setCellEditor(new DefaultCellEditor(box) {
            @Override
            public Component getTableCellEditorComponent(JTable table, Object value, boolean selected, int row, int col) {
                box.removeAllItems();
                for (String c : choices.get()) {
                    box.addItem(c);
                }
                box.setSelectedItem(value == null ? "" : String.valueOf(value));
                return super.getTableCellEditorComponent(table, value, selected, row, col);
            }
        });
    }

    static void stop(JTable t) {
        if (t.isEditing()) {
            t.getCellEditor().stopCellEditing();
        }
    }

    /** Add / Remove / Up / Down buttons for a table of objects ({@code make}: a new row). */
    static <T> JButton[] buttons(JTable t, Rows<T> m, Supplier<T> make, String addLabel) {
        JButton add = new JButton(addLabel);
        JButton remove = new JButton("Remove");
        JButton up = new JButton("Up");
        JButton down = new JButton("Down");
        add.addActionListener(e -> {
            stop(t);
            int at = t.getSelectedRow() < 0 ? m.items.size() : t.getSelectedRow() + 1;
            m.items.add(at, make.get());
            m.fireTableDataChanged();
            t.setRowSelectionInterval(at, at);
            t.editCellAt(at, 0);
            m.changed.run();
        });
        remove.addActionListener(e -> {
            stop(t);
            int[] sel = t.getSelectedRows();
            for (int k = sel.length - 1; k >= 0; k--) {
                m.items.remove(sel[k]);
            }
            m.fireTableDataChanged();
            m.changed.run();
        });
        up.addActionListener(e -> move(t, m, -1));
        down.addActionListener(e -> move(t, m, 1));
        return new JButton[]{add, remove, up, down};
    }

    private static <T> void move(JTable t, Rows<T> m, int by) {
        int r = t.getSelectedRow();
        int to = r + by;
        if (r < 0 || to < 0 || to >= m.items.size()) {
            return;
        }
        stop(t);
        m.items.add(to, m.items.remove(r));
        m.fireTableDataChanged();
        t.setRowSelectionInterval(to, to);
        m.changed.run();
    }

    static JPanel flow(JComponent... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        for (JComponent x : cs) {
            p.add(x);
        }
        return p;
    }

    static int row(JPanel p, int y, String label, JComponent c) {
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

    static JPanel form() {
        return new JPanel(new GridBagLayout());
    }
}
