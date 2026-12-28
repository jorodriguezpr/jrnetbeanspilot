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
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.table.AbstractTableModel;
import net.microrepair.jrnetbeanspilot.laravel.expert.AccessConfig;
import net.microrepair.jrnetbeanspilot.laravel.rad.AppMap;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/**
 * 0.17.0: Routes &amp; Access: the roles (key and name), then a matrix of pages x roles: a page whose "Limit" is on
 * opens only for the checked roles (and the super role); the others follow what a page without a rule does.
 */
final class AccessDialog {

    /** What was chosen. */
    static final class Result {
        final AccessConfig config;
        final boolean usersPage;
        final boolean tests;

        Result(AccessConfig config, boolean usersPage, boolean tests) {
            this.config = config;
            this.usersPage = usersPage;
            this.tests = tests;
        }
    }

    private static final class Row {
        String pattern;
        final String url;
        boolean limited;
        final Set<String> roles = new LinkedHashSet<>();

        Row(String pattern, String url) {
            this.pattern = pattern;
            this.url = url;
        }
    }

    private static final String[] POLICIES = {"allow: everyone", "auth: logged-in users", "deny: the super role only"};

    private AccessDialog() {
    }

    /** Shows the dialog (EDT). {@code ownRoles}: "spatie" / "jrRoles" when the users have their own roles, else "". */
    static Result show(AccessConfig current, List<AppMap.Page> pages, String ownRoles) {
        AccessConfig c = current.copy();
        List<String[]> roles = new ArrayList<>();
        c.roles.forEach((k, v) -> roles.add(new String[] {k, v}));
        List<Row> rows = new ArrayList<>();
        for (AppMap.Page pg : pages) {
            Row r = new Row(pg.pattern, pg.url);
            List<String> rule = c.pages.get(pg.pattern);
            if (rule != null) {
                r.limited = true;
                r.roles.addAll(rule);
            }
            rows.add(r);
        }

        JComboBox<String> superRole = new JComboBox<>();
        JComboBox<String> defaultRole = new JComboBox<>();
        AbstractTableModel[] matrix = {null};
        AbstractTableModel roleModel = new AbstractTableModel() {
            @Override
            public int getRowCount() {
                return roles.size();
            }

            @Override
            public int getColumnCount() {
                return 2;
            }

            @Override
            public String getColumnName(int col) {
                return col == 0 ? "Role (key)" : "Name shown";
            }

            @Override
            public boolean isCellEditable(int r, int col) {
                return true;
            }

            @Override
            public Object getValueAt(int r, int col) {
                return roles.get(r)[col];
            }

            @Override
            public void setValueAt(Object v, int r, int col) {
                String old = roles.get(r)[0];
                String s = String.valueOf(v == null ? "" : v).strip();
                roles.get(r)[col] = col == 0 ? s.toLowerCase(java.util.Locale.ROOT).replaceAll("\\s+", "-") : s;
                if (col == 0 && !old.equals(roles.get(r)[0])) {
                    for (Row row : rows) {
                        if (row.roles.remove(old)) {
                            row.roles.add(roles.get(r)[0]);
                        }
                    }
                    refill(roles, superRole, defaultRole);
                    matrix[0].fireTableStructureChanged();
                }
            }
        };
        refill(roles, superRole, defaultRole);
        superRole.setSelectedItem(c.superRole);
        defaultRole.setSelectedItem(c.defaultRole.isEmpty() ? "(none)" : c.defaultRole);
        matrix[0] = new AbstractTableModel() {
            List<String> keys() {
                List<String> k = new ArrayList<>();
                k.add("guest");
                for (String[] r : roles) {
                    k.add(r[0]);
                }
                return k;
            }

            @Override
            public int getRowCount() {
                return rows.size();
            }

            @Override
            public int getColumnCount() {
                return 3 + keys().size();
            }

            @Override
            public String getColumnName(int col) {
                if (col == 0) {
                    return "Limit";
                }
                if (col == 1) {
                    return "Page (route name, pattern or /URL)";
                }
                if (col == 2) {
                    return "Opens";
                }
                String k = keys().get(col - 3);
                return k.equals(String.valueOf(superRole.getSelectedItem())) ? k + " (all)" : k;
            }

            @Override
            public Class<?> getColumnClass(int col) {
                return col == 1 || col == 2 ? String.class : Boolean.class;
            }

            @Override
            public boolean isCellEditable(int r, int col) {
                if (col == 2) {
                    return false;
                }
                if (col == 1) {
                    return rows.get(r).url.isEmpty();
                }
                return col == 0 || rows.get(r).limited && !keys().get(col - 3).equals(String.valueOf(superRole.getSelectedItem()));
            }

            @Override
            public Object getValueAt(int r, int col) {
                Row row = rows.get(r);
                if (col == 0) {
                    return row.limited;
                }
                if (col == 1) {
                    return row.pattern;
                }
                if (col == 2) {
                    return row.url;
                }
                String k = keys().get(col - 3);
                if (k.equals(String.valueOf(superRole.getSelectedItem()))) {
                    return true;
                }
                return row.limited ? row.roles.contains(k) : !row.limited && opensWithoutRule(k, policyOf(c));
            }

            @Override
            public void setValueAt(Object v, int r, int col) {
                Row row = rows.get(r);
                if (col == 0) {
                    row.limited = (Boolean) v;
                } else if (col == 1) {
                    row.pattern = String.valueOf(v == null ? "" : v).strip();
                } else {
                    String k = keys().get(col - 3);
                    if ((Boolean) v) {
                        row.roles.add(k);
                    } else {
                        row.roles.remove(k);
                    }
                }
                fireTableRowsUpdated(r, r);
            }
        };
        superRole.addActionListener(e -> matrix[0].fireTableStructureChanged());

        JTable roleTable = new JTable(roleModel);
        roleTable.setRowHeight(roleTable.getFontMetrics(roleTable.getFont()).getHeight() + 6);
        JButton addRole = new JButton("Add role");
        JButton removeRole = new JButton("Remove role");
        addRole.addActionListener(e -> {
            String key = "role" + (roles.size() + 1);
            roles.add(new String[] {key, "Role " + (roles.size() + 1)});
            roleModel.fireTableDataChanged();
            refill(roles, superRole, defaultRole);
            matrix[0].fireTableStructureChanged();
        });
        removeRole.addActionListener(e -> {
            int r = roleTable.getSelectedRow();
            if (r < 0) {
                return;
            }
            String key = roles.remove(r)[0];
            for (Row row : rows) {
                row.roles.remove(key);
            }
            roleModel.fireTableDataChanged();
            refill(roles, superRole, defaultRole);
            matrix[0].fireTableStructureChanged();
        });
        JComboBox<String> policy = new JComboBox<>(POLICIES);
        policy.setSelectedIndex(c.policy.equals("auth") ? 1 : c.policy.equals("deny") ? 2 : 0);
        policy.addActionListener(e -> {
            c.policy = String.valueOf(policy.getSelectedItem()).replaceAll(":.*", "");
            matrix[0].fireTableDataChanged();
        });
        JTextField seeAll = new JTextField(String.join(", ", c.seeAll), 18);
        JTextField column = new JTextField(c.column, 8);
        JCheckBox everywhere = new JCheckBox("Check every web page", c.everywhere);
        JCheckBox usersPage = new JCheckBox("A Users & roles page (/access/users) and php artisan jraccess:role", ownRoles.isEmpty());
        usersPage.setEnabled(ownRoles.isEmpty());
        JCheckBox tests = new JCheckBox("Feature tests", true);

        JTable table = new JTable(matrix[0]);
        table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 6);
        table.setAutoCreateColumnsFromModel(true);
        Runnable widths = () -> {
            if (table.getColumnModel().getColumnCount() >= 3) {
                table.getColumnModel().getColumn(0).setPreferredWidth(45);
                table.getColumnModel().getColumn(1).setPreferredWidth(220);
                table.getColumnModel().getColumn(2).setPreferredWidth(200);
                for (int k = 3; k < table.getColumnModel().getColumnCount(); k++) {
                    table.getColumnModel().getColumn(k).setPreferredWidth(70);
                }
            }
        };
        matrix[0].addTableModelListener(e -> {
            if (e.getFirstRow() == javax.swing.event.TableModelEvent.HEADER_ROW) {
                javax.swing.SwingUtilities.invokeLater(widths);
            }
        });
        widths.run();
        JButton addRule = new JButton("Add a rule");
        addRule.addActionListener(e -> {
            Row r = new Row("", "");
            r.limited = true;
            rows.add(r);
            matrix[0].fireTableDataChanged();
            table.editCellAt(rows.size() - 1, 1);
        });
        JButton removeRule = new JButton("Remove the rule");
        removeRule.addActionListener(e -> {
            int r = table.getSelectedRow();
            if (r >= 0 && rows.get(r).url.isEmpty()) {
                rows.remove(r);
                matrix[0].fireTableDataChanged();
            } else if (r >= 0) {
                rows.get(r).limited = false;
                matrix[0].fireTableRowsUpdated(r, r);
            }
        });

        JPanel rolePanel = new JPanel(new BorderLayout(4, 4));
        JScrollPane rsp = new JScrollPane(roleTable);
        rsp.setPreferredSize(new Dimension(330, 120));
        rolePanel.add(rsp, BorderLayout.CENTER);
        rolePanel.add(flow(addRole, removeRole), BorderLayout.SOUTH);
        rolePanel.setBorder(BorderFactory.createTitledBorder("Roles"));
        JPanel settings = new JPanel(new GridBagLayout());
        int y = 0;
        y = row(settings, y, "Super role (opens every page):", flow(superRole));
        y = row(settings, y, "Role of a user without one:", flow(defaultRole));
        y = row(settings, y, "A page without a rule:", flow(policy));
        y = row(settings, y, "Roles that see all records:", flow(seeAll, new JLabel("(models kept per user)")));
        y = row(settings, y, "Users' role column:", flow(column, everywhere));
        y = row(settings, y, "", flow(usersPage));
        row(settings, y, "", flow(tests));
        if (!ownRoles.isEmpty()) {
            row(settings, y + 1, "", flow(new JLabel(ownRoles.equals("spatie") ? "Roles come from spatie/laravel-permission: use its role names as keys."
                    : "Roles come from User::jrRoles().")));
        }
        settings.setBorder(BorderFactory.createTitledBorder("Settings"));
        JPanel top = new JPanel(new BorderLayout(6, 0));
        top.add(rolePanel, BorderLayout.WEST);
        top.add(settings, BorderLayout.CENTER);
        JPanel mid = new JPanel(new BorderLayout(0, 4));
        mid.add(new JScrollPane(table), BorderLayout.CENTER);
        mid.add(flow(addRule, removeRule, new JLabel("Limit on: only the checked roles open the page. Limit off: it follows \"A page "
                + "without a rule\". guest = not logged in.")), BorderLayout.SOUTH);
        mid.setBorder(BorderFactory.createTitledBorder("Who opens each page"));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, top, mid);
        split.setResizeWeight(0.3);
        JPanel root = new JPanel(new BorderLayout());
        root.add(split, BorderLayout.CENTER);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(1080, 700));

        while (true) {
            DialogDescriptor dd = new DialogDescriptor(root, "Routes & Access (Roles x Pages)");
            if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
                return null;
            }
            for (JTable t : List.of(table, roleTable)) {
                if (t.isEditing()) {
                    t.getCellEditor().stopCellEditing();
                }
            }
            AccessConfig out = new AccessConfig();
            for (String[] r : roles) {
                out.roles.put(r[0], r[1].isEmpty() ? r[0] : r[1]);
            }
            out.superRole = superRole.getSelectedItem() == null || "(none)".equals(superRole.getSelectedItem()) ? ""
                    : String.valueOf(superRole.getSelectedItem());
            out.defaultRole = defaultRole.getSelectedItem() == null || "(none)".equals(defaultRole.getSelectedItem()) ? ""
                    : String.valueOf(defaultRole.getSelectedItem());
            out.policy = policyOf(c);
            out.column = column.getText().strip();
            out.everywhere = everywhere.isSelected();
            out.open.clear();
            out.open.addAll(c.open);
            for (String x : seeAll.getText().split("[,\\s]+")) {
                if (!x.isBlank()) {
                    out.seeAll.add(x.strip());
                }
            }
            String problem = roles.size() != out.roles.size() ? "Two roles have the same key." : "";
            for (Row r : rows) {
                if (r.limited) {
                    if (r.pattern.isBlank()) {
                        problem = "A rule needs its page: a route name (orders.index), a pattern (orders.*) or a URL (/reports/*).";
                    }
                    List<String> rs = new ArrayList<>();
                    for (String k : r.roles) {
                        if (!k.equals(out.superRole) && (k.equals("guest") || out.roles.containsKey(k))) {
                            rs.add(k);
                        }
                    }
                    out.pages.put(r.pattern, rs);
                }
            }
            for (String x : out.seeAll) {
                if (!out.roles.containsKey(x)) {
                    problem = "\"" + x + "\" (roles that see all records) is not one of the roles.";
                }
            }
            if (problem.isEmpty()) {
                problem = out.problem();
            }
            if (problem.isEmpty()) {
                return new Result(out, usersPage.isSelected() && ownRoles.isEmpty(), tests.isSelected());
            }
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(problem, NotifyDescriptor.WARNING_MESSAGE));
        }
    }

    private static String policyOf(AccessConfig c) {
        return c.policy;
    }

    /** Without a rule, does the role open the page? */
    private static boolean opensWithoutRule(String role, String policy) {
        return policy.equals("allow") || policy.equals("auth") && !role.equals("guest");
    }

    private static void refill(List<String[]> roles, JComboBox<String> superRole, JComboBox<String> defaultRole) {
        Object s = superRole.getSelectedItem();
        Object d = defaultRole.getSelectedItem();
        superRole.removeAllItems();
        defaultRole.removeAllItems();
        superRole.addItem("(none)");
        defaultRole.addItem("(none)");
        for (String[] r : roles) {
            superRole.addItem(r[0]);
            defaultRole.addItem(r[0]);
        }
        if (s != null) {
            superRole.setSelectedItem(s);
        }
        if (d != null) {
            defaultRole.setSelectedItem(d);
        }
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
