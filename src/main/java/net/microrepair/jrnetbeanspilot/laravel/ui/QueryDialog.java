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
import java.awt.Font;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiFunction;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import net.microrepair.jrnetbeanspilot.laravel.expert.AppData;
import net.microrepair.jrnetbeanspilot.laravel.expert.QueryDesigner;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/** 0.18.0: the visual Query builder: columns, joins, filters, order; the code it writes and a preview of its rows. */
final class QueryDialog {

    private static final String NEW = "(a new query)";

    static final class Result {
        QueryDesigner.Spec spec;
        boolean tests;
        boolean force;
    }

    private QueryDialog() {
    }

    /**
     * Shows the dialog (EDT). {@code code}: the class the builder writes for a design; {@code preview}: runs a design
     * with parameters (called off the EDT) and answers {sql, columns, rows, more, ms} or {error}.
     */
    static Result show(Map<String, QueryDesigner.Spec> saved, AppData data, Function<QueryDesigner.Spec, String> code,
            BiFunction<QueryDesigner.Spec, Map<String, String>, Map<String, Object>> preview) {
        List<QueryDesigner.Join> joins = new ArrayList<>();
        List<QueryDesigner.Col> cols = new ArrayList<>();
        List<QueryDesigner.Filter> filters = new ArrayList<>();
        List<QueryDesigner.Order> orders = new ArrayList<>();

        JComboBox<String> open = new JComboBox<>();
        open.addItem(NEW);
        saved.keySet().forEach(open::addItem);
        JTextField name = new JTextField(22);
        JTextField description = new JTextField(36);
        JComboBox<String> base = new JComboBox<>(data.sources.keySet().toArray(new String[0]));
        JCheckBox useModel = new JCheckBox("Start from its model (its scopes, such as record ownership, apply)", true);
        JSpinner limit = new JSpinner(new SpinnerNumberModel(0, 0, 100000, 10));
        JCheckBox distinct = new JCheckBox("Distinct rows");
        JCheckBox page = new JCheckBox("A JSON / CSV page for it (/queries/...)", true);
        JCheckBox tests = new JCheckBox("Feature test", true);
        JCheckBox force = new JCheckBox("Make it again even when its class was changed outside the keep blocks", false);

        // the columns of the tables in the query (base and joins)
        java.util.function.Supplier<List<String>> tablesIn = () -> {
            List<String> t = new ArrayList<>();
            if (base.getSelectedItem() != null) {
                t.add(String.valueOf(base.getSelectedItem()));
            }
            joins.forEach(j -> {
                if (!j.table.isEmpty() && !t.contains(j.table)) {
                    t.add(j.table);
                }
            });
            return t;
        };
        Function<List<String>, List<String>> columnsOf = ts -> {
            List<String> out = new ArrayList<>();
            for (String t : ts) {
                AppData.Source s = data.sources.get(t);
                if (s != null) {
                    s.cols.forEach(c -> out.add(t + "." + c.name));
                }
            }
            return out;
        };

        EditTable.Rows<QueryDesigner.Col> cm = new EditTable.Rows<>(cols)
                .col("Column (table.column, or * to count rows)", c -> c.expr, (c, v) -> c.expr = (String) v)
                .col("Sum / count", c -> c.agg.isEmpty() ? "(the value)" : c.agg, (c, v) -> c.agg = "(the value)".equals(v) ? "" : (String) v)
                .col("Name in the result (optional)", c -> c.alias, (c, v) -> c.alias = (String) v)
                .col("Named", c -> c.expr.isEmpty() ? "" : c.name(), null);
        JTable ct = EditTable.table(cm, 300, 140, 200, 160);
        EditTable.combo(ct, 0, true, () -> {
            List<String> l = new ArrayList<>(List.of("*"));
            l.addAll(columnsOf.apply(tablesIn.get()));
            return l;
        });
        List<String> aggs = new ArrayList<>(QueryDesigner.AGGREGATES);
        aggs.set(0, "(the value)");
        EditTable.combo(ct, 1, false, () -> aggs);
        JButton allCols = new JButton("Add every column of the first table");
        allCols.addActionListener(e -> {
            EditTable.stop(ct);
            for (String c : columnsOf.apply(tablesIn.get().subList(0, Math.min(1, tablesIn.get().size())))) {
                if (cols.stream().noneMatch(x -> x.expr.equals(c))) {
                    cols.add(new QueryDesigner.Col(c, "", ""));
                }
            }
            cm.fireTableDataChanged();
        });

        EditTable.Rows<QueryDesigner.Join> jm = new EditTable.Rows<>(joins)
                .col("Kind", j -> j.type, (j, v) -> j.type = (String) v)
                .col("Table", j -> j.table, (j, v) -> j.table = (String) v)
                .col("Column of a table before it", j -> j.left, (j, v) -> j.left = (String) v)
                .col("= column of the joined table", j -> j.right, (j, v) -> j.right = (String) v);
        JTable jt = EditTable.table(jm, 80, 180, 260, 260);
        EditTable.combo(jt, 0, false, () -> List.of("left", "inner", "right"));
        EditTable.combo(jt, 1, false, () -> new ArrayList<>(data.sources.keySet()));
        EditTable.combo(jt, 2, true, () -> {
            int r = jt.getEditingRow();
            List<String> before = tablesIn.get().subList(0, 1 + Math.max(0, r));
            return columnsOf.apply(new ArrayList<>(before));
        });
        EditTable.combo(jt, 3, true, () -> {
            int r = jt.getEditingRow();
            return r < 0 ? List.of() : columnsOf.apply(List.of(joins.get(r).table));
        });
        JButton fk = new JButton("Add the joins of the foreign keys");
        fk.addActionListener(e -> {
            EditTable.stop(jt);
            if (base.getSelectedItem() != null) {
                joins.addAll(QueryDesigner.suggestJoins(data, String.valueOf(base.getSelectedItem()), joins));
                jm.fireTableDataChanged();
            }
        });

        EditTable.Rows<QueryDesigner.Filter> fm = new EditTable.Rows<>(filters)
                .col("Column", f -> f.expr, (f, v) -> f.expr = (String) v)
                .col("Comparison", f -> f.op, (f, v) -> f.op = (String) v)
                .col("Value (in: a, b; between: a, b; now, today)", f -> f.value, (f, v) -> f.value = (String) v)
                .col("or a parameter (filled where it is used)", f -> f.param, (f, v) -> f.param = (String) v);
        JTable ft = EditTable.table(fm, 240, 110, 260, 220);
        EditTable.combo(ft, 0, true, () -> columnsOf.apply(tablesIn.get()));
        EditTable.combo(ft, 1, false, () -> QueryDesigner.OPS);

        EditTable.Rows<QueryDesigner.Order> om = new EditTable.Rows<>(orders)
                .col("Order by (a column, or a name of the result)", o -> o.expr, (o, v) -> o.expr = (String) v)
                .col("Highest first", Boolean.class, o -> o.desc, (o, v) -> o.desc = Boolean.TRUE.equals(v));
        JTable ot = EditTable.table(om, 360, 120);
        EditTable.combo(ot, 0, true, () -> {
            List<String> l = new ArrayList<>();
            cols.forEach(c -> {
                if (!c.expr.isEmpty()) {
                    l.add(c.name());
                }
            });
            l.addAll(columnsOf.apply(tablesIn.get()));
            return l;
        });

        JTextArea codeArea = new JTextArea();
        codeArea.setEditable(false);
        codeArea.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));

        // the preview
        DefaultTableModel params = new DefaultTableModel(new Object[]{"Parameter", "Value for the preview"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return c == 1;
            }
        };
        JTable pt = EditTable.table(params, 160, 260);
        DefaultTableModel rows = new DefaultTableModel();
        JTable rt = new JTable(rows);
        rt.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        JLabel status = new JLabel("Run shows the first rows (in a transaction that is rolled back).");
        JTextArea sql = new JTextArea(3, 60);
        sql.setEditable(false);
        sql.setLineWrap(true);
        sql.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JButton run = new JButton("Run");

        java.util.function.Supplier<QueryDesigner.Spec> spec = () -> {
            EditTable.stop(ct);
            EditTable.stop(jt);
            EditTable.stop(ft);
            EditTable.stop(ot);
            QueryDesigner.Spec s = new QueryDesigner.Spec();
            s.name = name.getText().strip();
            s.description = description.getText().strip();
            s.table = base.getSelectedItem() == null ? "" : String.valueOf(base.getSelectedItem());
            s.useModel = useModel.isSelected();
            s.joins.addAll(joins);
            s.cols.addAll(cols);
            s.filters.addAll(filters);
            s.orders.addAll(orders);
            s.limit = (Integer) limit.getValue();
            s.distinct = distinct.isSelected();
            s.page = page.isSelected();
            return s;
        };
        Runnable refreshParams = () -> {
            Map<String, String> old = new LinkedHashMap<>();
            for (int r = 0; r < params.getRowCount(); r++) {
                old.put(String.valueOf(params.getValueAt(r, 0)), String.valueOf(params.getValueAt(r, 1)));
            }
            params.setRowCount(0);
            for (QueryDesigner.Filter f : filters) {
                String n = f.param.strip();
                if (!n.isEmpty()) {
                    boolean there = false;
                    for (int r = 0; r < params.getRowCount(); r++) {
                        there |= n.equals(params.getValueAt(r, 0));
                    }
                    if (!there) {
                        params.addRow(new Object[]{n, old.getOrDefault(n, "")});
                    }
                }
            }
        };
        run.addActionListener(e -> {
            if (pt.isEditing()) {
                pt.getCellEditor().stopCellEditing();
            }
            QueryDesigner.Spec s = spec.get();
            if (s.name.isEmpty()) {
                s.name = "Preview";
            }
            Map<String, String> values = new LinkedHashMap<>();
            for (int r = 0; r < params.getRowCount(); r++) {
                String v = String.valueOf(params.getValueAt(r, 1) == null ? "" : params.getValueAt(r, 1)).strip();
                if (!v.isEmpty()) {
                    values.put(String.valueOf(params.getValueAt(r, 0)), v);
                }
            }
            run.setEnabled(false);
            status.setText("Running ...");
            new SwingWorker<Map<String, Object>, Void>() {
                @Override
                protected Map<String, Object> doInBackground() {
                    return preview.apply(s, values);
                }

                @Override
                protected void done() {
                    run.setEnabled(true);
                    Map<String, Object> r;
                    try {
                        r = get();
                    } catch (Exception ex) {
                        r = Map.of("error", String.valueOf(ex.getCause() == null ? ex : ex.getCause()));
                    }
                    show(r, rows, status, sql);
                }
            }.execute();
        });

        JTabbedPane tabs = new JTabbedPane();
        tabs.addTab("Columns", tab(ct, EditTable.buttons(ct, cm, QueryDesigner.Col::new, "Add a column"), allCols,
                new JLabel("A sum or count groups the rows by the other columns.")));
        tabs.addTab("Joins", tab(jt, EditTable.buttons(jt, jm, QueryDesigner.Join::new, "Add a join"), fk));
        tabs.addTab("Filters", tab(ft, EditTable.buttons(ft, fm, QueryDesigner.Filter::new, "Add a filter"),
                new JLabel("A filter with a parameter applies only when the parameter is given.")));
        JPanel orderTab = tab(ot, EditTable.buttons(ot, om, QueryDesigner.Order::new, "Add an order"));
        orderTab.add(EditTable.flow(new JLabel("At most"), limit, new JLabel("rows (0 = all)"), distinct), BorderLayout.NORTH);
        tabs.addTab("Order and limit", orderTab);
        tabs.addTab("Code", new JScrollPane(codeArea));
        JPanel prev = new JPanel(new BorderLayout(0, 4));
        JScrollPane ps = new JScrollPane(pt);
        ps.setPreferredSize(new Dimension(440, 90));
        JPanel prevTop = new JPanel(new BorderLayout(6, 0));
        prevTop.add(ps, BorderLayout.CENTER);
        prevTop.add(EditTable.flow(run), BorderLayout.EAST);
        JPanel prevNorth = new JPanel(new BorderLayout(0, 4));
        prevNorth.add(prevTop, BorderLayout.NORTH);
        prevNorth.add(new JScrollPane(sql), BorderLayout.CENTER);
        prev.add(prevNorth, BorderLayout.NORTH);
        prev.add(new JScrollPane(rt), BorderLayout.CENTER);
        prev.add(status, BorderLayout.SOUTH);
        tabs.addTab("Preview", prev);
        tabs.addChangeListener(e -> {
            String t = tabs.getTitleAt(tabs.getSelectedIndex());
            if (t.equals("Code")) {
                QueryDesigner.Spec s = spec.get();
                try {
                    codeArea.setText(code.apply(s));
                } catch (RuntimeException ex) {
                    codeArea.setText("// " + ex.getMessage());
                }
                codeArea.setCaretPosition(0);
            } else if (t.equals("Preview")) {
                refreshParams.run();
            }
        });

        Runnable load = () -> {
            Object o = open.getSelectedItem();
            QueryDesigner.Spec s = o == null || NEW.equals(o) ? null : saved.get(String.valueOf(o));
            joins.clear();
            cols.clear();
            filters.clear();
            orders.clear();
            if (s == null) {
                name.setText("");
                description.setText("");
                limit.setValue(0);
                distinct.setSelected(false);
                page.setSelected(true);
            } else {
                name.setText(s.name);
                description.setText(s.description);
                base.setSelectedItem(s.table);
                useModel.setSelected(s.useModel);
                joins.addAll(s.joins);
                cols.addAll(s.cols);
                filters.addAll(s.filters);
                orders.addAll(s.orders);
                limit.setValue(s.limit);
                distinct.setSelected(s.distinct);
                page.setSelected(s.page);
            }
            name.setEditable(s == null);
            cm.fireTableDataChanged();
            jm.fireTableDataChanged();
            fm.fireTableDataChanged();
            om.fireTableDataChanged();
        };
        open.addActionListener(e -> load.run());
        Runnable modelBox = () -> {
            AppData.Source s = base.getSelectedItem() == null ? null : data.sources.get(String.valueOf(base.getSelectedItem()));
            boolean has = s != null && !s.model.isEmpty();
            useModel.setEnabled(has);
            useModel.setText(has ? "Start from its model, " + s.model + " (its scopes, such as record ownership, apply)" : "(this table has no model: DB::table)");
        };
        base.addActionListener(e -> modelBox.run());
        modelBox.run();
        load.run();

        JPanel top = EditTable.form();
        int y = 0;
        y = EditTable.row(top, y, "Open:", EditTable.flow(open, new JLabel("a query of app/Queries made by the builder")));
        y = EditTable.row(top, y, "Name (class):", EditTable.flow(name, new JLabel("such as SalesPerCustomer"), new JLabel("  What it is:"), description));
        y = EditTable.row(top, y, "Starts from:", EditTable.flow(base, useModel));
        EditTable.row(top, y, "", EditTable.flow(page, tests, force));
        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.add(top, BorderLayout.NORTH);
        root.add(tabs, BorderLayout.CENTER);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(1060, 640));

        while (true) {
            DialogDescriptor dd = new DialogDescriptor(root, "Query Builder");
            if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
                return null;
            }
            Result r = new Result();
            r.spec = spec.get();
            r.tests = tests.isSelected();
            r.force = force.isSelected();
            String problem = code == null ? "" : problemOf(r.spec, code);
            if (problem.isEmpty()) {
                return r;
            }
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(problem, NotifyDescriptor.WARNING_MESSAGE));
        }
    }

    /** The design's problem, as the code writer says it ("" when none). */
    private static String problemOf(QueryDesigner.Spec s, Function<QueryDesigner.Spec, String> code) {
        try {
            String c = code.apply(s);
            return c.startsWith("!") ? c.substring(1) : "";
        } catch (RuntimeException ex) {
            return ex.getMessage();
        }
    }

    private static JPanel tab(JTable t, JButton[] buttons, javax.swing.JComponent... more) {
        JPanel p = new JPanel(new BorderLayout(0, 4));
        p.add(new JScrollPane(t), BorderLayout.CENTER);
        List<javax.swing.JComponent> b = new ArrayList<>(List.of(buttons));
        b.addAll(List.of(more));
        p.add(EditTable.flow(b.toArray(new javax.swing.JComponent[0])), BorderLayout.SOUTH);
        return p;
    }

    @SuppressWarnings("unchecked")
    private static void show(Map<String, Object> r, DefaultTableModel rows, JLabel status, JTextArea sql) {
        if (r.get("error") != null) {
            rows.setDataVector(new Object[0][0], new Object[0]);
            status.setText("<html><font color='#c0392b'>" + esc(String.valueOf(r.get("error"))) + "</font></html>");
            sql.setText("");
            return;
        }
        List<Object> cols = (List<Object>) r.getOrDefault("columns", List.of());
        List<Object> data = (List<Object>) r.getOrDefault("rows", List.of());
        Object[][] v = new Object[data.size()][cols.size()];
        for (int i = 0; i < data.size(); i++) {
            Map<String, Object> row = (Map<String, Object>) data.get(i);
            for (int k = 0; k < cols.size(); k++) {
                v[i][k] = row.get(String.valueOf(cols.get(k)));
            }
        }
        rows.setDataVector(v, cols.toArray());
        sql.setText(r.get("sql") + (r.get("bindings") instanceof List && !((List<?>) r.get("bindings")).isEmpty() ? "\nvalues: " + r.get("bindings") : ""));
        status.setText(data.size() + (data.size() == 1 ? " row" : " rows") + (Boolean.TRUE.equals(r.get("more")) ? " (more not shown)" : "")
                + " in " + r.get("ms") + " ms (" + r.get("driver") + ").");
    }

    private static String esc(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
