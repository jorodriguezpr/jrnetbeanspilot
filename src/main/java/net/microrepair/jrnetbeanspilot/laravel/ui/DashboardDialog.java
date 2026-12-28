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
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import net.microrepair.jrnetbeanspilot.laravel.expert.AppData;
import net.microrepair.jrnetbeanspilot.laravel.expert.DashboardGenerator;
import net.microrepair.jrnetbeanspilot.laravel.expert.DashboardGenerator.Widget;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/** 0.18.0: the Dashboard builder: the widgets (numbers, charts, latest records, saved queries) and the page. */
final class DashboardDialog {

    private DashboardDialog() {
    }

    /**
     * Shows the dialog (EDT). {@code routes}: route names for the widgets' links; {@code queries}: the saved queries;
     * {@code problem}: the generator's check of a design ("" when it is fine).
     */
    static DashboardGenerator.Spec show(DashboardGenerator.Spec current, AppData data, List<String> routes, List<String> queries,
            boolean hasMenu, Function<DashboardGenerator.Spec, String> problem) {
        DefaultListModel<Widget> lm = new DefaultListModel<>();
        current.widgets.forEach(w -> lm.addElement(w.copy()));
        boolean fresh = lm.isEmpty();
        if (fresh) {
            DashboardGenerator.suggest(data).forEach(lm::addElement);
        }
        JList<Widget> list = new JList<>(lm);
        list.setCellRenderer((l, w, i, sel, focus) -> {
            JLabel x = new JLabel((i + 1) + ". " + w.describe());
            x.setOpaque(true);
            x.setBorder(BorderFactory.createEmptyBorder(3, 6, 3, 6));
            x.setBackground(sel ? l.getSelectionBackground() : l.getBackground());
            x.setForeground(sel ? l.getSelectionForeground() : l.getForeground());
            return x;
        });

        List<String> models = new ArrayList<>();
        data.withModels().forEach(s -> models.add(s.model));
        JComboBox<String> type = new JComboBox<>(new String[]{"stat", "chart", "list", "query"});
        JTextField label = new JTextField(28);
        JSpinner width = new JSpinner(new SpinnerNumberModel(1, 1, 4, 1));
        JComboBox<String> model = new JComboBox<>(models.toArray(new String[0]));
        JComboBox<String> measure = new JComboBox<>(DashboardGenerator.MEASURES.toArray(new String[0]));
        JComboBox<String> column = new JComboBox<>();
        JComboBox<String> date = new JComboBox<>();
        JComboBox<String> period = new JComboBox<>(DashboardGenerator.PERIODS.toArray(new String[0]));
        JCheckBox compare = new JCheckBox("Show the change from the period before");
        JComboBox<String> format = new JComboBox<>(DashboardGenerator.FORMATS.toArray(new String[0]));
        JComboBox<String> by = new JComboBox<>();
        JComboBox<String> chart = new JComboBox<>();
        JSpinner months = new JSpinner(new SpinnerNumberModel(12, 1, 366, 1));
        JSpinner limit = new JSpinner(new SpinnerNumberModel(10, 1, 200, 1));
        JTextField columns = new JTextField(28);
        JComboBox<String> order = new JComboBox<>();
        JComboBox<String> link = new JComboBox<>();
        link.addItem("");
        routes.forEach(link::addItem);
        link.setEditable(true);
        JComboBox<String> query = new JComboBox<>(queries.toArray(new String[0]));
        JTextField labelColumn = new JTextField(14);
        JTextField valueColumn = new JTextField(14);
        JTextField where = new JTextField(28);
        JTextField roles = new JTextField(20);

        Function<String, AppData.Source> src = m -> {
            for (AppData.Source s : data.sources.values()) {
                if (s.model.equals(m)) {
                    return s;
                }
            }
            return null;
        };
        boolean[] loading = {false};
        Runnable columnsOfModel = () -> {
            AppData.Source s = src.apply(String.valueOf(model.getSelectedItem()));
            Object c = column.getSelectedItem();
            Object d = date.getSelectedItem();
            Object b = by.getSelectedItem();
            Object o = order.getSelectedItem();
            column.removeAllItems();
            date.removeAllItems();
            by.removeAllItems();
            order.removeAllItems();
            by.addItem("month");
            by.addItem("day");
            order.addItem("");
            if (s != null) {
                for (AppData.Col x : s.cols) {
                    if (x.numeric()) {
                        column.addItem(x.name);
                    }
                    if (x.date()) {
                        date.addItem(x.name);
                    }
                    if (x.groupable() && !x.name.matches("(?i).*(password|token|email|secret).*")) {
                        by.addItem(x.name);
                    }
                    order.addItem(x.name);
                }
            }
            column.setSelectedItem(c);
            date.setSelectedItem(d == null ? "created_at" : d);
            by.setSelectedItem(b == null ? "month" : b);
            order.setSelectedItem(o);
        };
        Runnable kinds = () -> {
            String t = String.valueOf(type.getSelectedItem());
            boolean stat = t.equals("stat");
            boolean ch = t.equals("chart");
            boolean ls = t.equals("list");
            boolean q = t.equals("query");
            Object sel = chart.getSelectedItem();
            chart.removeAllItems();
            if (q) {
                chart.addItem("table");
            }
            DashboardGenerator.CHARTS.forEach(chart::addItem);
            chart.setSelectedItem(sel == null ? (q ? "table" : "bar") : sel);
            model.setEnabled(!q);
            measure.setEnabled(stat || ch);
            column.setEnabled((stat || ch) && !"count".equals(measure.getSelectedItem()));
            period.setEnabled(stat);
            compare.setEnabled(stat && !"all".equals(period.getSelectedItem()));
            String b = String.valueOf(by.getSelectedItem());
            date.setEnabled(stat && !"all".equals(period.getSelectedItem()) || ch && (b.equals("month") || b.equals("day")));
            format.setEnabled(!ls);
            by.setEnabled(ch);
            chart.setEnabled(ch || q);
            months.setEnabled(ch && (b.equals("month") || b.equals("day")));
            limit.setEnabled(ls || q || ch && !(b.equals("month") || b.equals("day")));
            columns.setEnabled(ls);
            order.setEnabled(ls);
            where.setEnabled(!q);
            query.setEnabled(q);
            boolean qc = q && !"table".equals(chart.getSelectedItem());
            labelColumn.setEnabled(qc);
            valueColumn.setEnabled(qc);
        };
        int[] cur = {-1};
        Runnable save = () -> {
            if (cur[0] < 0 || cur[0] >= lm.size()) {
                return;
            }
            Widget w = lm.get(cur[0]);
            w.type = String.valueOf(type.getSelectedItem());
            w.label = label.getText().strip();
            w.width = (Integer) width.getValue();
            w.model = model.getSelectedItem() == null ? "" : String.valueOf(model.getSelectedItem());
            w.measure = String.valueOf(measure.getSelectedItem());
            w.column = column.getSelectedItem() == null ? "" : String.valueOf(column.getSelectedItem());
            w.date = date.getSelectedItem() == null ? "created_at" : String.valueOf(date.getSelectedItem());
            w.period = String.valueOf(period.getSelectedItem());
            w.compare = compare.isSelected();
            w.format = String.valueOf(format.getSelectedItem());
            w.by = by.getSelectedItem() == null ? "month" : String.valueOf(by.getSelectedItem());
            w.chart = chart.getSelectedItem() == null ? "bar" : String.valueOf(chart.getSelectedItem());
            w.months = (Integer) months.getValue();
            w.limit = (Integer) limit.getValue();
            w.columns.clear();
            for (String c : columns.getText().split("\\s*,\\s*")) {
                if (!c.isBlank()) {
                    w.columns.add(c.strip());
                }
            }
            w.order = order.getSelectedItem() == null ? "" : String.valueOf(order.getSelectedItem());
            w.link = link.getSelectedItem() == null ? "" : String.valueOf(link.getSelectedItem()).strip();
            w.query = query.getSelectedItem() == null ? "" : String.valueOf(query.getSelectedItem());
            w.labelColumn = labelColumn.getText().strip();
            w.valueColumn = valueColumn.getText().strip();
            w.where.clear();
            for (String f : where.getText().split(";")) {
                String[] p = f.strip().split("\\s+", 3);
                if (p.length >= 2 && !p[0].isEmpty()) {
                    String op = p[1];
                    String v = p.length > 2 ? p[2] : "";
                    if (op.equals("is") && v.matches("(?i)(not )?empty")) {
                        op = v.toLowerCase().startsWith("not") ? "is not empty" : "is empty";
                        v = "";
                    }
                    w.where.add(new String[]{p[0], op, v});
                }
            }
            w.roles.clear();
            for (String r : roles.getText().split("\\s*,\\s*")) {
                if (!r.isBlank()) {
                    w.roles.add(r.strip());
                }
            }
            list.repaint();
        };
        Runnable load = () -> {
            int i = list.getSelectedIndex();
            cur[0] = i;
            if (i < 0) {
                return;
            }
            loading[0] = true;
            Widget w = lm.get(i);
            type.setSelectedItem(w.type);
            label.setText(w.label);
            width.setValue(Math.max(1, Math.min(4, w.width)));
            model.setSelectedItem(w.model);
            columnsOfModel.run();
            measure.setSelectedItem(w.measure);
            column.setSelectedItem(w.column);
            date.setSelectedItem(w.date);
            period.setSelectedItem(w.period);
            compare.setSelected(w.compare);
            format.setSelectedItem(w.format);
            by.setSelectedItem(w.by);
            kinds.run();
            chart.setSelectedItem(w.chart);
            months.setValue(Math.max(1, w.months));
            limit.setValue(Math.max(1, w.limit));
            columns.setText(String.join(", ", w.columns));
            order.setSelectedItem(w.order);
            link.setSelectedItem(w.link);
            query.setSelectedItem(w.query);
            labelColumn.setText(w.labelColumn);
            valueColumn.setText(w.valueColumn);
            List<String> fs = new ArrayList<>();
            w.where.forEach(f -> fs.add((f[0] + " " + f[1] + " " + f[2]).strip()));
            where.setText(String.join("; ", fs));
            roles.setText(String.join(", ", w.roles));
            loading[0] = false;
            kinds.run();
        };
        list.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && list.getSelectedIndex() != cur[0]) {
                save.run();
                load.run();
            }
        });
        model.addActionListener(e -> {
            if (!loading[0]) {
                columnsOfModel.run();
            }
        });
        for (JComboBox<String> c : List.of(type, measure, period, by, chart)) {
            c.addActionListener(e -> {
                if (!loading[0]) {
                    kinds.run();
                }
            });
        }

        JButton[] adds = {new JButton("Add a number"), new JButton("Add a chart"), new JButton("Add latest records"), new JButton("Add a saved query")};
        String[] kindsOf = {"stat", "chart", "list", "query"};
        for (int k = 0; k < adds.length; k++) {
            String t = kindsOf[k];
            adds[k].setEnabled(!t.equals("query") || !queries.isEmpty());
            adds[k].addActionListener(e -> {
                save.run();
                Widget w = new Widget(t, t.equals("stat") ? "New number" : t.equals("chart") ? "New chart" : t.equals("list") ? "Latest records" : "Query");
                w.model = models.isEmpty() ? "" : models.get(0);
                w.query = queries.isEmpty() ? "" : queries.get(0);
                lm.addElement(w);
                cur[0] = -1;
                list.setSelectedIndex(lm.size() - 1);
            });
        }
        JButton remove = new JButton("Remove");
        remove.addActionListener(e -> {
            int i = list.getSelectedIndex();
            if (i >= 0) {
                cur[0] = -1;
                lm.remove(i);
                list.setSelectedIndex(Math.min(i, lm.size() - 1));
            }
        });
        JButton up = new JButton("Up");
        JButton down = new JButton("Down");
        for (JButton b : List.of(up, down)) {
            int by1 = b == up ? -1 : 1;
            b.addActionListener(e -> {
                int i = list.getSelectedIndex();
                int to = i + by1;
                if (i < 0 || to < 0 || to >= lm.size()) {
                    return;
                }
                save.run();
                Widget w = lm.remove(i);
                lm.add(to, w);
                cur[0] = -1;
                list.setSelectedIndex(to);
            });
        }
        JButton suggest = new JButton("Suggest from the models");
        suggest.addActionListener(e -> {
            save.run();
            DashboardGenerator.suggest(data).forEach(lm::addElement);
        });

        JPanel form = EditTable.form();
        int y = 0;
        y = EditTable.row(form, y, "Kind:", EditTable.flow(type, new JLabel("Width:"), width, new JLabel("of 4 columns")));
        y = EditTable.row(form, y, "Title:", EditTable.flow(label));
        y = EditTable.row(form, y, "Model:", EditTable.flow(model));
        y = EditTable.row(form, y, "Measure:", EditTable.flow(measure, new JLabel("of"), column, new JLabel("Shown as"), format));
        y = EditTable.row(form, y, "Period:", EditTable.flow(period, new JLabel("by the date"), date));
        y = EditTable.row(form, y, "", EditTable.flow(compare));
        y = EditTable.row(form, y, "Chart:", EditTable.flow(chart, new JLabel("by"), by, new JLabel("for the last"), months, new JLabel("months / days")));
        y = EditTable.row(form, y, "Rows:", EditTable.flow(limit, new JLabel("at most")));
        y = EditTable.row(form, y, "Columns:", EditTable.flow(columns, new JLabel("(comma between)")));
        y = EditTable.row(form, y, "Newest by:", EditTable.flow(order));
        y = EditTable.row(form, y, "Saved query:", EditTable.flow(query, new JLabel("labels"), labelColumn, new JLabel("values"), valueColumn));
        y = EditTable.row(form, y, "Only rows with:", EditTable.flow(where, new JLabel("status = paid; total > 10; closed_at is empty")));
        y = EditTable.row(form, y, "Link (route):", EditTable.flow(link));
        EditTable.row(form, y, "Only for roles:", EditTable.flow(roles, new JLabel("(empty: everyone who opens the page)")));
        JPanel formWrap = new JPanel(new BorderLayout());
        formWrap.add(form, BorderLayout.NORTH);
        formWrap.setBorder(BorderFactory.createTitledBorder("The widget"));

        JPanel left = new JPanel(new BorderLayout(0, 4));
        left.add(new JScrollPane(list), BorderLayout.CENTER);
        JPanel leftButtons = new JPanel(new java.awt.GridLayout(0, 2, 4, 4));
        for (JComponent b : List.of(adds[0], adds[1], adds[2], adds[3], up, down, remove, suggest)) {
            leftButtons.add(b);
        }
        left.add(leftButtons, BorderLayout.SOUTH);
        left.setBorder(BorderFactory.createTitledBorder(fresh ? "Widgets (suggested from the models: change them)" : "Widgets"));
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, new JScrollPane(formWrap));
        split.setResizeWeight(0.42);

        JTextField title = new JTextField(current.title, 20);
        JTextField url = new JTextField(current.url, 16);
        JCheckBox auth = new JCheckBox("Only logged-in users", current.auth);
        JCheckBox menu = new JCheckBox("Put it first in the menu", hasMenu && current.menu);
        menu.setEnabled(hasMenu);
        JCheckBox tests = new JCheckBox("Feature test", current.tests);
        JPanel top = EditTable.form();
        int t = 0;
        t = EditTable.row(top, t, "Title:", EditTable.flow(title, new JLabel("  URL:"), url, auth, menu, tests));
        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.add(top, BorderLayout.NORTH);
        root.add(split, BorderLayout.CENTER);
        root.add(new JLabel("Each widget reads through its model: record ownership and the model's scopes apply to the numbers each user sees."),
                BorderLayout.SOUTH);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(1100, 640));
        if (!lm.isEmpty()) {
            list.setSelectedIndex(0);
        }

        while (true) {
            DialogDescriptor dd = new DialogDescriptor(root, "Dashboard Builder");
            if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
                return null;
            }
            save.run();
            DashboardGenerator.Spec s = new DashboardGenerator.Spec();
            s.title = title.getText().strip();
            s.url = url.getText().strip();
            s.auth = auth.isSelected();
            s.menu = menu.isSelected();
            s.tests = tests.isSelected();
            for (int i = 0; i < lm.size(); i++) {
                s.widgets.add(lm.get(i));
            }
            String p = problem.apply(s);
            if (p.isEmpty()) {
                return s;
            }
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(p, NotifyDescriptor.WARNING_MESSAGE));
        }
    }
}
