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

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Function;
import javax.swing.ButtonGroup;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import net.microrepair.jrnetbeanspilot.laravel.rad.GridAction;
import net.microrepair.jrnetbeanspilot.laravel.rad.RouteMap;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/**
 * 0.12.0: "Add an Action Button to a Data Grid": which grid, the button's text, what it does (an action on the
 * server, a download, or an existing page), who may use it, and the names it gets (prefilled in the style of the
 * grid's code, all editable).
 */
final class GridActionDialog {

    /** The grid chosen and the plan for it. */
    static final class Choice {
        final GridAction.Grid grid;
        final GridAction.Plan plan;

        Choice(GridAction.Grid grid, GridAction.Plan plan) {
            this.grid = grid;
            this.plan = plan;
        }
    }

    private static final String[] COLORS = {"(like the other buttons)", "primary", "secondary", "success", "danger", "warning",
        "info", "dark", "light", "outline-primary", "outline-danger"};
    private static final String[] SERVER = {"Set a column to a value", "Delete the record",
        "Only find the record (I write what it does)"};

    private GridActionDialog() {
    }

    /**
     * Shows the dialog on the event thread. {@code columnsOf}: the database columns of a grid's table (may be empty).
     * Returns null when cancelled.
     */
    static Choice show(GridAction ga, List<GridAction.Grid> grids, Function<GridAction.Grid, List<String>> columnsOf) {
        JComboBox<String> gridBox = new JComboBox<>();
        for (GridAction.Grid g : grids) {
            gridBox.addItem(g.title() + (g.problem.isEmpty() ? "" : "  (cannot be used)"));
        }
        JLabel problem = new JLabel();
        JLabel template = new JLabel();
        JTextField label = new JTextField(22);
        JRadioButton server = new JRadioButton("Run an action on the server", true);
        JRadioButton download = new JRadioButton("Download a file");
        JRadioButton page = new JRadioButton("Open a page of the application");
        ButtonGroup kinds = new ButtonGroup();
        kinds.add(server);
        kinds.add(download);
        kinds.add(page);
        JComboBox<String> serverAction = new JComboBox<>(SERVER);
        JComboBox<String> column = new JComboBox<>();
        column.setEditable(true);
        JTextField value = new JTextField(16);
        JComboBox<String> fileColumn = new JComboBox<>();
        fileColumn.setEditable(true);
        JComboBox<String> pageRoute = new JComboBox<>();
        List<RouteMap.Route> pages = ga.pages();
        for (RouteMap.Route r : pages) {
            pageRoute.addItem(r.label() + "  →  " + r.action());
        }
        List<String> known = ga.knownRoles();
        JList<String> roles = new JList<>(known.toArray(new String[0]));
        roles.setSelectionMode(ListSelectionModel.MULTIPLE_INTERVAL_SELECTION);
        roles.setVisibleRowCount(Math.min(5, Math.max(2, known.size())));
        JTextField otherRoles = new JTextField(16);
        JCheckBox confirm = new JCheckBox("Ask \"Are you sure?\" before it runs", true);
        JTextField icon = new JTextField(12);
        JComboBox<String> color = new JComboBox<>(COLORS);
        JTextField method = new JTextField(22);
        JTextField uri = new JTextField(28);
        JTextField routeName = new JTextField(22);
        JTextField cssClass = new JTextField(18);
        Set<JTextField> edited = new LinkedHashSet<>();
        boolean[] filling = {false};
        for (JTextField f : new JTextField[] {method, uri, routeName, cssClass}) {
            f.getDocument().addDocumentListener(new Changed(() -> {
                if (!filling[0]) {
                    edited.add(f);
                }
            }));
        }
        Runnable suggest = () -> {
            GridAction.Grid g = grids.get(Math.max(0, gridBox.getSelectedIndex()));
            if (!g.problem.isEmpty()) {
                return;
            }
            String l = label.getText().strip().isEmpty() ? "Action" : label.getText().strip();
            filling[0] = true;
            String m = ga.suggestMethod(g, l);
            if (!edited.contains(method)) {
                method.setText(m);
            }
            if (!edited.contains(uri)) {
                uri.setText(ga.suggestUri(g, l));
            }
            if (!edited.contains(routeName)) {
                routeName.setText(ga.suggestRouteName(g, uri.getText().strip(), l));
            }
            if (!edited.contains(cssClass)) {
                cssClass.setText(GridAction.suggestClass(g, l));
            }
            filling[0] = false;
        };
        Runnable gridChanged = () -> {
            GridAction.Grid g = grids.get(Math.max(0, gridBox.getSelectedIndex()));
            problem.setText(g.problem.isEmpty() ? "" : "<html><font color='#d32f2f'>" + RadResultsWindow.esc(g.problem) + "</font></html>");
            template.setText(g.problem.isEmpty() ? "<html><small>The new button is a copy of <code>" + RadResultsWindow.esc(
                    g.templateHtml.length() > 110 ? g.templateHtml.substring(0, 110) + "..." : g.templateHtml) + "</code> in "
                    + RadResultsWindow.esc(g.controllerFile) + "</small></html>" : "");
            List<String> cols = new ArrayList<>(columnsOf.apply(g));
            for (String c : g.columns) {
                if (!cols.contains(c) && !c.equals(g.actionColumn)) {
                    cols.add(c);
                }
            }
            column.removeAllItems();
            fileColumn.removeAllItems();
            for (String c : cols) {
                column.addItem(c);
                fileColumn.addItem(c);
            }
            for (String c : cols) {
                if (c.toLowerCase().contains("status") || c.toLowerCase().contains("estado")) {
                    column.setSelectedItem(c);
                    break;
                }
            }
            for (String c : cols) {
                String lc = c.toLowerCase();
                if (lc.contains("path") || lc.contains("file") || lc.contains("archivo") || lc.contains("document")) {
                    fileColumn.setSelectedItem(c);
                    break;
                }
            }
            // without a table and a key column the new method cannot find the record: it gets the button's value only
            boolean record = g.problem.isEmpty() && g.findsRecord();
            if (!record) {
                serverAction.setSelectedIndex(2);
                if (download.isSelected()) {
                    server.setSelected(true);
                }
            }
            serverAction.setEnabled(record);
            download.setEnabled(record);
            edited.clear();
            suggest.run();
        };
        gridBox.addActionListener(e -> gridChanged.run());
        label.getDocument().addDocumentListener(new Changed(suggest));
        JPanel serverBox = row(new JLabel("Does:"), serverAction, new JLabel("column:"), column, new JLabel("value:"), value);
        JPanel downloadBox = row(new JLabel("Column with the file's path (on the default disk):"), fileColumn);
        JPanel pageBox = row(new JLabel("Page:"), pageRoute);
        Runnable kindChanged = () -> {
            serverBox.setVisible(server.isSelected());
            downloadBox.setVisible(download.isSelected());
            pageBox.setVisible(page.isSelected());
            confirm.setEnabled(server.isSelected());
            boolean set = serverAction.getSelectedIndex() == 0;
            column.setEnabled(set);
            value.setEnabled(set);
            for (JTextField f : new JTextField[] {method, uri, routeName}) {
                f.setEnabled(!page.isSelected());
            }
            if (serverBox.getTopLevelAncestor() != null) {
                serverBox.getTopLevelAncestor().validate();
            }
        };
        server.addActionListener(e -> kindChanged.run());
        download.addActionListener(e -> kindChanged.run());
        page.addActionListener(e -> kindChanged.run());
        serverAction.addActionListener(e -> kindChanged.run());

        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(4, 6, 4, 6);
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        int y = 0;
        y = add(p, c, y, "Grid:", gridBox);
        y = add(p, c, y, "", problem);
        y = add(p, c, y, "Button text:", label);
        y = add(p, c, y, "What it does:", row(server, download, page));
        y = add(p, c, y, "", serverBox);
        y = add(p, c, y, "", downloadBox);
        y = add(p, c, y, "", pageBox);
        y = add(p, c, y, "Only for the roles:", row(new JScrollPane(roles), new JLabel("others (comma separated):"), otherRoles));
        y = add(p, c, y, "", new JLabel("<html><small>No role chosen: every user who sees the grid gets the button. With roles, "
                + "the button and the server check them both.</small></html>"));
        y = add(p, c, y, "", confirm);
        y = add(p, c, y, "Look:", row(new JLabel("icon class (optional, e.g. fa-check):"), icon, new JLabel("color:"), color));
        y = add(p, c, y, "Method:", method);
        y = add(p, c, y, "URL:", uri);
        y = add(p, c, y, "Route name:", row(routeName, new JLabel("(empty = no name)")));
        y = add(p, c, y, "CSS class:", row(cssClass, new JLabel("(the script finds the button by it)")));
        y = add(p, c, y, "", template);
        add(p, c, y, "", new JLabel("<html><small>No AI is needed. The controller, the routes file and the page's script are shown "
                + "as changes for you to accept; Undo takes them all back.</small></html>"));
        gridChanged.run();
        kindChanged.run();
        while (true) {
            DialogDescriptor dd = new DialogDescriptor(p, "Add an Action Button to a Data Grid");
            if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
                return null;
            }
            GridAction.Grid g = grids.get(Math.max(0, gridBox.getSelectedIndex()));
            GridAction.Plan plan = new GridAction.Plan();
            plan.kind = server.isSelected() ? "server" : download.isSelected() ? "download" : "page";
            plan.label = label.getText().strip();
            plan.serverAction = serverAction.getSelectedIndex() == 0 ? "set" : serverAction.getSelectedIndex() == 1 ? "delete" : "custom";
            plan.setColumn = text(column);
            plan.setValue = value.getText();
            plan.fileColumn = text(fileColumn);
            plan.page = page.isSelected() && pageRoute.getSelectedIndex() >= 0 ? pages.get(pageRoute.getSelectedIndex()) : null;
            plan.roles.addAll(roles.getSelectedValuesList());
            for (String r : otherRoles.getText().split(",")) {
                if (!r.isBlank() && !plan.roles.contains(r.strip())) {
                    plan.roles.add(r.strip());
                }
            }
            plan.confirm = confirm.isSelected();
            plan.icon = icon.getText().strip();
            plan.color = color.getSelectedIndex() <= 0 ? "" : String.valueOf(color.getSelectedItem());
            plan.method = method.getText().strip();
            plan.uri = uri.getText().strip().replaceAll("^/+", "");
            plan.routeName = routeName.getText().strip();
            plan.cssClass = cssClass.getText().strip();
            String wrong = !g.problem.isEmpty() ? g.problem
                    : plan.label.isEmpty() ? "Write the button's text."
                    : !plan.cssClass.matches("[A-Za-z_][\\w-]*") ? "The CSS class must be one word (letters, digits, - and _)."
                    : plan.kind.equals("page") && plan.page == null ? "Choose the page to open."
                    : !plan.kind.equals("page") && !plan.method.matches("[A-Za-z_]\\w*") ? "The method name must be a PHP name."
                    : !plan.kind.equals("page") && !plan.uri.matches("[\\w./{}-]+") ? "The URL may hold letters, digits, - _ . and /."
                    : plan.kind.equals("server") && plan.serverAction.equals("set") && !plan.setColumn.matches("[\\w.]+")
                    ? "Choose the column to set." : plan.kind.equals("download") && !plan.fileColumn.matches("[\\w.]+")
                    ? "Choose the column with the file's path." : "";
            if (wrong.isEmpty()) {
                return new Choice(g, plan);
            }
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(wrong, NotifyDescriptor.WARNING_MESSAGE));
        }
    }

    private static String text(JComboBox<String> box) {
        Object o = box.isEditable() ? box.getEditor().getItem() : box.getSelectedItem();
        return o == null ? "" : String.valueOf(o).strip();
    }

    private static int add(JPanel p, GridBagConstraints c, int y, String label, JComponent comp) {
        c.gridy = y;
        c.gridx = 0;
        c.gridwidth = 1;
        c.weightx = 0;
        p.add(new JLabel(label), c);
        c.gridx = 1;
        c.weightx = 1;
        p.add(comp, c);
        return y + 1;
    }

    private static JPanel row(JComponent... parts) {
        JPanel r = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 6, 0));
        for (JComponent part : parts) {
            r.add(part);
        }
        return r;
    }

    /** A document listener that runs the same thing for every change. */
    private static final class Changed implements DocumentListener {
        private final Runnable r;

        Changed(Runnable r) {
            this.r = r;
        }

        @Override
        public void insertUpdate(DocumentEvent e) {
            r.run();
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            r.run();
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
            r.run();
        }
    }
}
