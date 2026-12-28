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
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.WindowConstants;
import javax.swing.table.AbstractTableModel;
import net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls;
import org.openide.windows.WindowManager;

/**
 * 0.14.0: "API functions": every function of the application that calls an API (made by JR Pilot or written by
 * hand), in a window that stays open beside the editor: its kind, what it calls, its routes and where it is.
 * Edit opens the function in the API code editor; Call runs a function made by JR Pilot against the API now.
 */
final class ApiFunctionsWindow {

    /** What the buttons do (LaravelTools). */
    interface Actions {
        void open(ApiCalls.Function f);

        void edit(ApiCalls.Function f);

        void call(ApiCalls.Function f);

        void add();

        /** Reads the functions again (not on the EDT); the window shows them. */
        List<ApiCalls.Function> refresh() throws Exception;
    }

    private static JDialog open;

    private ApiFunctionsWindow() {
    }

    /** Shows the window (EDT); one window at a time: shown again with the new rows. */
    static void show(String project, List<ApiCalls.Function> rows, Actions a) {
        if (open != null) {
            open.dispose();
        }
        JDialog d = new JDialog(WindowManager.getDefault().getMainWindow(), "API functions of " + project, false);
        open = d;
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        List<ApiCalls.Function> all = new ArrayList<>(rows);
        List<ApiCalls.Function> shown = new ArrayList<>(rows);
        AbstractTableModel model = new AbstractTableModel() {
            private final String[] cols = {"Function", "Kind", "Calls", "Routes", "File"};

            @Override
            public int getRowCount() {
                return shown.size();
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
            public Object getValueAt(int r, int c) {
                ApiCalls.Function f = shown.get(r);
                switch (c) {
                    case 0:
                        return f.label();
                    case 1:
                        return f.kindLabel();
                    case 2: {
                        List<String> l = new ArrayList<>();
                        for (ApiCalls.Call call : f.calls) {
                            l.add(call.label());
                        }
                        if (l.isEmpty() && !f.tag.isEmpty()) {
                            l.add(f.tag);
                        }
                        return String.join("  |  ", l);
                    }
                    case 3:
                        return String.join(", ", f.routes);
                    default:
                        return f.file + ":" + f.line;
                }
            }
        };
        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        table.setAutoCreateRowSorter(true);
        table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 6);
        int[] widths = {230, 150, 420, 220, 300};
        for (int k = 0; k < widths.length; k++) {
            table.getColumnModel().getColumn(k).setPreferredWidth(widths[k]);
        }
        JLabel count = new JLabel();
        JTextField filter = new JTextField(22);
        filter.setToolTipText("Show only the functions whose name, kind, calls, routes or file have this text");
        Runnable apply = () -> {
            String q = filter.getText().strip().toLowerCase(Locale.ROOT);
            shown.clear();
            for (ApiCalls.Function f : all) {
                String text = (f.label() + " " + f.kindLabel() + " " + f.tag + " " + f.file + " " + String.join(" ", f.routes) + " "
                        + f.calls.stream().map(ApiCalls.Call::label).reduce("", (x, y) -> x + " " + y)).toLowerCase(Locale.ROOT);
                if (q.isEmpty() || text.contains(q)) {
                    shown.add(f);
                }
            }
            model.fireTableDataChanged();
            long made = all.stream().filter(f -> f.kind.equals("jrpilot")).count();
            count.setText(shown.size() + " of " + all.size() + " functions (" + made + " made by JR Pilot)");
        };
        filter.getDocument().addDocumentListener(new ApiClientWizard.Changed(apply));
        apply.run();

        java.util.function.Supplier<ApiCalls.Function> selected = () -> {
            int r = table.getSelectedRow();
            return r < 0 ? null : shown.get(table.convertRowIndexToModel(r));
        };
        JButton edit = new JButton("Edit code...");
        edit.setToolTipText("Open the function in the API code editor (Update code writes it back; Undo in the window takes it back)");
        JButton openFile = new JButton("Open in the file");
        JButton call = new JButton("Call the API");
        call.setToolTipText("For a function made by JR Pilot: call its endpoint now (the sign-in comes from .env) and see the answer");
        JButton add = new JButton("Add an API function...");
        add.setToolTipText("Quick connect: call an endpoint and make its function in a new or an existing controller");
        JButton refresh = new JButton("Refresh");
        Runnable buttons = () -> {
            ApiCalls.Function f = selected.get();
            edit.setEnabled(f != null);
            openFile.setEnabled(f != null);
            call.setEnabled(f != null && f.kind.equals("jrpilot") && !f.saves());
        };
        table.getSelectionModel().addListSelectionListener(ev -> buttons.run());
        buttons.run();
        edit.addActionListener(ev -> {
            ApiCalls.Function f = selected.get();
            if (f != null) {
                a.edit(f);
            }
        });
        openFile.addActionListener(ev -> {
            ApiCalls.Function f = selected.get();
            if (f != null) {
                a.open(f);
            }
        });
        call.addActionListener(ev -> {
            ApiCalls.Function f = selected.get();
            if (f != null) {
                a.call(f);
            }
        });
        add.addActionListener(ev -> a.add());
        refresh.addActionListener(ev -> {
            refresh.setEnabled(false);
            new javax.swing.SwingWorker<List<ApiCalls.Function>, Void>() {
                @Override
                protected List<ApiCalls.Function> doInBackground() throws Exception {
                    return a.refresh();
                }

                @Override
                protected void done() {
                    refresh.setEnabled(true);
                    try {
                        all.clear();
                        all.addAll(get());
                        apply.run();
                    } catch (Exception ex) {
                        count.setText("Could not read the functions: " + ex.getMessage());
                    }
                }
            }.execute();
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    ApiCalls.Function f = selected.get();
                    if (f != null) {
                        a.edit(f);
                    }
                }
            }
        });

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        top.add(new JLabel("Filter:"));
        top.add(filter);
        top.add(count);
        JPanel bottom = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        bottom.add(edit);
        bottom.add(openFile);
        bottom.add(call);
        bottom.add(add);
        bottom.add(refresh);
        JPanel root = new JPanel(new BorderLayout(0, 4));
        root.add(top, BorderLayout.NORTH);
        root.add(new JScrollPane(table), BorderLayout.CENTER);
        root.add(bottom, BorderLayout.SOUTH);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        if (all.isEmpty()) {
            root.add(new JLabel("<html>No function of app/ calls an API yet. <b>Add an API function...</b> makes one from a real call.</html>"),
                    BorderLayout.NORTH);
        }
        d.setContentPane(root);
        d.setSize(new Dimension(1320, 520));
        d.setLocationRelativeTo(d.getOwner());
        d.setVisible(true);
    }
}
