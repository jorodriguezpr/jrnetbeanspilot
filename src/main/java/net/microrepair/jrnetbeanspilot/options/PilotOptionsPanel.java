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
    private final JComboBox<String> backend = new JComboBox<>(new String[]{"copilot", "jrbtbrain"});
    private final JTextField jrbtUrl = new JTextField(30);
    private final JComboBox<String> jrbtModel = new JComboBox<>();
    private final JSpinner jrbtBudget = new JSpinner(new SpinnerNumberModel(40000, 2000, 400000, 1000));
    private final JComboBox<String> privacy = new JComboBox<>(new String[]{"jrbtbrain", "always", "off"});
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
        jrbtModel.setEditable(true);
        JButton loadModels = new JButton("Load models");
        loadModels.addActionListener(e -> loadModels(loadModels));
        int y = 0;
        JLabel aiHead = new JLabel("Where questions go");
        aiHead.setFont(aiHead.getFont().deriveFont(java.awt.Font.BOLD));
        full(y++, aiHead);
        row(y++, "AI:", backend, new JLabel("copilot = the Copilot app; jrbtbrain = the jrbtbrain bridge (phone gateway)"));
        row(y++, "jrbtbrain address:", jrbtUrl, new JLabel("the bridge's OpenAI-compatible endpoint"));
        row(y++, "jrbtbrain model:", jrbtModel, loadModels);
        row(y++, "jrbtbrain: project files per question:", jrbtBudget, new JLabel("characters (no chat box limit)"));
        row(y++, "Privacy filter:", privacy, new JLabel("jrbtbrain = only for jrbtbrain, always = also for the Copilot app"));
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

    /** Fill the model list from the bridge's /v1/models (in the background). */
    private void loadModels(JButton b) {
        String url = jrbtUrl.getText().trim();
        Object current = jrbtModel.getEditor().getItem();
        b.setEnabled(false);
        org.openide.util.RequestProcessor.getDefault().post(() -> {
            String err = null;
            java.util.List<String> models = java.util.List.of();
            try {
                models = net.microrepair.jrnetbeanspilot.JrbtClient.models(url);
            } catch (Exception ex) {
                err = ex.getMessage();
            }
            java.util.List<String> m = models;
            String e = err;
            javax.swing.SwingUtilities.invokeLater(() -> {
                b.setEnabled(true);
                if (e != null) {
                    javax.swing.JOptionPane.showMessageDialog(this, e, "jrbtbrain", javax.swing.JOptionPane.WARNING_MESSAGE);
                    return;
                }
                jrbtModel.removeAllItems();
                for (String s : m) {
                    jrbtModel.addItem(s);
                }
                jrbtModel.setSelectedItem(current != null && m.contains(String.valueOf(current)) ? current
                        : (m.isEmpty() ? current : m.get(0)));
            });
        });
    }

    private String modelText() {
        Object o = jrbtModel.getEditor().getItem();
        String s = o == null ? "" : String.valueOf(o).trim();
        return s.isEmpty() ? Settings.DEFAULT_JRBT_MODEL : s;
    }

    void load() {
        backend.setSelectedItem(Settings.backend());
        jrbtUrl.setText(Settings.jrbtUrl());
        jrbtModel.removeAllItems();
        jrbtModel.addItem(Settings.jrbtModel());
        jrbtModel.setSelectedItem(Settings.jrbtModel());
        jrbtBudget.setValue(Settings.jrbtContextBudget());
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
        p.put("backend", (String) backend.getSelectedItem());
        p.put("jrbtUrl", jrbtUrl.getText().trim().isEmpty() ? Settings.DEFAULT_JRBT_URL : jrbtUrl.getText().trim());
        p.put("jrbtModel", modelText());
        p.putInt("jrbtContextBudget", (Integer) jrbtBudget.getValue());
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
        return !Settings.backend().equals(backend.getSelectedItem())
                || !jrbtUrl.getText().trim().equals(Settings.jrbtUrl())
                || !modelText().equals(Settings.jrbtModel())
                || !jrbtBudget.getValue().equals(Settings.jrbtContextBudget())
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
