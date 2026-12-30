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
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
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
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ListSelectionModel;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.DefaultEditorKit;
import javax.swing.text.Document;
import javax.swing.text.JTextComponent;
import net.microrepair.jrnetbeanspilot.AgentProtocol.FileChange;
import net.microrepair.jrnetbeanspilot.AgentProtocol.PlanStep;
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
import org.openide.windows.WindowManager;

/**
 * Window > Copilot Agent: a chat with the Copilot app that knows the project. Each question carries the
 * working file and its related files; Copilot answers with complete files (or SEARCH/REPLACE edits) marked
 * with their paths; the plugin shows them for review, writes them, checks them (php -l, Blade), sends the
 * problems back, runs plans step by step, sends the files Copilot asks for, and can undo what it wrote.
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

    /** What a question is part of, so its answer is handled right. */
    private static final class Turn {
        final String request;
        final boolean agent;
        int needRound;
        int fixRound;
        PlanRun plan;      // set for a plan step

        Turn(String request, boolean agent) {
            this.request = request;
            this.agent = agent;
        }
    }

    /** A plan being carried out step by step. */
    private static final class PlanRun {
        final String request;
        final List<PlanStep> steps;
        int next;          // index of the next step to ask for
        JPanel card;       // where "Continue" goes

        PlanRun(String request, List<PlanStep> steps) {
            this.request = request;
            this.steps = steps;
        }
    }

    // context
    private ProjectContext ctx;
    private String working;
    private List<ProjectContext.Item> candidates = new ArrayList<>();
    private final Set<String> unticked = new LinkedHashSet<>();
    private final Set<String> added = new LinkedHashSet<>();
    // conversation
    private boolean newChatPending = true;
    private Path chatRoot;
    private final Map<String, Integer> sentHashes = new HashMap<>();
    private boolean running;
    // saved chat
    private final List<ChatStore.Entry> entries = new ArrayList<>();
    private Path chatFile;
    private String chatTitle = "";

    // UI
    private final JLabel contextLabel = new JLabel("Open a file of your project in the editor.");
    private final JCheckBox agentMode = new JCheckBox("Agent: Copilot may create and change files", true);
    private final JCheckBox planFirst = new JCheckBox("Plan first", false);
    private final Transcript transcript = new Transcript();
    private final JScrollPane transcriptScroll = new JScrollPane(transcript);
    private final JTextArea input = new JTextArea(3, 30);
    private final JButton send = new JButton("Send");
    private final JButton cancel = new JButton("Cancel");
    private final JButton newChat = new JButton("New chat");
    private final JLabel privacyLabel = new JLabel();
    /** 0.5.0: the Laravel tools (no AI; Copilot helps when it is on). */
    private final net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools laravel =
            new net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools(new Host());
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
        JButton more = new JButton("More ▾");
        more.addActionListener(e -> moreMenu().show(more, 0, more.getHeight()));
        JPanel top = new JPanel(new BorderLayout(4, 2));
        top.setBorder(BorderFactory.createEmptyBorder(4, 6, 4, 6));
        JPanel topButtons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 4, 0));
        topButtons.add(files);
        topButtons.add(more);
        top.add(contextLabel, BorderLayout.CENTER);
        top.add(topButtons, BorderLayout.EAST);
        JPanel modes = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        planFirst.setToolTipText("Copilot first answers with a plan (one step per file); then the plugin asks for each step");
        agentMode.addActionListener(e -> planFirst.setEnabled(agentMode.isSelected()));
        modes.add(agentMode);
        modes.add(Box.createHorizontalStrut(10));
        modes.add(planFirst);
        modes.add(Box.createHorizontalStrut(14));
        modes.add(privacyLabel);
        updatePrivacyLabel();
        top.add(modes, BorderLayout.SOUTH);
        add(top, BorderLayout.NORTH);

        transcriptScroll.getVerticalScrollBar().setUnitIncrement(16);
        transcriptScroll.setBorder(BorderFactory.createMatteBorder(1, 0, 1, 0, UIManager.getColor("Separator.foreground")));
        add(transcriptScroll, BorderLayout.CENTER);
        transcript.add(note("Ask about the file you are editing; its related files go along. Name other files with @, "
                + "e.g. @ProductController or @layouts.app. In Agent mode Copilot answers with files that you review before "
                + "anything is written; then the plugin checks them and can send the problems back."));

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
        cancel.addActionListener(e -> {
            Pilot.cancelRunning();
            laravel.cancel();
        });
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
        bottom.add(new JLabel("<html><small>Enter = send, Shift+Enter = new line, @name = add a file, /expert ... = the "
                + "Laravel experts (no AI)</small></html>"), BorderLayout.NORTH);
        add(bottom, BorderLayout.SOUTH);
        applyCopilotState(false);
    }

    // ------------------------------------------------------------------ 0.5.0: Copilot on/off, the Laravel tools

    /** Tools &gt; Options: Copilot was turned on or off. */
    public static void copilotSwitched() {
        TopComponent tc = WindowManager.getDefault().findTopComponent(ID);
        if (tc instanceof AgentTopComponent && tc.isOpened()) {
            ((AgentTopComponent) tc).applyCopilotState(true);
        }
    }

    /** With Copilot off the window is the Laravel tools' window: requests go to the experts, nothing to Copilot. */
    private void applyCopilotState(boolean tell) {
        boolean on = Settings.copilotEnabled();
        agentMode.setVisible(on);
        planFirst.setVisible(on);
        newChat.setVisible(on);
        privacyLabel.setVisible(on);
        setName(on ? "Copilot Agent" : "Laravel Tools");
        setToolTipText(on ? "Chat with the Copilot app about your project; it can create and change files"
                : "The Laravel tools (Copilot is off): Laravel experts, generators, docs and tests, no AI");
        if (tell) {
            transcript.add(note(on ? "Copilot is on: questions go to the Copilot app; /expert ... goes to the Laravel experts."
                    : "Copilot is off: nothing is sent to Copilot. What you type goes to the Laravel experts (for example: "
                    + "crud for products with name, price decimal); Tools > Laravel Tools has the other tools."));
            scrollToEnd();
        }
        revalidate();
        repaint();
    }

    /** The window (opened and shown) and its Laravel tools: for Tools &gt; Laravel Tools. EDT only. */
    public static net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools laravelTools() {
        return showWindow().laravel;
    }

    /** The Laravel tools' view of this window. */
    private final class Host implements net.microrepair.jrnetbeanspilot.laravel.ui.LaravelHost {
        @Override
        public Path root() {
            File f = editorFile();
            if (f != null) {
                return projectRoot(f);
            }
            return ctx == null ? null : ctx.root();
        }

        @Override
        public String editorRel(Path root) {
            File f = editorFile();
            if (f == null || root == null) {
                return "";
            }
            Path a = f.toPath().toAbsolutePath().normalize();
            return a.startsWith(root) ? root.relativize(a).toString().replace('\\', '/') : "";
        }

        @Override
        public String selection() {
            Pilot.Target t = Pilot.captureTarget();
            return t == null || t.selection == null ? "" : t.selection;
        }

        @Override
        public int caret() {
            JTextComponent c = EditorRegistry.lastFocusedComponent();
            return c == null ? -1 : c.getCaretPosition();
        }

        @Override
        public boolean busy() {
            return running || Pilot.isBusy();
        }

        @Override
        public void running(boolean on) {
            setRunning(on);
        }

        @Override
        public void user(String text) {
            addEntry("user", text, List.of());
            transcript.add(userCard(text));
            scrollToEnd();
        }

        @Override
        public void note(String text) {
            transcript.add(AgentTopComponent.note(text));
            scrollToEnd();
        }

        @Override
        public void status(String text) {
            Pilot.status(text);
        }

        @Override
        public void result(Path root, String who, String message, List<String> notes,
                List<net.microrepair.jrnetbeanspilot.laravel.expert.Change> changes, List<JComponent> extra) {
            laravelCard(root, who, message, notes, changes, null, extra);
        }

        @Override
        public void written(Path root, String who, String message, List<String> notes,
                net.microrepair.jrnetbeanspilot.laravel.ChangeJournal.Turn turn, List<JComponent> extra) {
            laravelCard(root, who, message, notes, List.of(), turn, extra);
        }

        @Override
        public boolean copilot() {
            return Settings.copilotEnabled();
        }

        @Override
        public net.microrepair.jrnetbeanspilot.laravel.expert.LaravelExpert.Ai expertAi() {
            return Settings.copilotEnabled() ? CopilotClient.expertAi() : null;
        }

        @Override
        public net.microrepair.jrnetbeanspilot.laravel.ChatClient copilotClient(String title) {
            return new CopilotClient(title);
        }

        @Override
        public void askCopilot(String request, boolean agent, List<String> files) {
            if (!Settings.copilotEnabled()) {
                note(Settings.COPILOT_OFF);
                return;
            }
            quick(request, agent, files);
        }

        @Override
        public List<String> filesIn(String text) {
            return ctx != null ? ctx.pathsInText(text) : projectFilesIn(text);
        }

        @Override
        public String php() {
            return Settings.phpExe();
        }
    }

    /** A card of the Laravel tools: the message, notes, the changes to review, Undo of written files, buttons. */
    private void laravelCard(Path root, String who, String message, List<String> notes,
            List<net.microrepair.jrnetbeanspilot.laravel.expert.Change> changes,
            net.microrepair.jrnetbeanspilot.laravel.ChangeJournal.Turn written, List<JComponent> extra) {
        JPanel c = card(new Color(0xd9, 0x48, 0x2b), who);
        c.add(textArea(message, false));
        boolean noMigrations = net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.enabled(root);
        if (noMigrations && changes.stream().anyMatch(ch -> net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.isMigration(ch.path))) {
            c.add(textArea("- No migrations mode: the migration files are turned into SQL scripts (database/sql/) when you "
                    + "review; nothing is run on the database.", true));
        }
        for (String n : notes) {
            c.add(textArea("- " + (noMigrations ? net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.note(n) : n), true));
        }
        JPanel actions = row();
        if (!changes.isEmpty()) {
            List<AgentChanges.Item> items = new ArrayList<>();
            for (net.microrepair.jrnetbeanspilot.laravel.expert.Change ch : changes) {
                int dot = ch.path.lastIndexOf('.');
                AgentChanges.Item it = new AgentChanges.Item(ch.path, ch.after, dot < 0 ? "" : ch.path.substring(dot + 1),
                        false);
                it.oldContent = ch.create ? null : ch.before;
                it.note = ch.why;
                it.selected = true;
                items.add(it);
            }
            JButton review = new JButton("Review and apply " + items.size() + " change" + (items.size() == 1 ? "" : "s")
                    + "...");
            review.addActionListener(e -> reviewAndApply(root, items, actions, review, new Turn(who, true)));
            actions.add(review);
        }
        if (written != null && !written.paths().isEmpty()) {
            AgentChanges.Undo u = new AgentChanges.Undo(root);
            for (String rel : written.paths()) {
                u.before.put(rel, written.created(rel) ? null : written.before(rel));
            }
            JLabel done = new JLabel("<html>" + esc("Wrote " + u.count() + " file" + (u.count() == 1 ? "" : "s") + ".")
                    + "</html>");
            actions.add(done);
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
            actions.add(undo);
        }
        for (JComponent x : extra) {
            actions.add(x);
        }
        c.add(actions);
        transcript.add(c);
        addEntry("assistant", who + ":\n" + message, List.of());
        scrollToEnd();
    }

    private JPopupMenu moreMenu() {
        JPopupMenu m = new JPopupMenu();
        m.add(item("Refresh related files", () -> refreshContext(true)));
        m.add(item("Project notes (.jrpilot/notes.md)", this::openNotes));
        m.add(item("Saved chats...", this::openChats));
        javax.swing.JMenu lx = new javax.swing.JMenu("Laravel tools");
        lx.add(item("Review this file", () -> laravel.expert("Review this file", "/expert review this file", true, null, null)));
        lx.add(item("Review the project", () -> laravel.expert("Review the project", "/expert review the project", true,
                null, null)));
        lx.add(item("Apply the automatic fixes to this file", () -> laravel.expert("Improve this file",
                "/expert improve this file", true, null, null)));
        lx.add(item("Find wrong route and view names", () -> laravel.expert("Check the route and view names",
                "/expert check the route and view names", true, null, null)));
        lx.add(item("Version and upgrade check", () -> laravel.expert("Version and upgrade check", "/expert upgrade", true,
                null, null)));
        lx.addSeparator();
        lx.add(item("Generate from a database table...", laravel::fromTable));
        lx.add(item("More generators...", laravel::moreGenerators));
        lx.add(item("Duplicate a tab...", laravel::duplicateTab));
        lx.add(item("Duplicate a page / form...", laravel::duplicatePage));
        lx.add(item("Style a page, form or module...", () -> laravel.style("")));
        lx.add(item("Form from PDF/DOCX...", laravel::formFromDocument));
        lx.addSeparator();
        lx.add(item("Fix the last Laravel error...", laravel::fixLastError));
        lx.add(item("Run the tests", laravel::runTests));
        lx.add(item("Laravel docs (offline)...", laravel::docs));
        m.add(lx);
        if (Settings.copilotEnabled()) {
            m.addSeparator();
            m.add(item("Git: review my uncommitted changes", this::gitReview));
            m.add(item("Git: write a commit message and commit...", this::gitCommit));
        }
        return m;
    }

    private static JMenuItem item(String text, Runnable r) {
        JMenuItem i = new JMenuItem(text);
        i.addActionListener(e -> r.run());
        return i;
    }

    private void updatePrivacyLabel() {
        boolean on = Settings.privacyActive();
        privacyLabel.setText(on ? "<html><small><b>Privacy filter on</b></small></html>" : "<html><small>Privacy filter off</small></html>");
        privacyLabel.setForeground(on ? new Color(0x2e, 0x7d, 0x32) : UIManager.getColor("Label.disabledForeground"));
        privacyLabel.setToolTipText(on
                ? "Only code is sent: data files (CSV, SQL dumps, logs, .env, storage...) are left out and e-mails, phones, SSNs,"
                        + " card numbers, Medicare ids, keys/passwords, patient fields and your private words are replaced by"
                        + " placeholders, put back in the answer on this PC. Tools > Options > Miscellaneous > Copilot App."
                : "Questions are sent as they are. Turn the filter on in Tools > Options > Miscellaneous > Copilot App.");
    }

    @Override
    protected void componentOpened() {
        EditorRegistry.addPropertyChangeListener(editorListener);
        Pilot.privacyListener = summary -> SwingUtilities.invokeLater(() -> {
            transcript.add(note("Privacy filter: " + summary + ". Placeholders are put back in the answer on this PC."));
            scrollToEnd();
        });
        refreshContext(false);
    }

    @Override
    protected void componentClosed() {
        EditorRegistry.removePropertyChangeListener(editorListener);
        Pilot.privacyListener = null;
    }

    @Override
    protected void componentActivated() {
        updatePrivacyLabel();
        input.requestFocusInWindow();
    }

    // ------------------------------------------------------------------ entry points for the editor actions

    /** The window (opened and shown). EDT only. */
    static AgentTopComponent showWindow() {
        TopComponent tc = WindowManager.getDefault().findTopComponent(ID);
        AgentTopComponent a = tc instanceof AgentTopComponent ? (AgentTopComponent) tc : new AgentTopComponent();
        if (!a.isOpened()) {
            a.open();
        }
        a.requestVisible();
        return a;
    }

    /**
     * Ask from an editor action (Explain, Add comments, Fix...). {@code extraFiles}: project files to add for
     * this question (e.g. named in an error). EDT only.
     */
    public static void quick(String request, boolean agent, List<String> extraFiles) {
        AgentTopComponent a = showWindow();
        File f = editorFile();
        if (f == null) {
            a.submit(request, request, agent, false, extraFiles, null);
            return;
        }
        // make sure the context is the editor's file before asking
        RP.post(() -> {
            a.loadContext(f, false);
            SwingUtilities.invokeLater(() -> a.submit(request, request, agent, false, extraFiles, null));
        });
    }

    /** Project files named in {@code text} (error message, stack trace), for the editor's project. */
    public static List<String> projectFilesIn(String text) {
        File f = editorFile();
        if (f == null) {
            return List.of();
        }
        ProjectContext c = new ProjectContext(projectRoot(f));
        return c.pathsInText(text);
    }

    /** php -l of the editor's file: null = fine or not PHP. Not on the EDT. */
    public static String lintEditorFile() {
        File f = editorFile();
        return f == null ? null : DevTools.phpLint(Settings.phpExe(), f.toPath());
    }

    // ------------------------------------------------------------------ context

    static File editorFile() {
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

    static Path projectRoot(File f) {
        FileObject fo = FileUtil.toFileObject(f);
        if (fo != null) {
            Project p = FileOwnerQuery.getOwner(fo);
            if (p != null) {
                File d = FileUtil.toFile(p.getProjectDirectory());
                if (d != null) {
                    return d.toPath().toAbsolutePath().normalize();
                }
            }
        }
        return ProjectContext.findRoot(f.toPath()).toAbsolutePath().normalize();
    }

    private void refreshContext(boolean force) {
        File f = editorFile();
        if (f == null) {
            return;
        }
        RP.post(() -> loadContext(f, force));
    }

    /** Find the working file and its related files. Not on the EDT; UI updated later. */
    private void loadContext(File f, boolean force) {
        Path root = projectRoot(f);
        ProjectContext c = ctx != null && ctx.root().equals(root) && !force ? ctx : new ProjectContext(root);
        String rel = c.relative(f.toPath());
        if (rel == null || (!force && c == ctx && rel.equals(working))) {
            return;
        }
        List<ProjectContext.Item> found = c.related(rel, Math.max(Settings.maxRelatedFiles(), 1) * 3);
        Runnable apply = () -> {
            boolean fileChanged = !rel.equals(working);
            ctx = c;
            working = rel;
            candidates = found;
            if (fileChanged) {
                unticked.clear();
                for (int k = Settings.maxRelatedFiles(); k < candidates.size(); k++) {
                    unticked.add(candidates.get(k).path);
                }
            }
            updateContextLabel();
        };
        try {
            SwingUtilities.invokeAndWait(apply);
        } catch (Exception e) {
            SwingUtilities.invokeLater(apply);
        }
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
                + String.format("%,d", Settings.contextBudget()) + " characters are only named; Copilot can ask for them."
                + (ctx.isLaravel() ? "<br>Laravel facts (table columns, .env names, routes): Tools &gt; Options &gt; Copilot App." : "")
                + "</html>"), BorderLayout.NORTH);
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
        if (request.isEmpty()) {
            return;
        }
        boolean copilot = Settings.copilotEnabled();
        boolean expertCommand = request.matches("(?is)^/expert\\b.*");
        if (!copilot || expertCommand) {
            // the Laravel experts (no AI): always for "/expert ...", and for everything while Copilot is off
            if (running || Pilot.isBusy()) {
                Pilot.status("Wait until the running question or tool is done.");
                return;
            }
            input.setText("");
            laravel.expert(request, request, !copilot || agentMode.isSelected(), null, null);
            return;
        }
        if (agentMode.isSelected() && !planFirst.isSelected() && Settings.templatesFirst() && !running && !Pilot.isBusy()
                && net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.isLaravel(new Host().root())) {
            // a Laravel template makes it without AI when it can (CRUD, field, relationship...); else Copilot
            input.setText("");
            laravel.expert(request, request, true, net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools.TEMPLATE_KINDS,
                    made -> {
                        if (!made) {
                            submit(request, request, true, false, List.of(), null);
                        }
                    });
            return;
        }
        if (submit(request, request, agentMode.isSelected(), agentMode.isSelected() && planFirst.isSelected(), List.of(), null)) {
            input.setText("");
        }
    }

    /**
     * Send a question. {@code shown} goes into the transcript; {@code request} to Copilot (plus
     * {@code extraText} when given). {@code extraFiles} are sent along this time. False when busy.
     */
    private boolean submit(String shown, String request, boolean agent, boolean plan, List<String> extraFiles, String extraText) {
        if (running || Pilot.isBusy()) {
            Pilot.status("Copilot App: a question is already running.");
            return false;
        }
        Pilot.Target target = Pilot.captureTarget();
        String selection = target != null && Settings.includeSelection() && working != null
                && working.endsWith(target.fileName) ? target.selection : "";
        addEntry("user", shown, List.of());
        transcript.add(userCard(shown));
        scrollToEnd();
        setRunning(true);
        RP.post(() -> {
            List<String> extra = new ArrayList<>(extraFiles == null ? List.of() : extraFiles);
            List<String> notFound = new ArrayList<>();
            if (ctx != null) {
                for (String m : ProjectContext.mentions(request)) {
                    String p = ctx.resolveMention(m);
                    if (p != null) {
                        extra.add(p);
                    } else {
                        notFound.add("@" + m);
                    }
                }
            }
            String fullRequest = request + (extraText == null || extraText.isBlank() ? "" : "\n\n" + extraText)
                    + (plan ? "\n\n" + AgentProtocol.planInstruction() : "");
            String prompt = buildPrompt(fullRequest, selection, agent, extra);
            SwingUtilities.invokeLater(() -> {
                if (!extra.isEmpty() || !notFound.isEmpty()) {
                    transcript.add(note((extra.isEmpty() ? "" : "Also sent: " + String.join(", ", new LinkedHashSet<>(extra)) + ". ")
                            + (notFound.isEmpty() ? "" : "Not found (or not unique): " + String.join(", ", notFound) + ".")));
                }
                ask(prompt, new Turn(request, agent));
            });
        });
        return true;
    }

    /** First question of a chat: project, notes, facts, files, rules; later: only new/changed files. */
    private String buildPrompt(String request, String selection, boolean agent, List<String> extra) {
        if (ctx == null || working == null) {
            return agent ? AgentProtocol.rules("") + "\n\nMY REQUEST:\n" + request : request;
        }
        int budget = Settings.contextBudget();
        boolean fresh = newChatPending || chatRoot == null || !chatRoot.equals(ctx.root());
        List<ProjectContext.Item> items = new ArrayList<>();
        for (String e : new LinkedHashSet<>(extra)) {
            if (ctx.exists(e) && !e.equals(working)) {
                items.add(new ProjectContext.Item(e, "named by me", 1, ctx.size(e)));
            }
        }
        for (ProjectContext.Item it : chosen()) {
            if (items.stream().noneMatch(i -> i.path.equals(it.path))) {
                items.add(it);
            }
        }
        if (fresh) {
            sentHashes.clear();
            chatRoot = ctx.root();
            String tree = Settings.treeChars() > 0 ? ctx.tree(Settings.treeChars()) : "";
            String notes = ctx.notes();
            String facts = "";
            if (ctx.isLaravel()) {
                String routes = "";
                if (Settings.laravelRoutes()) {
                    routes = DevTools.artisanRoutes(Settings.phpExe(), ctx.root());
                    if (routes.startsWith("!")) {
                        Pilot.log("Agent: route:list failed: " + routes.substring(1));
                        routes = "";
                    }
                }
                List<String> focus = new ArrayList<>();
                focus.add(working);
                items.forEach(i -> focus.add(i.path));
                facts = ctx.laravelFacts(focus, Settings.laravelColumns(), Settings.laravelEnv(), routes, Math.max(800, budget / 5));
            }
            int left = Math.max(1000, budget - tree.length() - notes.length() - facts.length());
            ProjectContext.Packed p = ctx.pack(working, items, left);
            remember(p.files);
            return AgentProtocol.buildPrompt(ctx.root().getFileName().toString(), ctx.framework(), working, tree, notes, facts,
                    p.files, p.omitted, selection, request, agent);
        }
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
            if (!f.truncated && ctx != null) {
                sentHashes.put(f.path, ctx.readFull(f.path).hashCode());
            }
        }
    }

    private void ask(String prompt, Turn turn) {
        boolean nc = newChatPending;
        boolean first = turn.needRound == 0 && turn.fixRound == 0 && turn.plan == null;
        boolean[] answered = {false};
        Runnable forget = () -> {
            if (first) {
                chatRoot = null;
                sentHashes.clear();
                newChatPending = nc;
            }
        };
        String title = turn.plan != null ? "Plan step" : turn.fixRound > 0 ? "Asking Copilot to fix the problems"
                : turn.needRound > 0 ? "Sending the files Copilot asked for" : "Asking Copilot";
        setRunning(true);
        boolean started = Pilot.askForAgent(title, prompt, nc,
                a -> {
                    answered[0] = true;
                    newChatPending = false;
                    handleAnswer(a, turn);
                },
                () -> {
                    if (!answered[0]) {
                        forget.run();
                        transcript.add(note("No answer (see Window > Output > Copilot App)."));
                        if (turn.plan != null) {
                            pausePlan(turn.plan, "The plan stopped at step " + (turn.plan.next) + ".");
                        }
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

    private void handleAnswer(Pilot.Answer a, Turn turn) {
        addEntry("copilot", a.text, a.blocks);
        Reply reply = AgentProtocol.parse(a.text, a.blocks);
        CardResult card = copilotCard(reply, turn);
        transcript.add(card.panel);
        scrollToEnd();
        if (turn.agent && !reply.needFiles.isEmpty() && turn.needRound < Settings.maxNeedRounds()
                && "always".equals(Settings.sendNeededFiles())) {
            SwingUtilities.invokeLater(() -> sendNeeded(reply.needFiles, turn));
            return;
        }
        if (turn.plan != null) {
            // a plan step: review its changes right away, then go on
            if (card.review != null) {
                SwingUtilities.invokeLater(() -> card.review.doClick());
            } else if (reply.needFiles.isEmpty()) {
                pausePlan(turn.plan, "Step " + turn.plan.next + " gave no file changes.");
            }
            return;
        }
        if (turn.agent && !reply.plan.isEmpty() && reply.withPath().isEmpty()) {
            // the answer is a plan: offer to run it (the card has the checklist)
            return;
        }
    }

    private void sendNeeded(List<String> paths, Turn prev) {
        if (ctx == null || running || Pilot.isBusy()) {
            return;
        }
        Turn turn = new Turn(prev.request, prev.agent);
        turn.needRound = prev.needRound + 1;
        turn.fixRound = prev.fixRound;
        turn.plan = prev.plan;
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
            String prompt = AgentProtocol.buildNeedReply(files, missing, turn.request);
            SwingUtilities.invokeLater(() -> ask(prompt, turn));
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
            chatRoot = null;
            sentHashes.clear();
            entries.clear();
            chatFile = null;
            chatTitle = "";
            transcript.removeAll();
            transcript.add(note("New chat started" + " in the Copilot app" + ". The next question sends the project files again."));
            scrollToEnd();
        });
    }

    private void setRunning(boolean r) {
        running = r;
        send.setEnabled(!r);
        newChat.setEnabled(!r);
        cancel.setEnabled(r);
    }

    // ------------------------------------------------------------------ plans

    private void runPlan(PlanRun run) {
        if (run.next >= run.steps.size()) {
            transcript.add(note("Plan finished: all " + run.steps.size() + " steps done."));
            scrollToEnd();
            return;
        }
        if (running || Pilot.isBusy()) {
            return;
        }
        PlanStep step = run.steps.get(run.next);
        run.next++;
        transcript.add(note("Plan step " + step.number + " of " + run.steps.size() + ": [" + step.action + "] " + step.path
                + (step.description.isEmpty() ? "" : " - " + step.description)));
        scrollToEnd();
        setRunning(true);
        RP.post(() -> {
            List<SentFile> files = new ArrayList<>();
            if (ctx != null && ctx.exists(step.path)) {
                files.add(new SentFile(step.path, "current content", ctx.readFull(step.path), false));
                remember(files);
            }
            int total = run.steps.size();
            String prompt = AgentProtocol.buildStep(step, total, files, run.request);
            SwingUtilities.invokeLater(() -> {
                Turn t = new Turn(run.request, true);
                t.plan = run;
                ask(prompt, t);
            });
        });
    }

    private void pausePlan(PlanRun run, String why) {
        if (run.next >= run.steps.size()) {
            transcript.add(note(why + " That was the last step."));
            return;
        }
        JPanel row = row();
        row.add(new JLabel("<html>" + esc(why) + "</html>"));
        PlanStep nextStep = run.steps.get(run.next);
        JButton cont = new JButton("Continue with step " + nextStep.number);
        cont.addActionListener(e -> {
            cont.setEnabled(false);
            runPlan(run);
        });
        JButton skip = new JButton("Skip it");
        skip.addActionListener(e -> {
            skip.setEnabled(false);
            cont.setEnabled(false);
            run.next++;
            if (run.next < run.steps.size()) {
                pausePlan(run, "Skipped step " + nextStep.number + ".");
            } else {
                transcript.add(note("Plan finished."));
            }
            scrollToEnd();
        });
        row.add(cont);
        row.add(skip);
        JPanel c = card(new Color(0x88, 0x88, 0x88), "Plan");
        c.add(row);
        transcript.add(c);
        scrollToEnd();
    }

    // ------------------------------------------------------------------ apply, check, fix

    private void reviewAndApply(Path root, List<AgentChanges.Item> items, JPanel actions, JButton review, Turn turn) {
        if (needsSqlScripts(root, items)) {
            // 0.19.0 no migrations mode: the migrations become SQL scripts first (Laravel's pretend mode runs nothing)
            review.setEnabled(false);
            Pilot.status("No migrations mode: making the SQL scripts ...");
            String php = Settings.phpExe();
            RP.post(() -> {
                List<String> problems = toSqlScripts(root, items, php);
                SwingUtilities.invokeLater(() -> {
                    sqlConverted.add(items);
                    review.setEnabled(true);
                    if (!problems.isEmpty()) {
                        transcript.add(note(String.join("\n", problems)));
                        scrollToEnd();
                    }
                    reviewAndApply(root, items, actions, review, turn);
                });
            });
            return;
        }
        for (AgentChanges.Item it : items) {
            if (it.path != null && !it.path.isEmpty() && ctx != null && ctx.root().equals(root)) {
                it.oldContent = ctx.exists(it.path) ? ctx.readFull(it.path) : null;
                AgentChanges.computeEdit(it);
            }
        }
        if (!AgentChanges.review(items, turn.request.startsWith("Laravel") || turn.request.startsWith("Duplicate")
                || turn.request.startsWith("Generate") || turn.request.startsWith("Customize") ? turn.request
                : "Copilot's changes")) {
            if (turn.plan != null) {
                pausePlan(turn.plan, "Step " + turn.plan.next + " was not applied.");
            }
            return;
        }
        review.setEnabled(false);
        RP.post(() -> {
            String checkpoint = null;
            if (Settings.gitCheckpoint() && DevTools.isGitRepo(root)) {
                checkpoint = DevTools.gitCheckpoint(root, "jrnetbeanspilot checkpoint before applying: " + shorten(turn.request, 60));
            }
            AgentChanges.Undo u = AgentChanges.apply(root, items);
            List<String> written = new ArrayList<>();
            for (AgentChanges.Item it : items) {
                if (it.selected && !it.delete && u.before.containsKey(it.path)) {
                    written.add(it.path);
                }
            }
            List<String> problems = Settings.checkAfterApply() ? DevTools.check(Settings.phpExe(), root, written) : List.of();
            String cp = checkpoint;
            SwingUtilities.invokeLater(() -> afterApply(root, items, u, written, problems, cp, actions, review, turn));
        });
    }

    /** 0.19.0: the item lists already turned into SQL scripts (each list once). */
    private final Set<List<AgentChanges.Item>> sqlConverted = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    /** True when the project is in no migrations mode and the changes make new migration files. */
    private boolean needsSqlScripts(Path root, List<AgentChanges.Item> items) {
        if (root == null || sqlConverted.contains(items)
                || !net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.enabled(root)) {
            return false;
        }
        return items.stream().anyMatch(it -> newMigration(root, it));
    }

    static boolean newMigration(Path root, AgentChanges.Item it) {
        return !it.delete && it.edits == null && it.path != null
                && net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.isMigration(it.path)
                && !Files.exists(root.resolve(it.path));
    }

    /**
     * Replaces each new migration by its SQL script (database/sql/). A migration that cannot be turned into SQL is
     * kept but unticked, with the reason. Returns the problems to show. Runs off the Swing thread.
     */
    static List<String> toSqlScripts(Path root, List<AgentChanges.Item> items, String php) {
        List<String> problems = new ArrayList<>();
        for (int i = 0; i < items.size(); i++) {
            AgentChanges.Item it = items.get(i);
            if (!newMigration(root, it)) {
                continue;
            }
            try {
                net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.Translation t =
                        net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.translate(root, php, it.newContent,
                                new net.microrepair.jrnetbeanspilot.laravel.CommandRunner(), 120);
                String sqlPath = net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.scriptPath(it.path);
                AgentChanges.Item sql = new AgentChanges.Item(sqlPath,
                        net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.script(it.path, t), "sql", false);
                sql.selected = it.selected;
                sql.oldContent = Files.exists(root.resolve(sqlPath)) ? Files.readString(root.resolve(sqlPath)) : null;
                String why = net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.note(it.note);
                sql.note = (why == null || why.isBlank() ? "" : why + " - ") + "SQL script in place of the migration "
                        + it.path.substring(it.path.lastIndexOf('/') + 1) + " (no migrations mode; nothing is run on the database)";
                items.set(i, sql);
            } catch (Exception ex) {
                it.selected = false;
                it.note = "NOT turned into SQL (" + ex.getMessage() + "): left unticked; tick it only if you want this "
                        + "migration file.";
                problems.add("No migrations mode: " + it.path + " could not be turned into a SQL script (" + ex.getMessage()
                        + "). It is left unticked in the review.");
            }
        }
        return problems;
    }

    private void afterApply(Path root, List<AgentChanges.Item> items, AgentChanges.Undo u, List<String> written,
            List<String> problems, String checkpoint, JPanel actions, JButton review, Turn turn) {
        actions.remove(review);
        String msg = "Applied " + u.count() + " file" + (u.count() == 1 ? "" : "s") + ".";
        if (!u.problems.isEmpty()) {
            msg += " Problems: " + String.join("; ", u.problems);
        }
        if (checkpoint != null) {
            msg += checkpoint.startsWith("!") ? " (git checkpoint failed: " + checkpoint.substring(1) + ")" : " Git checkpoint: " + checkpoint + ".";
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
            List<Path> scripts = new ArrayList<>();
            for (String w : written) {
                if (w.replace('\\', '/').startsWith(net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.DIR) && w.endsWith(".sql")) {
                    scripts.add(root.resolve(w));
                }
            }
            if (!scripts.isEmpty()) {
                // 0.19.0: run the SQL scripts just written (asks first; one transaction per script)
                JButton runSql = new JButton("Run the SQL script" + (scripts.size() == 1 ? "" : "s") + " on the database...");
                runSql.addActionListener(e -> net.microrepair.jrnetbeanspilot.laravel.ui.SqlScriptRun.run(root, Settings.phpExe(),
                        scripts, text -> {
                            transcript.add(note(text));
                            scrollToEnd();
                        }));
                actions.add(runSql, 2);
            }
            String first = u.before.keySet().iterator().next();
            if (items.stream().noneMatch(i -> i.delete && first.equals(i.path))) {
                AgentChanges.open(root, first);
            }
        }
        actions.revalidate();
        actions.repaint();
        Pilot.log("Agent: " + msg + " " + String.join(", ", u.before.keySet()));

        if (!problems.isEmpty()) {
            showProblems(root, problems, written, turn);
            if (turn.plan != null) {
                pausePlan(turn.plan, "Fix the problems first, then continue.");
            }
            return;
        }
        if (Settings.checkAfterApply() && !written.isEmpty()) {
            transcript.add(note("Checked " + written.size() + " file(s): no problems found (php -l, Blade @if/@endif...)."));
            scrollToEnd();
        }
        if (turn.plan != null) {
            SwingUtilities.invokeLater(() -> runPlan(turn.plan));
        }
    }

    private void showProblems(Path root, List<String> problems, List<String> written, Turn turn) {
        JPanel c = card(new Color(0xc0, 0x39, 0x2b), "Check");
        c.add(textArea("Problems in the written files:\n" + String.join("\n", problems), false));
        JPanel row = row();
        boolean canAuto = "always".equals(Settings.sendProblems()) && turn.fixRound < Settings.maxFixRounds()
                && Settings.copilotEnabled();
        if (!"never".equals(Settings.sendProblems()) && Settings.copilotEnabled()) {
            JButton fix = new JButton("Ask Copilot to fix them");
            fix.addActionListener(e -> {
                fix.setEnabled(false);
                sendFix(root, problems, written, turn);
            });
            row.add(fix);
            if (canAuto) {
                fix.setEnabled(false);
                SwingUtilities.invokeLater(() -> sendFix(root, problems, written, turn));
            }
        }
        c.add(row);
        transcript.add(c);
        scrollToEnd();
    }

    private void sendFix(Path root, List<String> problems, List<String> written, Turn prev) {
        if (running || Pilot.isBusy()) {
            return;
        }
        Turn turn = new Turn(prev.request, true);
        turn.fixRound = prev.fixRound + 1;
        setRunning(true);
        RP.post(() -> {
            List<SentFile> files = new ArrayList<>();
            int left = Settings.contextBudget();
            for (String w : written) {
                if (problems.stream().noneMatch(p -> p.startsWith(w + ":"))) {
                    continue;
                }
                String t = ctx != null && ctx.root().equals(root) ? ctx.readFull(w) : "";
                if (t.length() > left) {
                    continue;
                }
                left -= t.length();
                files.add(new SentFile(w, "as it is now", t, false));
            }
            remember(files);
            String prompt = AgentProtocol.buildFix(String.join("\n", problems), files);
            SwingUtilities.invokeLater(() -> {
                transcript.add(note("Sending the problems to Copilot (fix round " + turn.fixRound + ")."));
                ask(prompt, turn);
            });
        });
    }

    // ------------------------------------------------------------------ notes, chats, git

    private void openNotes() {
        if (ctx == null) {
            Pilot.status("Copilot Agent: open a project file first.");
            return;
        }
        Path root = ctx.root();
        RP.post(() -> {
            Path f = root.resolve(ProjectContext.NOTES);
            try {
                if (!Files.exists(f)) {
                    Files.createDirectories(f.getParent());
                    Files.writeString(f, "# Project notes for Copilot\n\n"
                            + "Sent with the first question of every Copilot Agent chat. Write your conventions here, e.g.:\n\n"
                            + "- Laravel 11, PHP 8.3\n- Bootstrap 5 for the views, texts in Spanish\n- Controllers stay thin; logic goes in app/Services\n",
                            StandardCharsets.UTF_8);
                }
                FileUtil.toFileObject(root.toFile()).refresh();
                SwingUtilities.invokeLater(() -> AgentChanges.open(root, ProjectContext.NOTES));
            } catch (IOException e) {
                Pilot.status("Copilot Agent: could not create the notes: " + e.getMessage());
            }
        });
    }

    private void addToNotes(String text, JButton b) {
        if (ctx == null) {
            return;
        }
        Path root = ctx.root();
        b.setEnabled(false);
        RP.post(() -> {
            Path f = root.resolve(ProjectContext.NOTES);
            try {
                Files.createDirectories(f.getParent());
                String cur = Files.exists(f) ? Files.readString(f, StandardCharsets.UTF_8) : "# Project notes for Copilot\n";
                if (!cur.endsWith("\n")) {
                    cur += "\n";
                }
                Files.writeString(f, cur + "- " + text.strip() + "\n", StandardCharsets.UTF_8);
                FileObject rootFo = FileUtil.toFileObject(root.toFile());
                if (rootFo != null) {
                    rootFo.refresh();
                }
                SwingUtilities.invokeLater(() -> b.setText("Added to notes"));
            } catch (IOException e) {
                SwingUtilities.invokeLater(() -> {
                    b.setEnabled(true);
                    Pilot.status("Copilot Agent: " + e.getMessage());
                });
            }
        });
    }

    private void addEntry(String role, String text, List<Block> blocks) {
        entries.add(new ChatStore.Entry(role, text, blocks));
        if (!Settings.saveChats() || ctx == null) {
            return;
        }
        if (chatFile == null) {
            chatFile = new ChatStore(ChatStore.defaultBase(), ctx.root()).newFile();
        }
        if (chatTitle.isEmpty() && "user".equals(role)) {
            chatTitle = shorten(text.replaceAll("\\s+", " "), 80);
        }
        Path file = chatFile;
        Path root = ctx.root();
        String title = chatTitle;
        List<ChatStore.Entry> copy = new ArrayList<>(entries);
        RP.post(() -> {
            try {
                new ChatStore(ChatStore.defaultBase(), root).save(file, title, copy);
            } catch (IOException e) {
                Pilot.log("Agent: could not save the chat: " + e.getMessage());
            }
        });
    }

    private void openChats() {
        if (ctx == null) {
            Pilot.status("Copilot Agent: open a project file first.");
            return;
        }
        ChatStore store = new ChatStore(ChatStore.defaultBase(), ctx.root());
        List<ChatStore.Chat> chats = store.list();
        if (chats.isEmpty()) {
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message("No saved chats for this project yet."));
            return;
        }
        DefaultListModel<ChatStore.Chat> model = new DefaultListModel<>();
        chats.forEach(model::addElement);
        JList<ChatStore.Chat> list = new JList<>(model);
        list.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        list.setSelectedIndex(0);
        JScrollPane sp = new JScrollPane(list);
        sp.setPreferredSize(new Dimension(640, 300));
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        p.add(new JLabel("<html>Saved chats of <b>" + esc(ctx.root().getFileName().toString()) + "</b>. Opening one shows it again;"
                + " the next question sends the project files to Copilot again.</html>"), BorderLayout.NORTH);
        p.add(sp, BorderLayout.CENTER);
        Object open = "Open";
        Object delete = "Delete";
        DialogDescriptor dd = new DialogDescriptor(p, "Saved chats", true, new Object[]{open, delete, DialogDescriptor.CANCEL_OPTION},
                open, DialogDescriptor.DEFAULT_ALIGN, null, null);
        Object r = DialogDisplayer.getDefault().notify(dd);
        ChatStore.Chat sel = list.getSelectedValue();
        if (sel == null) {
            return;
        }
        if (r == delete) {
            try {
                store.delete(sel);
                if (sel.file.equals(chatFile)) {
                    chatFile = null;
                }
            } catch (IOException e) {
                Pilot.status("Copilot Agent: " + e.getMessage());
            }
            return;
        }
        if (r != open || running) {
            return;
        }
        transcript.removeAll();
        entries.clear();
        entries.addAll(sel.entries);
        chatFile = sel.file;
        chatTitle = sel.title;
        chatRoot = null;          // Copilot does not have this chat's files: send them again
        sentHashes.clear();
        String lastRequest = "";
        transcript.add(note("Saved chat from " + sel.created + "."));
        for (ChatStore.Entry e : sel.entries) {
            if ("user".equals(e.role)) {
                lastRequest = e.text;
                transcript.add(userCard(e.text));
            } else if ("copilot".equals(e.role)) {
                transcript.add(copilotCard(AgentProtocol.parse(e.text, e.blocks), new Turn(lastRequest, true)).panel);
            }
        }
        scrollToEnd();
    }

    private void gitReview() {
        if (ctx == null || !DevTools.isGitRepo(ctx.root())) {
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message("This project is not a git repository."));
            return;
        }
        Path root = ctx.root();
        RP.post(() -> {
            String diff = DevTools.gitDiff(root, Settings.contextBudget());
            SwingUtilities.invokeLater(() -> {
                if (diff.startsWith("!") || diff.isBlank()) {
                    DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(
                            diff.isBlank() ? "No uncommitted changes." : "git diff failed: " + diff.substring(1)));
                    return;
                }
                String fence = diff.contains("```") ? "~~~~" : "```";
                submit("Review my uncommitted changes (git diff)",
                        "Review my uncommitted changes below: point out bugs, security problems, missing validation and"
                        + " improvements, file by file. If something should be fixed, give the fix following the rules.",
                        true, false, List.of(), "My uncommitted changes:\n" + fence + "diff\n" + diff + "\n" + fence);
            });
        });
    }

    private void gitCommit() {
        if (ctx == null || !DevTools.isGitRepo(ctx.root())) {
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message("This project is not a git repository."));
            return;
        }
        if (running || Pilot.isBusy()) {
            return;
        }
        Path root = ctx.root();
        setRunning(true);
        RP.post(() -> {
            String diff = DevTools.gitDiff(root, Math.min(Settings.contextBudget(), 15000));
            SwingUtilities.invokeLater(() -> {
                setRunning(false);
                if (diff.startsWith("!") || diff.isBlank()) {
                    DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(
                            diff.isBlank() ? "Nothing to commit." : "git diff failed: " + diff.substring(1)));
                    return;
                }
                String fence = diff.contains("```") ? "~~~~" : "```";
                String prompt = "Write a git commit message for the changes below: a summary line of at most 72 characters,"
                        + " a blank line, then a few short bullet points. Answer with the message only, inside one code block.\n\n"
                        + fence + "diff\n" + diff + "\n" + fence;
                transcript.add(userCard("Write a commit message for my changes"));
                scrollToEnd();
                setRunning(true);
                Pilot.askForAgent("Writing a commit message", prompt, newChatPending, a -> {
                    newChatPending = false;
                    String msg = a.blocks.isEmpty() ? a.text.strip() : a.blocks.get(0).code.strip();
                    confirmCommit(root, msg);
                }, () -> setRunning(false));
            });
        });
    }

    private void confirmCommit(Path root, String message) {
        JTextArea ta = new JTextArea(message, 10, 70);
        ta.setFont(new Font(Font.MONOSPACED, Font.PLAIN, ta.getFont().getSize()));
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        p.add(new JLabel("<html>Edit the message if you like. <b>Commit</b> runs <code>git add -A</code> and"
                + " <code>git commit</code> with your own git name.</html>"), BorderLayout.NORTH);
        p.add(new JScrollPane(ta), BorderLayout.CENTER);
        Object commit = "Commit";
        DialogDescriptor dd = new DialogDescriptor(p, "Commit", true, new Object[]{commit, DialogDescriptor.CANCEL_OPTION},
                commit, DialogDescriptor.DEFAULT_ALIGN, null, null);
        if (DialogDisplayer.getDefault().notify(dd) != commit || ta.getText().isBlank()) {
            transcript.add(note("Commit cancelled."));
            return;
        }
        String msg = ta.getText();
        RP.post(() -> {
            DevTools.Result r = DevTools.gitCommit(root, msg);
            SwingUtilities.invokeLater(() -> {
                transcript.add(note(r.ok() ? "Committed: " + firstLine(r.output) : "git commit failed: " + r.output));
                scrollToEnd();
            });
        });
    }

    // ------------------------------------------------------------------ transcript cards

    private static final class CardResult {
        JPanel panel;
        JButton review;
    }

    private JComponent userCard(String text) {
        JPanel p = card(new Color(0x2f, 0x6f, 0xd0), "You");
        p.add(textArea(text, false));
        return p;
    }

    private CardResult copilotCard(Reply reply, Turn turn) {
        CardResult res = new CardResult();
        JPanel p = card(new Color(0x7a, 0x4f, 0xd6), "Copilot");
        res.panel = p;
        if (!reply.explanation.isBlank()) {
            p.add(textArea(reply.explanation, false));
        }
        // a plan: checklist + Run
        if (!reply.plan.isEmpty() && reply.withPath().isEmpty()) {
            List<JCheckBox> boxes = new ArrayList<>();
            for (PlanStep s : reply.plan) {
                JCheckBox cb = new JCheckBox("<html>" + s.number + ". <b>[" + esc(s.action) + "]</b> " + esc(s.path)
                        + (s.description.isEmpty() ? "" : " - " + esc(s.description)) + "</html>", true);
                cb.setOpaque(false);
                cb.setAlignmentX(Component.LEFT_ALIGNMENT);
                boxes.add(cb);
                p.add(cb);
            }
            JPanel row = row();
            JButton run = new JButton("Run the plan");
            run.setToolTipText("Asks Copilot for each ticked step in turn; you review each step's files");
            run.addActionListener(e -> {
                List<PlanStep> chosenSteps = new ArrayList<>();
                for (int k = 0; k < boxes.size(); k++) {
                    if (boxes.get(k).isSelected()) {
                        PlanStep s = reply.plan.get(k);
                        chosenSteps.add(new PlanStep(chosenSteps.size() + 1, s.action, s.path, s.description));
                    }
                }
                if (chosenSteps.isEmpty()) {
                    return;
                }
                run.setEnabled(false);
                boxes.forEach(b -> b.setEnabled(false));
                runPlan(new PlanRun(turn.request, chosenSteps));
            });
            row.add(run);
            p.add(row);
        }
        for (FileChange c : reply.changes) {
            p.add(blockView(c));
        }
        for (String cmd : reply.commands) {
            JPanel row = row();
            row.add(new JLabel("<html>Run in a terminal: <code>" + esc(cmd) + "</code></html>"));
            row.add(smallButton("Copy", () -> copy(cmd)));
            p.add(row);
        }
        for (String r : reply.remember) {
            JPanel row = row();
            row.add(new JLabel("<html>Copilot suggests a project note: <i>" + esc(r) + "</i></html>"));
            JButton add = new JButton("Add to notes");
            add.addActionListener(e -> addToNotes(r, add));
            row.add(add);
            p.add(row);
        }
        List<AgentChanges.Item> items = ctx == null ? List.of() : AgentChanges.prepare(ctx, reply);
        JPanel actions = row();
        if (!items.isEmpty() && ctx != null) {
            Path root = ctx.root();
            JButton review = new JButton("Review and apply " + items.size() + " change" + (items.size() == 1 ? "" : "s") + "...");
            review.addActionListener(e -> reviewAndApply(root, items, actions, review, turn));
            actions.add(review);
            res.review = review;
        }
        if (!reply.needFiles.isEmpty()) {
            boolean auto = "always".equals(Settings.sendNeededFiles()) && turn.needRound < Settings.maxNeedRounds();
            actions.add(new JLabel("<html>Copilot asks for: " + esc(String.join(", ", reply.needFiles)) + "</html>"));
            if (!auto && !"never".equals(Settings.sendNeededFiles())) {
                JButton sendThem = new JButton("Send " + reply.needFiles.size() + " file" + (reply.needFiles.size() == 1 ? "" : "s"));
                sendThem.addActionListener(e -> {
                    sendThem.setEnabled(false);
                    sendNeeded(reply.needFiles, turn);
                });
                actions.add(sendThem);
            }
        }
        if (actions.getComponentCount() > 0) {
            p.add(actions);
        }
        return res;
    }

    private JComponent blockView(FileChange c) {
        JPanel box = new JPanel(new BorderLayout(0, 2));
        box.setOpaque(false);
        box.setBorder(BorderFactory.createEmptyBorder(4, 0, 4, 0));
        box.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel head = row();
        String what;
        String shownCode;
        if (c.isEdit()) {
            what = "<b>" + esc(c.path == null ? "(no file)" : c.path) + "</b> - edit, " + c.edits.size() + " change"
                    + (c.edits.size() == 1 ? "" : "s");
            StringBuilder b = new StringBuilder();
            for (AgentProtocol.Edit e : c.edits) {
                b.append("<<<<<<< SEARCH\n").append(e.search).append("\n=======\n").append(e.replace).append("\n>>>>>>> REPLACE\n");
            }
            shownCode = b.toString();
        } else if (c.path != null) {
            boolean exists = ctx != null && ctx.exists(c.path);
            what = "<b>" + esc(c.path) + "</b> - " + (exists ? "update" : "new file") + ", " + c.lineCount() + " lines";
            shownCode = c.content;
        } else {
            what = "<b>" + esc(c.language.isEmpty() ? "code" : c.language) + "</b> - " + c.lineCount() + " lines (no file given)";
            shownCode = c.content;
        }
        head.add(new JLabel("<html>" + what + "</html>"));
        if (!c.isEdit()) {
            head.add(smallButton("Insert at cursor", () -> Pilot.insert(Pilot.captureTarget(), new Block(c.language, c.content))));
        }
        head.add(smallButton("Copy", () -> copy(shownCode)));
        if (c.path != null && ctx != null && ctx.exists(c.path)) {
            Path root = ctx.root();
            head.add(smallButton("Open", () -> AgentChanges.open(root, c.path)));
        }
        box.add(head, BorderLayout.NORTH);
        JTextArea code = new JTextArea(shownCode);
        code.setEditable(false);
        code.setFont(new Font(Font.MONOSPACED, Font.PLAIN, code.getFont().getSize()));
        code.setRows(Math.min(10, Math.max(2, shownCode.split("\n", -1).length)));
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
        transcript.repaint();
        SwingUtilities.invokeLater(() -> transcript.scrollRectToVisible(new Rectangle(0, transcript.getHeight() - 1, 1, 1)));
    }

    private static String shorten(String s, int n) {
        return s.length() <= n ? s : s.substring(0, n - 3) + "...";
    }

    private static String firstLine(String s) {
        int nl = s.indexOf('\n');
        return nl < 0 ? s : s.substring(0, nl);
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
