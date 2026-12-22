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
package net.microrepair.jrnetbeanspilot.options;

import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.prefs.Preferences;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSpinner;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import net.microrepair.jrnetbeanspilot.Settings;
import org.openide.util.NbPreferences;

/** Tools > Options > Miscellaneous > Copilot App. */
final class PilotOptionsPanel extends JPanel {

    private final JTextField exe = new JTextField(40);
    private final JSpinner timeout = new JSpinner(new SpinnerNumberModel(180, 20, 1800, 10));
    private final JCheckBox newChat = new JCheckBox("Start a new Copilot chat for every question (otherwise follow-ups keep the context)");
    private final JCheckBox includeSel = new JCheckBox("Send the selected code (with file name and language) along with the question");
    private final JTextField instruction = new JTextField(40);
    private final JComboBox<String> insertMode = new JComboBox<>(new String[]{"auto", "clipboard"});
    private final JComboBox<String> multiple = new JComboBox<>(new String[]{"pick", "all", "first"});
    private final JComboBox<String> restart = new JComboBox<>(new String[]{"ask", "always", "never"});
    // Copilot Agent window
    private final JSpinner budget = new JSpinner(new SpinnerNumberModel(18000, 2000, 200000, 1000));
    private final JSpinner maxRelated = new JSpinner(new SpinnerNumberModel(8, 0, 50, 1));
    private final JSpinner treeChars = new JSpinner(new SpinnerNumberModel(1500, 0, 20000, 250));
    private final JComboBox<String> sendNeeded = new JComboBox<>(new String[]{"ask", "always", "never"});
    private final JSpinner needRounds = new JSpinner(new SpinnerNumberModel(3, 0, 10, 1));
    private final JTextField phpExe = new JTextField(30);
    private final JCheckBox checkAfter = new JCheckBox("Check the written files (php -l, Blade @if/@endif...) after applying");
    private final JComboBox<String> sendProblems = new JComboBox<>(new String[]{"ask", "always", "never"});
    private final JSpinner fixRounds = new JSpinner(new SpinnerNumberModel(2, 0, 10, 1));
    private final JCheckBox gitCheckpoint = new JCheckBox("Git projects: save a checkpoint (git stash entry, files untouched) before applying");
    private final JCheckBox laravelColumns = new JCheckBox("Laravel: send the table columns (read from the migrations)");
    private final JCheckBox laravelEnv = new JCheckBox("Laravel: send the .env setting names (never their values)");
    private final JCheckBox laravelRoutes = new JCheckBox("Laravel: send the routes (runs php artisan route:list, which starts your app)");
    private final JCheckBox saveChats = new JCheckBox("Save chats so they can be reopened (in the NetBeans user folder)");
    // AI and privacy
    private final javax.swing.JCheckBox useCopilot = new javax.swing.JCheckBox("Use Copilot (the Microsoft Copilot app on "
            + "this PC answers questions and helps the Laravel tools)");
    private final javax.swing.JCheckBox laravelEditor = new javax.swing.JCheckBox("Laravel names in the editor: complete "
            + "route, view, config, translation and column names, Ctrl+click opens them");
    private final javax.swing.JCheckBox templatesFirst = new javax.swing.JCheckBox("Laravel templates first in Agent "
            + "mode: make what a template covers (CRUD, field, relationship...) without asking Copilot");
    private final JComboBox<String> privacy = new JComboBox<>(new String[]{"on", "off"});
    private final JComboBox<String> privacyFound = new JComboBox<>(new String[]{"redact", "ask", "block"});
    private final JTextArea privateWords = new JTextArea(3, 30);

    PilotOptionsPanel() {
        super(new GridBagLayout());
        JButton browse = new JButton("Browse...");
        browse.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(exe.getText());
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                exe.setText(fc.getSelectedFile().getAbsolutePath());
            }
        });
        int y = 0;
        JLabel aiHead = new JLabel("Copilot");
        aiHead.setFont(aiHead.getFont().deriveFont(java.awt.Font.BOLD));
        full(y++, aiHead);
        useCopilot.setFont(useCopilot.getFont().deriveFont(java.awt.Font.BOLD));
        useCopilot.setToolTipText("<html>Off: the Copilot menus and editor actions are hidden and nothing is sent to Copilot."
                + "<br>The Laravel tools (experts, generators, docs, tests, editor names) work without it.<br>For other "
                + "AI providers (Ollama, Claude, OpenAI, Gemini, local models) use JRNetbeansAIBrain.</html>");
        full(y++, useCopilot);
        full(y++, laravelEditor);
        full(y++, templatesFirst);
        row(y++, "Privacy filter:", privacy, new JLabel("on = only code goes to Copilot (data files left out, private values replaced)"));
        row(y++, "When private data is found:", privacyFound, new JLabel("redact = send placeholders, ask = confirm first, block = don't send"));
        privateWords.setLineWrap(false);
        privateWords.setToolTipText("One per line: patient, client or company names and other words that must never be sent."
                + " Per project also: .jrpilot/private-words.txt");
        row(y++, "Private words (one per line):", new javax.swing.JScrollPane(privateWords),
                new JLabel("<html>names, ids... always replaced;<br>per project: .jrpilot/private-words.txt</html>"));
        JLabel copHead = new JLabel("Copilot app");
        copHead.setFont(copHead.getFont().deriveFont(java.awt.Font.BOLD));
        full(y++, copHead);
        row(y++, "Copilot app (copilotapp.exe):", exe, browse);
        row(y++, "Answer timeout (seconds):", timeout, null);
        row(y++, "Instruction added to code questions:", instruction, null);
        row(y++, "Insert mode:", insertMode, new JLabel("auto = replace the selection / insert at the cursor; clipboard = only copy"));
        row(y++, "Several code blocks:", multiple, new JLabel("pick = ask, all = join them, first = the first one"));
        row(y++, "Copilot closed / not readable:", restart, new JLabel("ask, always or never restart it with accessibility on"));
        full(y++, includeSel);
        full(y++, newChat);
        JLabel agentHead = new JLabel("Copilot Agent window (Window > Copilot Agent)");
        agentHead.setFont(agentHead.getFont().deriveFont(java.awt.Font.BOLD));
        full(y++, agentHead);
        row(y++, "Project files per question (characters):", budget, new JLabel("Copilot's chat box has a size limit"));
        row(y++, "Related files found and ticked:", maxRelated, null);
        row(y++, "Project file list (characters, 0 = none):", treeChars, new JLabel("sent with the first question of a chat"));
        row(y++, "When Copilot asks for files:", sendNeeded, new JLabel("ask = a Send button, always = send them at once"));
        row(y++, "Most file-request rounds per question:", needRounds, null);
        row(y++, "PHP executable (checks, artisan):", phpExe, new JLabel("\"php\" = the one on PATH"));
        full(y++, checkAfter);
        row(y++, "When the check finds problems:", sendProblems, new JLabel("ask = a Fix button, always = send them at once"));
        row(y++, "Most fix rounds after one apply:", fixRounds, null);
        full(y++, gitCheckpoint);
        full(y++, laravelColumns);
        full(y++, laravelEnv);
        full(y++, laravelRoutes);
        full(y++, saveChats);
        GridBagConstraints filler = new GridBagConstraints();
        filler.gridy = y;
        filler.weighty = 1;
        add(new JLabel(), filler);
    }

    private void row(int y, String label, java.awt.Component field, java.awt.Component extra) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = y;
        c.insets = new Insets(4, 8, 4, 8);
        c.anchor = GridBagConstraints.WEST;
        add(new JLabel(label), c);
        c.gridx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.weightx = 1;
        add(field, c);
        if (extra != null) {
            c.gridx = 2;
            c.weightx = 0;
            c.fill = GridBagConstraints.NONE;
            add(extra, c);
        }
    }

    private void full(int y, java.awt.Component comp) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = y;
        c.gridwidth = 3;
        c.insets = new Insets(4, 8, 4, 8);
        c.anchor = GridBagConstraints.WEST;
        add(comp, c);
    }

    void load() {
        useCopilot.setSelected(Settings.copilotEnabled());
        laravelEditor.setSelected(Settings.laravelEditor());
        templatesFirst.setSelected(Settings.templatesFirst());
        privacy.setSelectedItem(Settings.privacyFilter());
        privacyFound.setSelectedItem(Settings.privacyFound());
        privateWords.setText(Settings.privateWords());
        exe.setText(Settings.copilotExe());
        timeout.setValue(Settings.timeoutSeconds());
        instruction.setText(Settings.codeInstruction());
        insertMode.setSelectedItem(Settings.insertMode());
        multiple.setSelectedItem(Settings.multipleBlocks());
        restart.setSelectedItem(Settings.autoRestartCopilot());
        includeSel.setSelected(Settings.includeSelection());
        newChat.setSelected(Settings.newChatEachQuestion());
        budget.setValue(Settings.contextBudget());
        maxRelated.setValue(Settings.maxRelatedFiles());
        treeChars.setValue(Settings.treeChars());
        sendNeeded.setSelectedItem(Settings.sendNeededFiles());
        needRounds.setValue(Settings.maxNeedRounds());
        phpExe.setText(Settings.phpExe());
        checkAfter.setSelected(Settings.checkAfterApply());
        sendProblems.setSelectedItem(Settings.sendProblems());
        fixRounds.setValue(Settings.maxFixRounds());
        gitCheckpoint.setSelected(Settings.gitCheckpoint());
        laravelColumns.setSelected(Settings.laravelColumns());
        laravelEnv.setSelected(Settings.laravelEnv());
        laravelRoutes.setSelected(Settings.laravelRoutes());
        saveChats.setSelected(Settings.saveChats());
    }

    void store() {
        Preferences p = NbPreferences.forModule(Settings.class);
        boolean was = Settings.copilotEnabled();
        p.putBoolean("copilotEnabled", useCopilot.isSelected());
        p.putBoolean("laravelEditor", laravelEditor.isSelected());
        p.putBoolean("templatesFirst", templatesFirst.isSelected());
        if (was != useCopilot.isSelected()) {
            javax.swing.SwingUtilities.invokeLater(net.microrepair.jrnetbeanspilot.AgentTopComponent::copilotSwitched);
        }
        p.put("privacyFilter", (String) privacy.getSelectedItem());
        p.put("privacyFound", (String) privacyFound.getSelectedItem());
        p.put("privateWords", privateWords.getText());
        p.put("copilotExe", exe.getText().trim().isEmpty() ? Settings.DEFAULT_EXE : exe.getText().trim());
        p.putInt("timeoutSeconds", (Integer) timeout.getValue());
        p.put("codeInstruction", instruction.getText());
        p.put("insertMode", (String) insertMode.getSelectedItem());
        p.put("multipleBlocks", (String) multiple.getSelectedItem());
        p.put("autoRestartCopilot", (String) restart.getSelectedItem());
        p.putBoolean("includeSelection", includeSel.isSelected());
        p.putBoolean("newChatEachQuestion", newChat.isSelected());
        p.putInt("contextBudget", (Integer) budget.getValue());
        p.putInt("maxRelatedFiles", (Integer) maxRelated.getValue());
        p.putInt("treeChars", (Integer) treeChars.getValue());
        p.put("sendNeededFiles", (String) sendNeeded.getSelectedItem());
        p.putInt("maxNeedRounds", (Integer) needRounds.getValue());
        p.put("phpExe", phpExe.getText().trim().isEmpty() ? "php" : phpExe.getText().trim());
        p.putBoolean("checkAfterApply", checkAfter.isSelected());
        p.put("sendProblems", (String) sendProblems.getSelectedItem());
        p.putInt("maxFixRounds", (Integer) fixRounds.getValue());
        p.putBoolean("gitCheckpoint", gitCheckpoint.isSelected());
        p.putBoolean("laravelColumns", laravelColumns.isSelected());
        p.putBoolean("laravelEnv", laravelEnv.isSelected());
        p.putBoolean("laravelRoutes", laravelRoutes.isSelected());
        p.putBoolean("saveChats", saveChats.isSelected());
    }

    boolean changed() {
        return useCopilot.isSelected() != Settings.copilotEnabled()
                || laravelEditor.isSelected() != Settings.laravelEditor()
                || templatesFirst.isSelected() != Settings.templatesFirst()
                || !Settings.privacyFilter().equals(privacy.getSelectedItem())
                || !Settings.privacyFound().equals(privacyFound.getSelectedItem())
                || !privateWords.getText().equals(Settings.privateWords())
                || !exe.getText().trim().equals(Settings.copilotExe())
                || !timeout.getValue().equals(Settings.timeoutSeconds())
                || !instruction.getText().equals(Settings.codeInstruction())
                || !Settings.insertMode().equals(insertMode.getSelectedItem())
                || !Settings.multipleBlocks().equals(multiple.getSelectedItem())
                || !Settings.autoRestartCopilot().equals(restart.getSelectedItem())
                || includeSel.isSelected() != Settings.includeSelection()
                || newChat.isSelected() != Settings.newChatEachQuestion()
                || !budget.getValue().equals(Settings.contextBudget())
                || !maxRelated.getValue().equals(Settings.maxRelatedFiles())
                || !treeChars.getValue().equals(Settings.treeChars())
                || !Settings.sendNeededFiles().equals(sendNeeded.getSelectedItem())
                || !needRounds.getValue().equals(Settings.maxNeedRounds())
                || !phpExe.getText().trim().equals(Settings.phpExe())
                || checkAfter.isSelected() != Settings.checkAfterApply()
                || !Settings.sendProblems().equals(sendProblems.getSelectedItem())
                || !fixRounds.getValue().equals(Settings.maxFixRounds())
                || gitCheckpoint.isSelected() != Settings.gitCheckpoint()
                || laravelColumns.isSelected() != Settings.laravelColumns()
                || laravelEnv.isSelected() != Settings.laravelEnv()
                || laravelRoutes.isSelected() != Settings.laravelRoutes()
                || saveChats.isSelected() != Settings.saveChats();
    }
}
