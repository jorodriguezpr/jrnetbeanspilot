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
package net.microrepair.jrnetbeanspilot;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.Document;
import javax.swing.text.JTextComponent;
import net.microrepair.jrnetbeanspilot.AgentProtocol.FileChange;
import net.microrepair.jrnetbeanspilot.AgentProtocol.Reply;
import net.microrepair.jrnetbeanspilot.AgentProtocol.SentFile;
import net.microrepair.jrnetbeanspilot.CodeText.Block;
import org.netbeans.api.editor.EditorRegistry;
import org.netbeans.api.project.FileOwnerQuery;
import org.netbeans.api.project.Project;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.util.RequestProcessor;
import org.openide.windows.TopComponent;

/**
 * Window > Copilot Agent: a chat with the Copilot app that knows the project. Each question carries the
 * working file and its related files (Laravel: controllers, views, models, routes...); Copilot answers with
 * complete files marked with their paths; the plugin shows them for review, writes them, sends Copilot the
 * files it asks for, and can undo everything it wrote.
 */
@TopComponent.Description(preferredID = AgentTopComponent.ID, persistenceType = TopComponent.PERSISTENCE_NEVER)
@TopComponent.Registration(mode = "properties", openAtStartup = false)
@ActionID(category = "Window", id = "net.microrepair.jrnetbeanspilot.OpenAgentAction")
@ActionReferences({
    @ActionReference(path = "Menu/Window", position = 333),
    @ActionReference(path = "Menu/Tools/Copilot App", position = 50, separatorAfter = 60),
    @ActionReference(path = "Shortcuts", name = "DOS-A")
})
@TopComponent.OpenActionRegistration(displayName = "Copilot Agent", preferredID = AgentTopComponent.ID)
public final class AgentTopComponent extends TopComponent {

    static final String ID = "CopilotAgentTopComponent";
    private static final RequestProcessor RP = new RequestProcessor("jrnetbeanspilot-agent", 1);

    // context
    private ProjectContext ctx;
    private String working;                       // project-relative path of the working file
    private List<ProjectContext.Item> candidates = new ArrayList<>();
    private final Set<String> unticked = new LinkedHashSet<>();
    private final Set<String> added = new LinkedHashSet<>();
    // conversation
    private boolean newChatPending = true;
    private Path chatRoot;
    private final Map<String, Integer> sentHashes = new HashMap<>();
    private boolean running;

    // UI
    private final JLabel contextLabel = new JLabel("Open a file of your project in the editor.");
    private final JCheckBox agentMode = new JCheckBox("Agent: Copilot may create and change files", true);
    private final Transcript transcript = new Transcript();
    private final JScrollPane transcriptScroll = new JScrollPane(transcript);
    private final JTextArea input = new JTextArea(3, 30);
    private final JButton send = new JButton("Send");
    private final JButton cancel = new JButton("Cancel");
    private final JButton newChat = new JButton("New chat");
    private final PropertyChangeListener editorListener = e -> {
        String p = e.getPropertyName();
        if (EditorRegistry.FOCUS_GAINED_PROPERTY.equals(p) || EditorRegistry.LAST_FOCUSED_REMOVED_PROPERTY.equals(p)) {
            refreshContext(false);
        }
    };

    public AgentTopComponent() {
        setName("Copilot Agent");
        setToolTipText("Chat with the Copilot app about your project; it can create and change files");
        setLayout(new BorderLayout());

        JButton files = new JButton("Files...");
        files.setToolTipText("Choose the project files sent with your questions");
        files.addActionListener(e -> editFiles());
        JButton refresh = new JButton("Refresh");
        refresh.setToolTipText("Find the related files again");
        refresh.addActionListener(e -> refreshContext(true));
        JPanel top = new JPanel(new BorderLayout(4, 2));
        top.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        JPanel topButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        topButtons.add(files);
        topButtons.add(refresh);
        top.add(contextLabel, BorderLayout.CENTER);
        top.add(topButtons, BorderLayout.EAST);
        top.add(agentMode, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        transcriptScroll.getVerticalScrollBar().setUnitIncrement(16);
        transcriptScroll.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, UIManager.getColor("Separator.foreground")));
        add(transcriptScroll, BorderLayout.CENTER);
        transcript.add(note("Ask about the file you are editing. Its related files go along "
                + "(for a Laravel view: the controllers that render it, the views that extend or include it, the models...). "
                + "In Agent mode Copilot answers with complete files; you review them before anything is written."));

        input.setLineWrap(true);
        input.setWrapStyleWord(true);
        input.getInputMap().put(KeyStroke.getKeyStroke("ENTER"), "jrpilot-send");
        input.getInputMap().put(KeyStroke.getKeyStroke("shift ENTER"), DefaultEditorKit.insertBreakAction);
        input.getActionMap().put("jrpilot-send", new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                sendInput();
            }
        });
        send.addActionListener(e -> sendInput());
        cancel.addActionListener(e -> Pilot.cancelRunning());
        cancel.setEnabled(false);
        newChat.setToolTipText("Start a new chat in the Copilot app (the project files are sent again)");
        newChat.addActionListener(e -> startNewChat());
        JPanel bottom = new JPanel(new BorderLayout(4, 4));
        bottom.setBorder(BorderFactory.createEmptyBorder(4, 6, 6, 6));
        bottom.add(new JScrollPane(input), BorderLayout.CENTER);
        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        buttons.add(newChat);
        buttons.add(cancel);
        buttons.add(send);
        bottom.add(buttons, BorderLayout.SOUTH);
        bottom.add(new JLabel("<html><small>Enter = send, Shift+Enter = new line</small></html>"), BorderLayout.NORTH);
        add(bottom, BorderLayout.SOUTH);
    }

    @Override
    protected void componentOpened() {
        EditorRegistry.addPropertyChangeListener(editorListener);
        refreshContext(false);
    }

    @Override
    protected void componentClosed() {
        EditorRegistry.removePropertyChangeListener(editorListener);
    }

    @Override
    protected void componentActivated() {
        input.requestFocusInWindow();
    }

    // ------------------------------------------------------------------ context

    /** Working file of the last focused editor (absolute), or null. */
    private static File editorFile() {
        JTextComponent c = EditorRegistry.lastFocusedComponent();
        if (c == null) {
            return null;
        }
        Object sd = c.getDocument().getProperty(Document.StreamDescriptionProperty);
        if (sd instanceof DataObject) {
            return FileUtil.toFile(((DataObject) sd).getPrimaryFile());
        }
        return null;
    }

    private static Path projectRoot(File f) {
        FileObject fo = FileUtil.toFileObject(f);
        if (fo != null) {
            Project p = FileOwnerQuery.getOwner(fo);
            if (p != null) {
                File d = FileUtil.toFile(p.getProjectDirectory());
                if (d != null) {
                    return d.toPath();
                }
            }
        }
        return ProjectContext.findRoot(f.toPath());
    }

    /** Find the working file and its related files (in the background). */
    private void refreshContext(boolean force) {
        File f = editorFile();
        if (f == null) {
            return;
        }
        RP.post(() -> {
            Path root = projectRoot(f).toAbsolutePath().normalize();
            ProjectContext c = ctx != null && ctx.root().equals(root) && !force ? ctx : new ProjectContext(root);
            String rel = c.relative(f.toPath());
            if (rel == null) {
                return;
            }
            if (!force && c == ctx && rel.equals(working)) {
                return;
            }
            List<ProjectContext.Item> rel2 = c.related(rel, Math.max(Settings.maxRelatedFiles(), 1) * 3);
            SwingUtilities.invokeLater(() -> {
                boolean fileChanged = !rel.equals(working);
                ctx = c;
                working = rel;
                candidates = rel2;
                if (fileChanged) {
                    unticked.clear();
                    for (int k = Settings.maxRelatedFiles(); k < candidates.size(); k++) {
                        unticked.add(candidates.get(k).path);
                    }
                }
                updateContextLabel();
            });
        });
    }

    private List<ProjectContext.Item> chosen() {
        List<ProjectContext.Item> out = new ArrayList<>();
        for (ProjectContext.Item it : candidates) {
            if (!unticked.contains(it.path)) {
                out.add(it);
            }
        }
        for (String a : added) {
            if (ctx != null && ctx.exists(a) && !a.equals(working) && out.stream().noneMatch(i -> i.path.equals(a))) {
                out.add(new ProjectContext.Item(a, "added by me", 1, ctx.size(a)));
            }
        }
        return out;
    }

    private void updateContextLabel() {
        if (ctx == null || working == null) {
            contextLabel.setText("Open a file of your project in the editor.");
            return;
        }
        int n = chosen().size();
        String name = working.substring(working.lastIndexOf('/') + 1);
        contextLabel.setText("<html><b>" + esc(name) + "</b> + " + n + " related file" + (n == 1 ? "" : "s")
                + "<br><small>" + esc(ctx.root().getFileName() + (ctx.isLaravel() ? " (Laravel)" : "")) + "</small></html>");
        contextLabel.setToolTipText("<html>" + esc(working) + "<br>" + String.join("<br>",
                chosen().stream().map(i -> esc(i.path + "  - " + i.reason)).toList()) + "</html>");
    }

    /** Tick/untick related files, add others. */
    private void editFiles() {
        if (ctx == null || working == null) {
            Pilot.status("Copilot Agent: open a project file first.");
            return;
        }
        List<ProjectContext.Item> all = new ArrayList<>(candidates);
        for (String a : added) {
            if (all.stream().noneMatch(i -> i.path.equals(a))) {
                all.add(new ProjectContext.Item(a, "added by me", 1, ctx.size(a)));
            }
        }
        DefaultTableModel m = new DefaultTableModel(new Object[]{"Send", "File", "Why", "Size"}, 0) {
            @Override
            public Class<?> getColumnClass(int c) {
                return c == 0 ? Boolean.class : String.class;
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                return c == 0;
            }
        };
        for (ProjectContext.Item it : all) {
            m.addRow(new Object[]{!unticked.contains(it.path), it.path, it.reason, String.format("%,d", it.size)});
        }
        JTable t = new JTable(m);
        t.getColumnModel().getColumn(0).setMaxWidth(50);
        t.getColumnModel().getColumn(1).setPreferredWidth(380);
        t.getColumnModel().getColumn(2).setPreferredWidth(200);
        JButton add = new JButton("Add files...");
        add.addActionListener(e -> {
            JFileChooser fc = new JFileChooser(ctx.root().toFile());
            fc.setMultiSelectionEnabled(true);
            if (fc.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
                for (File sel : fc.getSelectedFiles()) {
                    String r = ctx.relative(sel.toPath());
                    if (r != null) {
                        m.addRow(new Object[]{true, r, "added by me", String.format("%,d", sel.length())});
                    }
                }
            }
        });
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        p.add(new JLabel("<html>Always sent: <b>" + esc(working) + "</b>. Files that do not fit into "
                + String.format("%,d", Settings.contextBudget()) + " characters are only named; Copilot can ask for them.</html>"),
                BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(t);
        sp.setPreferredSize(new Dimension(760, 320));
        p.add(sp, BorderLayout.CENTER);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        south.add(add);
        p.add(south, BorderLayout.SOUTH);
        DialogDescriptor dd = new DialogDescriptor(p, "Files sent to Copilot");
        if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
            return;
        }
        if (t.isEditing()) {
            t.getCellEditor().stopCellEditing();
        }
        unticked.clear();
        for (int r = 0; r < m.getRowCount(); r++) {
            String path = (String) m.getValueAt(r, 1);
            boolean on = Boolean.TRUE.equals(m.getValueAt(r, 0));
            boolean isCandidate = candidates.stream().anyMatch(i -> i.path.equals(path));
            if (!isCandidate && on) {
                added.add(path);
            } else if (!isCandidate) {
                added.remove(path);
            } else if (!on) {
                unticked.add(path);
            }
        }
        updateContextLabel();
    }

    // ------------------------------------------------------------------ asking

    private void sendInput() {
        String request = input.getText().trim();
        if (request.isEmpty() || running) {
            return;
        }
        if (Pilot.isBusy()) {
            Pilot.status("Copilot App: a question is already running.");
            return;
        }
        if (ctx == null || working == null) {
            refreshContext(true);
        }
        Pilot.Target target = Pilot.captureTarget();
        String selection = target != null && Settings.includeSelection() && working != null
                && working.endsWith(target.fileName) ? target.selection : "";
        boolean agent = agentMode.isSelected();
        input.setText("");
        transcript.add(userCard(request));
        scrollToEnd();
        setRunning(true);
        RP.post(() -> {
            String prompt = buildPrompt(request, selection, agent);
            SwingUtilities.invokeLater(() -> ask(prompt, request, agent, 0));
        });
    }

    /** First question of a chat: project, file list, files, rules; later: only new/changed files. */
    private String buildPrompt(String request, String selection, boolean agent) {
        if (ctx == null || working == null) {
            return agent ? AgentProtocol.rules("") + "\n\nMY REQUEST:\n" + request : request;
        }
        int budget = Settings.contextBudget();
        boolean fresh = newChatPending || chatRoot == null || !chatRoot.equals(ctx.root());
        List<ProjectContext.Item> items = chosen();
        if (fresh) {
            sentHashes.clear();
            chatRoot = ctx.root();
            String tree = Settings.treeChars() > 0 ? ctx.tree(Settings.treeChars()) : "";
            ProjectContext.Packed p = ctx.pack(working, items, Math.max(1000, budget - tree.length()));
            remember(p.files);
            return AgentProtocol.buildPrompt(ctx.root().getFileName().toString(), ctx.framework(), working, tree,
                    p.files, p.omitted, selection, request, agent);
        }
        // follow-up: only files not sent yet, or changed since
        List<ProjectContext.Item> changed = new ArrayList<>();
        for (ProjectContext.Item it : items) {
            if (!Integer.valueOf(ctx.readFull(it.path).hashCode()).equals(sentHashes.get(it.path))) {
                changed.add(it);
            }
        }
        boolean workingChanged = !Integer.valueOf(ctx.readFull(working).hashCode()).equals(sentHashes.get(working));
        ProjectContext.Packed p = ctx.pack(workingChanged ? working : null, changed, budget);
        remember(p.files);
        return AgentProtocol.buildFollowUp(working, p.files, p.omitted, selection, request, agent);
    }

    private void remember(List<SentFile> files) {
        for (SentFile f : files) {
            if (!f.truncated) {
                sentHashes.put(f.path, ctx.readFull(f.path).hashCode());
            }
        }
    }

    private void ask(String prompt, String request, boolean agent, int round) {
        boolean nc = newChatPending;
        boolean[] answered = {false};
        Runnable forget = () -> {
            // the question did not get through: send the project files again next time
            if (round == 0) {
                chatRoot = null;
                sentHashes.clear();
                newChatPending = nc;
            }
        };
        boolean started = Pilot.askForAgent(round == 0 ? "Asking Copilot" : "Sending the files Copilot asked for", prompt, nc,
                a -> {
                    answered[0] = true;
                    newChatPending = false;
                    handleAnswer(a, request, agent, round);
                },
                () -> {
                    if (!answered[0]) {
                        forget.run();
                        transcript.add(note("No answer (see Window > Output > Copilot App)."));
                        scrollToEnd();
                    }
                    if (!Pilot.isBusy()) {
                        setRunning(false);
                    }
                });
        if (!started) {
            forget.run();
            setRunning(false);
        }
    }

    private void handleAnswer(Pilot.Answer a, String request, boolean agent, int round) {
        Reply reply = AgentProtocol.parse(a.text, a.blocks);
        transcript.add(copilotCard(reply, request, agent, round));
        scrollToEnd();
        if (agent && !reply.needFiles.isEmpty() && round < Settings.maxNeedRounds()
                && "always".equals(Settings.sendNeededFiles())) {
            // after this question has fully ended (its onEnd is already queued)
            SwingUtilities.invokeLater(() -> sendNeeded(reply.needFiles, request, agent, round + 1));
        }
    }

    private void sendNeeded(List<String> paths, String request, boolean agent, int round) {
        if (ctx == null || running || Pilot.isBusy()) {
            return;
        }
        setRunning(true);
        transcript.add(note("Sending " + paths.size() + " file(s) Copilot asked for: " + String.join(", ", paths)));
        scrollToEnd();
        RP.post(() -> {
            List<SentFile> files = new ArrayList<>();
            List<String> missing = new ArrayList<>();
            int left = Settings.contextBudget();
            for (String p : paths) {
                if (!ctx.exists(p)) {
                    missing.add(p);
                    continue;
                }
                String t = ctx.readFull(p);
                boolean cut = t.length() > left;
                if (cut) {
                    t = t.substring(0, Math.max(0, left));
                }
                left -= t.length();
                files.add(new SentFile(p, "you asked for it", t, cut));
            }
            remember(files);
            String prompt = AgentProtocol.buildNeedReply(files, missing, request);
            SwingUtilities.invokeLater(() -> ask(prompt, request, agent, round));
        });
    }

    private void startNewChat() {
        if (running || Pilot.isBusy()) {
            return;
        }
        setRunning(true);
        Pilot.newChatForAgent(() -> {
            setRunning(false);
            newChatPending = false;
            chatRoot = null; // next question sends the project again (in the new chat)
            sentHashes.clear();
            transcript.add(note("New chat started in the Copilot app. The next question sends the project files again."));
            scrollToEnd();
        });
    }

    private void setRunning(boolean r) {
        running = r;
        send.setEnabled(!r);
        newChat.setEnabled(!r);
        cancel.setEnabled(r);
        input.setEnabled(true);
    }

    // ------------------------------------------------------------------ transcript cards

    private JComponent userCard(String text) {
        JPanel p = card(new Color(0x2f, 0x6f, 0xd0), "You");
        p.add(textArea(text, false));
        return p;
    }

    private JComponent copilotCard(Reply reply, String request, boolean agent, int round) {
        JPanel p = card(new Color(0x7a, 0x4f, 0xd6), "Copilot");
        if (!reply.explanation.isBlank()) {
            p.add(textArea(reply.explanation, false));
        }
        for (FileChange c : reply.changes) {
            p.add(blockView(c));
        }
        for (String cmd : reply.commands) {
            JPanel row = row();
            JLabel l = new JLabel("<html>Run in a terminal: <code>" + esc(cmd) + "</code></html>");
            row.add(l);
            row.add(smallButton("Copy", () -> copy(cmd)));
            p.add(row);
        }
        List<AgentChanges.Item> items = ctx == null ? List.of() : AgentChanges.prepare(ctx, reply);
        long usable = items.stream().filter(i -> i.path != null && !i.path.isEmpty() || i.delete).count();
        JPanel actions = row();
        if (!items.isEmpty() && ctx != null && (usable > 0 || agent)) {
            Path root = ctx.root();
            JButton review = new JButton("Review and apply " + items.size() + " change" + (items.size() == 1 ? "" : "s") + "...");
            review.addActionListener(e -> reviewAndApply(root, items, actions, review));
            actions.add(review);
        }
        if (!reply.needFiles.isEmpty()) {
            boolean auto = "always".equals(Settings.sendNeededFiles()) && round < Settings.maxNeedRounds();
            JLabel need = new JLabel("<html>Copilot asks for: " + esc(String.join(", ", reply.needFiles)) + "</html>");
            actions.add(need);
            if (!auto && !"never".equals(Settings.sendNeededFiles())) {
                JButton sendThem = new JButton("Send " + reply.needFiles.size() + " file" + (reply.needFiles.size() == 1 ? "" : "s"));
                sendThem.addActionListener(e -> {
                    sendThem.setEnabled(false);
                    sendNeeded(reply.needFiles, request, agent, round + 1);
                });
                actions.add(sendThem);
            }
        }
        if (actions.getComponentCount() > 0) {
            p.add(actions);
        }
        return p;
    }

    private void reviewAndApply(Path root, List<AgentChanges.Item> items, JPanel actions, JButton review) {
        // refresh "before" content in case files changed since the answer
        for (AgentChanges.Item it : items) {
            if (it.path != null && !it.path.isEmpty() && ctx != null && ctx.root().equals(root)) {
                it.oldContent = ctx.exists(it.path) ? ctx.readFull(it.path) : null;
            }
        }
        if (!AgentChanges.review(items, "Copilot's changes")) {
            return;
        }
        review.setEnabled(false);
        RP.post(() -> {
            AgentChanges.Undo u = AgentChanges.apply(root, items);
            SwingUtilities.invokeLater(() -> {
                actions.remove(review);
                String msg = "Applied " + u.count() + " file" + (u.count() == 1 ? "" : "s") + ".";
                if (!u.problems.isEmpty()) {
                    msg += " Problems: " + String.join("; ", u.problems);
                }
                JLabel done = new JLabel("<html>" + esc(msg) + "</html>");
                actions.add(done, 0);
                if (u.count() > 0) {
                    JButton undo = new JButton("Undo these changes");
                    undo.addActionListener(e -> {
                        undo.setEnabled(false);
                        RP.post(() -> {
                            List<String> probs = AgentChanges.undo(u);
                            SwingUtilities.invokeLater(() -> {
                                done.setText("<html>" + esc(probs.isEmpty() ? "Undone: every file is back as it was."
                                        : "Undone with problems: " + String.join("; ", probs)) + "</html>");
                                actions.remove(undo);
                                actions.revalidate();
                            });
                        });
                    });
                    actions.add(undo, 1);
                    String first = u.before.keySet().iterator().next();
                    if (!items.stream().anyMatch(i -> i.delete && first.equals(i.path))) {
                        AgentChanges.open(root, first);
                    }
                }
                actions.revalidate();
                actions.repaint();
                Pilot.log("Agent: " + msg + " " + String.join(", ", u.before.keySet()));
            });
        });
    }

    /** One code block: file name, buttons, a short preview. */
    private JComponent blockView(FileChange c) {
        JPanel box = new JPanel(new BorderLayout(0, 2));
        box.setOpaque(false);
        box.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        JPanel head = row();
        String what;
        if (c.path != null) {
            boolean exists = ctx != null && ctx.exists(c.path);
            what = "<b>" + esc(c.path) + "</b> - " + (exists ? "update" : "new file") + ", " + c.lineCount() + " lines";
        } else {
            what = "<b>" + esc(c.language.isEmpty() ? "code" : c.language) + "</b> - " + c.lineCount() + " lines (no file given)";
        }
        head.add(new JLabel("<html>" + what + "</html>"));
        head.add(smallButton("Insert at cursor", () -> Pilot.insert(Pilot.captureTarget(), new Block(c.language, c.content))));
        head.add(smallButton("Copy", () -> copy(c.content)));
        if (c.path != null && ctx != null && ctx.exists(c.path)) {
            Path root = ctx.root();
            head.add(smallButton("Open", () -> AgentChanges.open(root, c.path)));
        }
        box.add(head, BorderLayout.NORTH);
        JTextArea code = new JTextArea(c.content);
        code.setEditable(false);
        code.setFont(new Font(Font.MONOSPACED, Font.PLAIN, code.getFont().getSize()));
        code.setRows(Math.min(10, Math.max(2, c.lineCount())));
        JScrollPane sp = new JScrollPane(code);
        sp.setHorizontalScrollBarPolicy(JScrollPane.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        box.add(sp, BorderLayout.CENTER);
        return box;
    }

    private static JPanel card(Color accent, String who) {
        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEmptyBorder(4, 4, 4, 4),
                BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(0, 3, 0, 0, accent),
                        BorderFactory.createEmptyBorder(2, 8, 2, 4))));
        JLabel l = new JLabel(who);
        l.setFont(l.getFont().deriveFont(Font.BOLD));
        l.setForeground(accent);
        l.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.add(l);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        return p;
    }

    private static JComponent note(String text) {
        JTextArea t = textArea(text, true);
        t.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        return t;
    }

    private static JTextArea textArea(String text, boolean dim) {
        JTextArea t = new JTextArea(text);
        t.setEditable(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setOpaque(false);
        t.setFont(UIManager.getFont("Label.font"));
        if (dim) {
            t.setForeground(UIManager.getColor("Label.disabledForeground"));
        }
        t.setAlignmentX(Component.LEFT_ALIGNMENT);
        return t;
    }

    private static JPanel row() {
        JPanel r = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 2));
        r.setOpaque(false);
        r.setAlignmentX(Component.LEFT_ALIGNMENT);
        return r;
    }

    private static JButton smallButton(String text, Runnable r) {
        JButton b = new JButton(text);
        b.setMargin(new java.awt.Insets(1, 6, 1, 6));
        b.addActionListener(e -> r.run());
        return b;
    }

    private static void copy(String s) {
        Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(s), null);
        Pilot.status("Copilot Agent: copied to the clipboard.");
    }

    private void scrollToEnd() {
        transcript.revalidate();
        SwingUtilities.invokeLater(() -> {
            Rectangle r = new Rectangle(0, transcript.getHeight() - 1, 1, 1);
            transcript.scrollRectToVisible(r);
        });
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    /** Vertical list that follows the viewport's width (so text wraps). */
    private static final class Transcript extends JPanel implements Scrollable {
        Transcript() {
            setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
            setBorder(BorderFactory.createEmptyBorder(4, 2, 4, 2));
        }

        @Override
        public Component add(Component c) {
            Component r = super.add(c);
            super.add(Box.createVerticalStrut(2));
            return r;
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 16; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return Math.max(16, r.height - 32); }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }
}
