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
import javax.swing.BorderFactory;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import net.microrepair.jrnetbeanspilot.laravel.expert.AuditGenerator;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/** 0.17.0: Audit trail &amp; ownership: per model, audit its changes and/or keep its records per user. */
final class AuditDialog {

    private AuditDialog() {
    }

    /** Shows the dialog (EDT); the choices are set on {@code g}. False when cancelled. */
    static boolean show(AuditGenerator g, boolean accessThere) {
        if (g.models.isEmpty()) {
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message("The project has no models yet (app/Models), besides User.",
                    NotifyDescriptor.WARNING_MESSAGE));
            return false;
        }
        String[] cols = {"Model", "Table", "Audit its changes", "Each user sees only their own", "Owner column"};
        AbstractTableModel tm = new AbstractTableModel() {
            @Override
            public int getRowCount() {
                return g.models.size();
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
            public Class<?> getColumnClass(int c) {
                return c == 2 || c == 3 ? Boolean.class : String.class;
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                return c == 2 || c == 3 || c == 4 && g.models.get(r).own;
            }

            @Override
            public Object getValueAt(int r, int c) {
                AuditGenerator.Choice m = g.models.get(r);
                switch (c) {
                    case 0: return m.model;
                    case 1: return m.table;
                    case 2: return m.audit;
                    case 3: return m.own;
                    default: return m.ownerColumn;
                }
            }

            @Override
            public void setValueAt(Object v, int r, int c) {
                AuditGenerator.Choice m = g.models.get(r);
                if (c == 2) {
                    m.audit = (Boolean) v;
                } else if (c == 3) {
                    m.own = (Boolean) v;
                } else if (c == 4) {
                    m.ownerColumn = String.valueOf(v == null ? "" : v).strip();
                }
                fireTableRowsUpdated(r, r);
            }
        };
        JTable table = new JTable(tm);
        table.setRowHeight(table.getFontMetrics(table.getFont()).getHeight() + 6);
        int[] w = {180, 180, 120, 200, 140};
        for (int k = 0; k < w.length; k++) {
            table.getColumnModel().getColumn(k).setPreferredWidth(w[k]);
        }
        JCheckBox viewer = new JCheckBox("The Audit trail page (/audit, with filters)", g.viewer);
        JCheckBox tests = new JCheckBox("Feature tests", g.tests);
        JPanel south = new JPanel(new BorderLayout());
        south.add(flow(viewer, tests), BorderLayout.NORTH);
        south.add(flow(new JLabel("<html>Audit: every add, change and delete is kept with who did it, the old and the new values. "
                + "Own records: a new record gets the logged-in user; others' records are not found.<br>"
                + (accessThere ? "The super role and the \"see all\" roles of Routes &amp; Access see every record and open the Audit trail."
                : "Without Routes &amp; Access nobody sees all records, and the Audit trail opens only on a local machine.") + "</html>")),
                BorderLayout.SOUTH);
        JPanel root = new JPanel(new BorderLayout(0, 6));
        JScrollPane sp = new JScrollPane(table);
        sp.setBorder(BorderFactory.createTitledBorder("Models"));
        root.add(sp, BorderLayout.CENTER);
        root.add(south, BorderLayout.SOUTH);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(900, 520));
        while (true) {
            DialogDescriptor dd = new DialogDescriptor(root, "Audit Trail & Record Ownership");
            if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
                return false;
            }
            if (table.isEditing()) {
                table.getCellEditor().stopCellEditing();
            }
            g.viewer = viewer.isSelected();
            g.tests = tests.isSelected();
            String problem = g.problem();
            if (problem.isEmpty()) {
                return true;
            }
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(problem, NotifyDescriptor.WARNING_MESSAGE));
        }
    }

    private static JPanel flow(JComponent... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        for (JComponent x : cs) {
            p.add(x);
        }
        return p;
    }
}
