// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com>
// Website: https://microrepair.net | GitHub: https://github.com/jorodriguezpr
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
package net.microrepair.jrnetbeanspilot.actions;

import java.awt.BorderLayout;
import java.awt.Toolkit;
import java.awt.datatransfer.DataFlavor;
import java.awt.event.ActionEvent;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import net.microrepair.jrnetbeanspilot.AgentTopComponent;
import org.netbeans.api.editor.EditorRegistry;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;
import org.openide.util.RequestProcessor;

/**
 * Editor right-click > Copilot Agent > Fix with Copilot: the error message (pasted, or taken from the
 * clipboard when it looks like one), the files it names, php -l of the file and the cursor line.
 */
@ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.actions.AgentFixAction")
@ActionRegistration(displayName = "Fix with Copilot...", lazy = false)
@ActionReferences({
    @ActionReference(path = "Editors/Popup/Copilot Agent", position = 50),
    @ActionReference(path = "Menu/Tools/Copilot App", position = 55)
})
public final class AgentFixAction extends CopilotAction {

    public AgentFixAction() {
        super("Fix with Copilot...");
    }

    private static final RequestProcessor RP = new RequestProcessor("jrnetbeanspilot-fix", 1);

    @Override
    protected void run(ActionEvent e) {
        String clip = "";
        try {
            Object c = Toolkit.getDefaultToolkit().getSystemClipboard().getData(DataFlavor.stringFlavor);
            clip = c == null ? "" : c.toString();
        } catch (Exception ignored) {
        }
        boolean looksLikeError = clip.length() < 20000
                && clip.matches("(?is).*(error|exception|warning|undefined|not found|failed|stack trace|on line \\d+|\\.php:\\d+|SQLSTATE).*");
        JTextArea area = new JTextArea(looksLikeError ? clip.strip() : "", 10, 70);
        area.setLineWrap(true);
        int line = 0;
        javax.swing.text.JTextComponent ed = EditorRegistry.lastFocusedComponent();
        if (ed != null) {
            javax.swing.text.Element root = ed.getDocument().getDefaultRootElement();
            line = root.getElementIndex(ed.getCaretPosition()) + 1;
        }
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        p.add(new JLabel("<html>Paste the error message or stack trace (from the browser, laravel.log, the Output window...),"
                + " or describe what goes wrong.<br>The files it names are sent along; the file you are editing is checked with php -l."
                + (looksLikeError ? "<br><i>Taken from the clipboard.</i>" : "") + "</html>"), BorderLayout.NORTH);
        p.add(new JScrollPane(area), BorderLayout.CENTER);
        DialogDescriptor dd = new DialogDescriptor(p, "Fix with Copilot");
        if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
            return;
        }
        String error = area.getText().strip();
        int cursorLine = line;
        RP.post(() -> {
            List<String> files = error.isEmpty() ? List.of() : AgentTopComponent.projectFilesIn(error);
            String lint = AgentTopComponent.lintEditorFile();
            StringBuilder req = new StringBuilder("Fix this problem in my project.");
            if (cursorLine > 0) {
                req.append(" The cursor is on line ").append(cursorLine).append(" of the file I am working on.");
            }
            if (!error.isEmpty()) {
                String fence = error.contains("```") ? "~~~~" : "```";
                req.append("\n\nThe error:\n").append(fence).append("\n").append(error).append("\n").append(fence);
            }
            if (lint != null) {
                req.append("\n\nphp -l of the file I am working on says:\n").append(lint);
            }
            req.append("\n\nFind the cause, explain it briefly, and give the fix.");
            String request = req.toString();
            SwingUtilities.invokeLater(() -> AgentTopComponent.quick(request, true, files));
        });
    }
}
