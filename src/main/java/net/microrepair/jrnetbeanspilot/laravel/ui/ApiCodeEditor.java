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
import java.awt.Font;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JEditorPane;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.SwingWorker;
import javax.swing.WindowConstants;
import javax.swing.text.EditorKit;
import javax.swing.text.JTextComponent;
import org.openide.text.CloneableEditorSupport;
import org.openide.windows.WindowManager;

/**
 * 0.14.0: the API code editor: one function of a controller (or a service) in the IDE's PHP editor, with its colors.
 * Check runs php -l on it; Update code puts it back in the file (only that function; the change has Undo in the
 * Laravel Tools window); the editor stays open to keep working on it.
 */
final class ApiCodeEditor {

    /** What the buttons do. */
    interface Actions {
        /** Writes the function into the file; returns a problem, or "" when it was written (not on the EDT). */
        String update(String function);

        /** php -l of the function; "" when fine, else the message (not on the EDT). */
        String check(String function);

        void openFile();
    }

    /** The first line the PHP editor needs to color the code; it is not part of the function. */
    static final String PHP_LINE = "<?php // the function (this line is not saved)\n";

    private ApiCodeEditor() {
    }

    /** Shows the editor (EDT). */
    static void show(String title, String where, String function, Actions a) {
        JDialog d = new JDialog(WindowManager.getDefault().getMainWindow(), title, false);
        d.setDefaultCloseOperation(WindowConstants.DISPOSE_ON_CLOSE);
        JTextComponent editor = editor();
        editor.setText(PHP_LINE + function);
        editor.setCaretPosition(Math.min(editor.getDocument().getLength(), PHP_LINE.length()));
        JLabel status = new JLabel("<html>" + RadResultsWindow.esc(where) + "</html>");
        JButton check = new JButton("Check (php -l)");
        JButton update = new JButton("Update code");
        update.setToolTipText("Write this function back into the file (only this function changes)");
        JButton openFile = new JButton("Open in the file");
        JButton close = new JButton("Close");
        check.addActionListener(ev -> run(check, status, () -> {
            String p = a.check(strip(editor.getText()));
            return p.isEmpty() ? ok("No syntax errors.") : bad(p);
        }));
        update.addActionListener(ev -> run(update, status, () -> {
            String p = a.update(strip(editor.getText()));
            return p.isEmpty() ? ok("Written to " + where + " (Undo is in the Laravel Tools window).") : bad(p);
        }));
        openFile.addActionListener(ev -> a.openFile());
        close.addActionListener(ev -> d.dispose());
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 2));
        buttons.add(check);
        buttons.add(openFile);
        buttons.add(update);
        buttons.add(close);
        JPanel south = new JPanel(new BorderLayout());
        south.add(status, BorderLayout.CENTER);
        south.add(buttons, BorderLayout.EAST);
        JPanel root = new JPanel(new BorderLayout(0, 4));
        root.add(new JScrollPane(editor), BorderLayout.CENTER);
        root.add(south, BorderLayout.SOUTH);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        d.setContentPane(root);
        d.setSize(new Dimension(980, 640));
        d.setLocationRelativeTo(d.getOwner());
        d.setVisible(true);
        editor.requestFocusInWindow();
    }

    /** The function without the first line the editor needs. */
    static String strip(String text) {
        String t = text.replace("\r\n", "\n");
        if (t.startsWith("<?php")) {
            int nl = t.indexOf('\n');
            t = nl < 0 ? "" : t.substring(nl + 1);
        }
        return t;
    }

    private static String ok(String s) {
        return "<html><font color='#2E7D32'>" + RadResultsWindow.esc(s) + "</font></html>";
    }

    private static String bad(String s) {
        return "<html><font color='#D32F2F'>" + RadResultsWindow.esc(s) + "</font></html>";
    }

    private static void run(JButton b, JLabel status, java.util.concurrent.Callable<String> work) {
        b.setEnabled(false);
        status.setText("Working ...");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() throws Exception {
                return work.call();
            }

            @Override
            protected void done() {
                b.setEnabled(true);
                try {
                    status.setText(get());
                } catch (Exception ex) {
                    Throwable c = ex.getCause() == null ? ex : ex.getCause();
                    status.setText(bad(String.valueOf(c.getMessage())));
                }
            }
        }.execute();
    }

    /** The IDE's PHP editor; a plain monospaced editor when PHP support is not installed. */
    private static JTextComponent editor() {
        JEditorPane pane = new JEditorPane();
        try {
            EditorKit kit = CloneableEditorSupport.getEditorKit("text/x-php5");
            if (kit != null && !kit.getClass().getName().equals("javax.swing.text.DefaultEditorKit")) {
                pane.setEditorKit(kit);
                return pane;
            }
        } catch (RuntimeException | LinkageError ex) {
            // plain editor below
        }
        pane.setContentType("text/plain");
        pane.setFont(new Font(Font.MONOSPACED, Font.PLAIN, ((JComponent) pane).getFont().getSize()));
        return pane;
    }
}
