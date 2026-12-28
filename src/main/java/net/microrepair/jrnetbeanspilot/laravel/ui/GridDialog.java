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
import java.util.List;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.AbstractTableModel;
import net.microrepair.jrnetbeanspilot.laravel.expert.GridGenerator;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/**
 * 0.15.0: "Data Grid for a Model": choose the model, then for each column whether it shows, is searched, sorted,
 * edited in the grid (double click), in the add / edit window, summed in the footer, and its format; then the
 * features (window, inline edit, delete, bulk delete, export formats, import), the page's URL and middleware.
 */
final class GridDialog {

    private static final String[] FORMATS = {"text", "money", "number", "date", "datetime", "boolean", "badge", "image", "file"};
    private static final String[] COLS = {"Show", "Column", "Label", "Format", "Search", "Sort", "Edit in grid", "In window", "Total", "Show when (field=values)", "Step"};

    private GridDialog() {
    }

    /** Shows the dialog (EDT); {@code load} gives the grid of a model (null when its table is not found). */
    static GridGenerator.Spec show(List<String> models, String preferred, Function<String, GridGenerator.Spec> load) {
        if (models.isEmpty()) {
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message("The project has no models yet (app/Models). Make one first, "
                    + "for example with Generate from a Database Table.", NotifyDescriptor.WARNING_MESSAGE));
            return null;
        }
        JComboBox<String> model = new JComboBox<>(models.toArray(new String[0]));
        if (preferred != null && models.contains(preferred)) {
            model.setSelectedItem(preferred);
        }
        GridGenerator.Spec[] spec = {null};
        AbstractTableModel tm = new AbstractTableModel() {
            @Override
            public int getRowCount() {
                return spec[0] == null ? 0 : spec[0].columns.size();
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
                return c == 1 || c == 2 || c == 3 || c == 9 ? String.class : c == 10 ? Integer.class : Boolean.class;
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                GridGenerator.Column col = spec[0].columns.get(r);
                boolean key = col.type.equals("key");
                return c != 1 && !(key && (c == 6 || c == 7));
            }

            @Override
            public Object getValueAt(int r, int c) {
                GridGenerator.Column col = spec[0].columns.get(r);
                switch (c) {
                    case 0: return col.show;
                    case 1: return col.name + "  (" + (col.type.equals("key") ? "key" : col.type) + ")";
                    case 2: return col.label;
                    case 3: return col.format;
                    case 4: return col.search;
                    case 5: return col.sort;
                    case 6: return col.inline;
                    case 7: return col.form;
                    case 8: return col.total;
                    case 9: return col.showIf;
                    default: return col.step;
                }
            }

            @Override
            public void setValueAt(Object v, int r, int c) {
                GridGenerator.Column col = spec[0].columns.get(r);
                switch (c) {
                    case 0: col.show = (Boolean) v; break;
                    case 2: col.label = String.valueOf(v).strip(); break;
                    case 3: col.format = String.valueOf(v); break;
                    case 4: col.search = (Boolean) v; break;
                    case 5: col.sort = (Boolean) v; break;
                    case 6: col.inline = (Boolean) v; break;
                    case 7: col.form = (Boolean) v; break;
                    case 8: col.total = (Boolean) v; break;
                    case 9: col.showIf = String.valueOf(v == null ? "" : v).strip(); break;
                    default: col.step = v == null ? 1 : Math.max(1, (Integer) v); break;
                }
            }
        };
        JTable table = new JTable(tm);
        table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 6);
        table.getColumnModel().getColumn(3).setCellEditor(new DefaultCellEditor(new JComboBox<>(FORMATS)));
        int[] widths = {45, 170, 140, 80, 50, 40, 75, 70, 45, 150, 40};
        for (int k = 0; k < widths.length; k++) {
            table.getColumnModel().getColumn(k).setPreferredWidth(widths[k]);
        }
        JTextField title = new JTextField(20);
        JTextField url = new JTextField(20);
        JTextField middleware = new JTextField(10);
        JTextField controller = new JTextField(20);
        JCheckBox modal = new JCheckBox("Add / edit / view in a window", true);
        JCheckBox inline = new JCheckBox("Edit in the grid (double click a cell)", true);
        JCheckBox delete = new JCheckBox("Delete", true);
        JCheckBox bulk = new JCheckBox("Bulk delete (check boxes)", true);
        JCheckBox xlsx = new JCheckBox("Excel", true);
        JCheckBox csv = new JCheckBox("CSV", true);
        JCheckBox pdf = new JCheckBox("PDF", true);
        JCheckBox print = new JCheckBox("Print", true);
        JCheckBox importOn = new JCheckBox("Import CSV, Excel, JSON", true);
        JComboBox<String> importKey = new JComboBox<>();
        JCheckBox tests = new JCheckBox("Feature tests", true);
        JCheckBox hooks = new JCheckBox("A hooks class for your own code (app/Hooks, written once)", true);
        JCheckBox force = new JCheckBox("Make it again even when its files were changed outside their keep blocks", false);
        JCheckBox page = new JCheckBox("A page for each record with its related records", true);
        JLabel info = new JLabel(" ");
        Runnable loadModel = () -> {
            GridGenerator.Spec s = load.apply(String.valueOf(model.getSelectedItem()));
            spec[0] = s;
            tm.fireTableDataChanged();
            importKey.removeAllItems();
            if (s == null) {
                info.setText("<html><font color='#C07A00'>The table of this model was not found in the migrations or the database.</font></html>");
                return;
            }
            info.setText(s.columns.size() + " columns of the " + s.entity.table + " table" + (s.children.isEmpty() ? "." : "; related: "
                    + String.join(", ", s.children.keySet()) + "."));
            page.setEnabled(!s.children.isEmpty());
            page.setSelected(s.page);
            title.setText(s.title);
            url.setText(s.url);
            middleware.setText(s.middleware);
            controller.setText(s.controller);
            for (GridGenerator.Column c : s.columns) {
                importKey.addItem(c.name);
            }
            importKey.setSelectedItem(s.importKey);
        };
        model.addActionListener(ev -> loadModel.run());
        loadModel.run();

        JPanel top = new JPanel(new GridBagLayout());
        int y = 0;
        y = row(top, y, "Model:", flow(model, info));
        y = row(top, y, "Title:", flow(title, new JLabel("URL:"), url, new JLabel("Middleware:"), middleware));
        row(top, y, "Controller:", flow(controller));
        JPanel features = new JPanel(new GridBagLayout());
        y = 0;
        y = row(features, y, "The grid:", flow(modal, inline, delete, bulk));
        y = row(features, y, "Export:", flow(xlsx, csv, pdf, print));
        y = row(features, y, "Import:", flow(importOn, new JLabel("rows are found again by:"), importKey));
        y = row(features, y, "Related:", flow(page));
        y = row(features, y, "", flow(tests, hooks));
        row(features, y, "Made again:", flow(force));
        features.setBorder(BorderFactory.createTitledBorder("What the grid does"));
        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.add(top, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createTitledBorder("Columns"));
        root.add(sp, BorderLayout.CENTER);
        root.add(features, BorderLayout.SOUTH);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(1060, 660));

        while (true) {
            DialogDescriptor dd = new DialogDescriptor(root, "Data Grid for a Model (Inline Edit, Export, Import)");
            if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
                return null;
            }
            if (table.isEditing()) {
                table.getCellEditor().stopCellEditing();
            }
            GridGenerator.Spec s = spec[0];
            String problem = s == null ? "Choose a model whose table is known." : "";
            if (s != null) {
                s.title = title.getText().strip().isEmpty() ? s.title : title.getText().strip();
                s.url = url.getText().strip();
                s.middleware = middleware.getText().strip();
                s.controller = controller.getText().strip();
                s.modal = modal.isSelected();
                s.inline = inline.isSelected();
                s.delete = delete.isSelected();
                s.bulk = bulk.isSelected();
                s.export.clear();
                if (xlsx.isSelected()) {
                    s.export.add("xlsx");
                }
                if (csv.isSelected()) {
                    s.export.add("csv");
                }
                if (pdf.isSelected()) {
                    s.export.add("pdf");
                }
                if (print.isSelected()) {
                    s.export.add("print");
                }
                s.importOn = importOn.isSelected();
                s.importKey = importKey.getSelectedItem() == null ? s.importKey : String.valueOf(importKey.getSelectedItem());
                s.tests = tests.isSelected();
                s.hooks = hooks.isSelected();
                s.force = force.isSelected();
                s.page = page.isSelected() && !s.children.isEmpty();
                for (GridGenerator.Column c : s.columns) {
                    if (!c.showIf.isEmpty() && !c.showIf.matches("\\s*\\w+\\s*=\\s*.+")) {
                        problem = c.name + ": write the condition as field=value (status=shipped) or field=value1,value2.";
                    }
                }
                if (!problem.isEmpty()) {
                    // the condition's message
                } else if (!s.url.matches("/[A-Za-z0-9_\\-/]*")) {
                    problem = "The URL must start with / (for example /orders/grid).";
                } else if (!s.controller.matches("(?:[A-Z]\\w*/)*[A-Z]\\w*")) {
                    problem = "The controller must be a class name such as OrderGridController.";
                } else if (s.columns.stream().noneMatch(c -> c.show)) {
                    problem = "Show at least one column.";
                }
            }
            if (problem.isEmpty()) {
                return s;
            }
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(problem, NotifyDescriptor.WARNING_MESSAGE));
        }
    }

    private static JPanel flow(JComponent... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        for (JComponent c : cs) {
            p.add(c);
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
