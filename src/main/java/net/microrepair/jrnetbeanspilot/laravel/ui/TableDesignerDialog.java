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
import java.util.Arrays;
import java.util.List;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.AbstractTableModel;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;
import net.microrepair.jrnetbeanspilot.laravel.expert.TableDesigner;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/**
 * 0.16.0: the table designer's dialog: a new table (its model's name, then the columns), or a table that is there
 * (its columns as they are, to change, rename, remove, or add to), with created_at / updated_at, soft delete, and
 * what to make (migration and model, CRUD pages, or a data grid).
 */
final class TableDesignerDialog {

    private static final String[] COLS = {"Name", "Type", "Size", "Decimals", "Nullable", "Default", "Unique", "Index", "Choices (enum)",
        "Points to (table)", "On delete", "Remove"};
    private static final String[] ON_DELETE = {"", "cascade", "restrict", "set null"};

    private TableDesignerDialog() {
    }

    /**
     * Shows the dialog (EDT). {@code load}: the design of a model's table (null when it is not found);
     * {@code check}: the design's problem ("" when it can be made).
     */
    static TableDesigner.Design show(List<String> models, List<String> tables, String preferred,
            Function<String, TableDesigner.Design> load, Function<TableDesigner.Design, String> check) {
        JRadioButton newTable = new JRadioButton("A new table, for the model:", true);
        JRadioButton oldTable = new JRadioButton("Change the table of:");
        ButtonGroup mode = new ButtonGroup();
        mode.add(newTable);
        mode.add(oldTable);
        JTextField newModel = new JTextField("Product", 14);
        JTextField tableName = new JTextField("products", 14);
        JComboBox<String> oldModel = new JComboBox<>(models.toArray(new String[0]));
        oldTable.setEnabled(!models.isEmpty());
        if (preferred != null && models.contains(preferred)) {
            oldModel.setSelectedItem(preferred);
            oldTable.setSelected(true);
        }
        JCheckBox timestamps = new JCheckBox("created_at / updated_at", true);
        JCheckBox softDeletes = new JCheckBox("Soft delete (deleted_at)");
        JRadioButton makeModel = new JRadioButton("Migration and model", true);
        JRadioButton makeCrud = new JRadioButton("+ CRUD pages");
        JRadioButton makeGrid = new JRadioButton("+ a data grid");
        ButtonGroup make = new ButtonGroup();
        make.add(makeModel);
        make.add(makeCrud);
        make.add(makeGrid);
        JCheckBox wire = new JCheckBox("New columns also go to the forms, validation, lists and factory", true);
        JLabel info = new JLabel(" ");
        TableDesigner.Design[] d = {TableDesigner.blank("Product")};

        AbstractTableModel tm = new AbstractTableModel() {
            @Override
            public int getRowCount() {
                return d[0].cols.size();
            }

            @Override
            public int getColumnCount() {
                return COLS.length;
            }

            @Override
            public String getColumnName(int c) {
                return COLS[c];
            }

            @Override
            public Class<?> getColumnClass(int c) {
                return c == 4 || c == 6 || c == 7 || c == 11 ? Boolean.class : c == 2 || c == 3 ? Integer.class : String.class;
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                TableDesigner.Col col = d[0].cols.get(r);
                return c != 11 || !col.original.isEmpty();
            }

            @Override
            public Object getValueAt(int r, int c) {
                TableDesigner.Col x = d[0].cols.get(r);
                switch (c) {
                    case 0: return x.name;
                    case 1: return x.type;
                    case 2: return x.length;
                    case 3: return x.scale;
                    case 4: return x.nullable;
                    case 5: return x.defaultValue == null ? "" : x.defaultValue;
                    case 6: return x.unique;
                    case 7: return x.index;
                    case 8: return String.join(", ", x.options);
                    case 9: return x.references;
                    case 10: return x.onDelete;
                    default: return x.drop;
                }
            }

            @Override
            public void setValueAt(Object v, int r, int c) {
                TableDesigner.Col x = d[0].cols.get(r);
                String s = v == null ? "" : String.valueOf(v).strip();
                switch (c) {
                    case 0: x.name = s; break;
                    case 1:
                        x.type = s;
                        if (s.equals("foreign") && x.references.isEmpty() && x.name.endsWith("_id")) {
                            x.references = Inflector.plural(x.name.replaceFirst("_id$", ""));
                        }
                        break;
                    case 2: x.length = v == null ? 0 : (Integer) v; break;
                    case 3: x.scale = v == null ? -1 : (Integer) v; break;
                    case 4: x.nullable = (Boolean) v; break;
                    case 5: x.defaultValue = s.isEmpty() ? null : s; break;
                    case 6: x.unique = (Boolean) v; break;
                    case 7: x.index = (Boolean) v; break;
                    case 8:
                        x.options.clear();
                        for (String o : s.split("\\s*,\\s*")) {
                            if (!o.isEmpty()) {
                                x.options.add(o);
                            }
                        }
                        break;
                    case 9: x.references = s; break;
                    case 10: x.onDelete = s; break;
                    default: x.drop = (Boolean) v; break;
                }
                fireTableRowsUpdated(r, r);
            }
        };
        JTable table = new JTable(tm);
        table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 6);
        table.getColumnModel().getColumn(1).setCellEditor(new DefaultCellEditor(new JComboBox<>(TableDesigner.TYPES)));
        JComboBox<String> refs = new JComboBox<>(tables.toArray(new String[0]));
        refs.setEditable(true);
        table.getColumnModel().getColumn(9).setCellEditor(new DefaultCellEditor(refs));
        table.getColumnModel().getColumn(10).setCellEditor(new DefaultCellEditor(new JComboBox<>(ON_DELETE)));
        int[] widths = {130, 90, 45, 60, 60, 70, 50, 45, 120, 110, 75, 55};
        for (int k = 0; k < widths.length; k++) {
            table.getColumnModel().getColumn(k).setPreferredWidth(widths[k]);
        }
        JButton add = new JButton("Add a column");
        JButton removeNew = new JButton("Take out the new column");
        JButton up = new JButton("\u2191");
        JButton down = new JButton("\u2193");
        Runnable sync = () -> {
            boolean fresh = newTable.isSelected();
            newModel.setEnabled(fresh);
            tableName.setEnabled(fresh);
            oldModel.setEnabled(!fresh);
            makeModel.setText(fresh ? "Migration and model" : "Migration and model changes");
            makeCrud.setEnabled(fresh);
            makeGrid.setEnabled(fresh);
            if (!fresh) {
                makeModel.setSelected(true);
            }
            wire.setEnabled(!fresh);
        };
        Runnable reload = () -> {
            if (table.isEditing()) {
                table.getCellEditor().cancelCellEditing();
            }
            if (newTable.isSelected()) {
                TableDesigner.Design fresh = TableDesigner.blank(newModel.getText().strip().isEmpty() ? "Product" : newModel.getText().strip());
                fresh.table = tableName.getText().strip();
                d[0] = fresh;
                info.setText("A new table: name its columns. id, created_at and updated_at are added by themselves.");
            } else {
                TableDesigner.Design old = load.apply(String.valueOf(oldModel.getSelectedItem()));
                if (old == null) {
                    info.setText("<html><font color='#C07A00'>The table of this model was not found in the migrations or the database.</font></html>");
                    d[0] = TableDesigner.blank("Product");
                    d[0].cols.clear();
                } else {
                    d[0] = old;
                    info.setText("The " + old.table + " table as it is: change, rename (type the new name), tick Remove, or add columns.");
                }
            }
            timestamps.setSelected(d[0].timestamps);
            softDeletes.setSelected(d[0].softDeletes);
            sync.run();
            tm.fireTableDataChanged();
        };
        newTable.addActionListener(ev -> reload.run());
        oldTable.addActionListener(ev -> reload.run());
        oldModel.addActionListener(ev -> {
            if (oldTable.isSelected()) {
                reload.run();
            }
        });
        newModel.getDocument().addDocumentListener(new ApiClientWizard.Changed(() -> {
            if (newTable.isSelected()) {
                String m = newModel.getText().strip();
                tableName.setText(m.matches("[A-Z][A-Za-z0-9]*") ? Inflector.table(m) : tableName.getText());
            }
        }));
        add.addActionListener(ev -> {
            TableDesigner.Col c = new TableDesigner.Col();
            c.name = "column_" + (d[0].cols.size() + 1);
            c.nullable = d[0].existing;
            d[0].cols.add(c);
            tm.fireTableDataChanged();
            int r = d[0].cols.size() - 1;
            table.setRowSelectionInterval(r, r);
            table.editCellAt(r, 0);
        });
        removeNew.addActionListener(ev -> {
            int r = table.getSelectedRow();
            if (r >= 0 && d[0].cols.get(r).original.isEmpty()) {
                if (table.isEditing()) {
                    table.getCellEditor().cancelCellEditing();
                }
                d[0].cols.remove(r);
                tm.fireTableDataChanged();
            } else if (r >= 0) {
                info.setText("An existing column is removed with its Remove box (the migration drops it).");
            }
        });
        up.addActionListener(ev -> move(table, tm, d[0].cols, -1));
        down.addActionListener(ev -> move(table, tm, d[0].cols, 1));
        reload.run();

        JPanel top = new JPanel(new GridBagLayout());
        int y = 0;
        y = row(top, y, "Table:", flow(newTable, newModel, new JLabel("table:"), tableName));
        y = row(top, y, "", flow(oldTable, oldModel));
        row(top, y, "", flow(info));
        JPanel tools = flow(add, removeNew, up, down);
        JPanel center = new JPanel(new BorderLayout());
        JScrollPane sp = new JScrollPane(table);
        center.add(sp, BorderLayout.CENTER);
        center.add(tools, BorderLayout.SOUTH);
        center.setBorder(BorderFactory.createTitledBorder("Columns (for a foreign key: type foreign and the table it points to)"));
        JPanel bottom = new JPanel(new GridBagLayout());
        y = 0;
        y = row(bottom, y, "Also:", flow(timestamps, softDeletes));
        y = row(bottom, y, "Make:", flow(makeModel, makeCrud, makeGrid));
        row(bottom, y, "", flow(wire));
        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.add(top, BorderLayout.NORTH);
        root.add(center, BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(1100, 600));

        while (true) {
            DialogDescriptor dd = new DialogDescriptor(root, "Table Designer (Migration, Model, Pages)");
            if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
                return null;
            }
            if (table.isEditing()) {
                table.getCellEditor().stopCellEditing();
            }
            TableDesigner.Design x = d[0];
            if (newTable.isSelected()) {
                x.model = newModel.getText().strip();
                x.table = tableName.getText().strip();
            }
            x.timestamps = timestamps.isSelected();
            x.softDeletes = softDeletes.isSelected();
            x.make = makeGrid.isSelected() ? "grid" : makeCrud.isSelected() ? "crud" : "model";
            x.wire = wire.isSelected();
            String problem = check.apply(x);
            if (problem.isEmpty()) {
                long removed = x.cols.stream().filter(c -> c.drop).count();
                if (removed > 0) {
                    List<String> names = new ArrayList<>();
                    x.cols.stream().filter(c -> c.drop).forEach(c -> names.add(c.name));
                    NotifyDescriptor.Confirmation sure = new NotifyDescriptor.Confirmation("Remove " + String.join(", ", names) + " from the "
                            + x.table + " table? Its data is deleted when the migration runs.", NotifyDescriptor.OK_CANCEL_OPTION);
                    if (DialogDisplayer.getDefault().notify(sure) != NotifyDescriptor.OK_OPTION) {
                        continue;
                    }
                }
                return x;
            }
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(problem, NotifyDescriptor.WARNING_MESSAGE));
        }
    }

    private static void move(JTable table, AbstractTableModel tm, List<TableDesigner.Col> cols, int by) {
        int r = table.getSelectedRow();
        int to = r + by;
        if (r < 0 || to < 0 || to >= cols.size()) {
            return;
        }
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        TableDesigner.Col c = cols.remove(r);
        cols.add(to, c);
        tm.fireTableDataChanged();
        table.setRowSelectionInterval(to, to);
    }

    private static JPanel flow(JComponent... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        Arrays.stream(cs).forEach(p::add);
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
