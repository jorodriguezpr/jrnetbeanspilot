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
import java.awt.Dialog;
import java.awt.Dimension;
import java.io.IOException;
import java.io.OutputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.text.BadLocationException;
import javax.swing.text.StyledDocument;
import net.microrepair.jrnetbeanspilot.AgentProtocol.FileChange;
import net.microrepair.jrnetbeanspilot.AgentProtocol.Reply;
import org.netbeans.api.diff.DiffController;
import org.netbeans.api.diff.StreamSource;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.cookies.EditorCookie;
import org.openide.filesystems.FileLock;
import org.openide.filesystems.FileObject;
import org.openide.filesystems.FileUtil;
import org.openide.loaders.DataObject;
import org.openide.text.NbDocument;

/** Review (list + diff), apply and undo the file changes from one Copilot answer. */
final class AgentChanges {

    private AgentChanges() {
    }

    /** One proposed change. */
    static final class Item {
        String path;              // editable for blocks without a path
        String newContent;        // "" for deletions
        /** Non-null for an EDIT block (applied to the current file to get newContent). */
        List<AgentProtocol.Edit> edits;
        /** Set when the change cannot be applied (EDIT text not found...): never selectable. */
        boolean broken;
        final String language;
        final boolean delete;
        String oldContent;        // null = the file does not exist (create)
        boolean selected;
        String note = "";

        Item(String path, String newContent, String language, boolean delete) {
            this.path = path;
            this.newContent = newContent == null ? "" : newContent;
            this.language = language == null ? "" : language;
            this.delete = delete;
        }

        String action() {
            if (delete) {
                return "delete";
            }
            if (edits != null) {
                return broken ? "edit (failed)" : "edit";
            }
            if (path == null || path.isEmpty()) {
                return "(no file)";
            }
            return oldContent == null ? "create" : "update";
        }

        String lines() {
            int n = newContent.isEmpty() ? 0 : newContent.split("\n", -1).length;
            int o = oldContent == null || oldContent.isEmpty() ? 0 : oldContent.split("\n", -1).length;
            if (delete) {
                return "-" + o;
            }
            return oldContent == null ? "+" + n : o + " -> " + n;
        }
    }

    /** What apply changed, so it can be undone: path -> content before (null = the file was created). */
    static final class Undo {
        final Path root;
        final Map<String, String> before = new LinkedHashMap<>();
        final List<String> problems = new ArrayList<>();

        Undo(Path root) {
            this.root = root;
        }

        int count() {
            return before.size();
        }
    }

    /** The changes of an answer, compared with the files on disk. */
    static List<Item> prepare(ProjectContext ctx, Reply reply) {
        List<Item> items = new ArrayList<>();
        for (FileChange c : reply.changes) {
            Item it = new Item(c.path, c.content, c.language, false);
            if (c.isEdit()) {
                it.edits = c.edits;
                it.path = c.path == null ? "" : c.path;
                it.oldContent = c.path != null && ctx.exists(c.path) ? ctx.readFull(c.path) : null;
                computeEdit(it);
                items.add(it);
                continue;
            }
            if (c.path != null) {
                it.oldContent = ctx.exists(c.path) ? ctx.readFull(c.path) : null;
                String w = AgentProtocol.partialWarning(it.oldContent, c.content);
                if (it.oldContent != null && it.oldContent.equals(c.content)) {
                    it.note = "no change";
                    it.selected = false;
                } else if (w != null) {
                    it.note = w;
                    it.selected = false;
                } else {
                    it.selected = true;
                }
            } else {
                it.note = c.rejectedPath != null ? "unsafe path \"" + c.rejectedPath + "\" - type a project path to use it"
                        : "no file path - type one to use it";
                it.path = "";
            }
            items.add(it);
        }
        for (String d : reply.deleteFiles) {
            Item it = new Item(d, "", "", true);
            it.oldContent = ctx.exists(d) ? ctx.readFull(d) : null;
            it.note = it.oldContent == null ? "file does not exist" : "Copilot asks to delete it";
            it.selected = false;
            items.add(it);
        }
        return items;
    }

    /** EDIT item: newContent = its SEARCH/REPLACE pairs applied to the current file (or broken + reason). */
    static void computeEdit(Item it) {
        if (it.edits == null) {
            return;
        }
        if (it.path == null || it.path.isEmpty()) {
            it.broken = true;
            it.selected = false;
            it.note = "edit without a file path";
            return;
        }
        if (it.oldContent == null) {
            it.broken = true;
            it.selected = false;
            it.note = "edit for a file that does not exist";
            return;
        }
        try {
            it.newContent = AgentProtocol.applyEdits(it.oldContent, it.edits);
            it.broken = false;
            it.selected = !it.newContent.equals(it.oldContent.replace("\r\n", "\n"));
            it.note = it.edits.size() + " edit" + (it.edits.size() == 1 ? "" : "s") + (it.selected ? "" : " - no change");
        } catch (IllegalArgumentException e) {
            it.broken = true;
            it.selected = false;
            it.newContent = it.oldContent;
            it.note = "cannot apply: " + e.getMessage() + " (ask Copilot to resend the whole file)";
        }
    }

    // ------------------------------------------------------------------ review dialog

    /** Shows the review dialog; true = Apply (the items' selected/path fields are updated). EDT only. */
    static boolean review(List<Item> items, String title) {
        Model model = new Model(items);
        JTable table = new JTable(model);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        table.getColumnModel().getColumn(1).setPreferredWidth(70);
        table.getColumnModel().getColumn(2).setPreferredWidth(330);
        table.getColumnModel().getColumn(3).setPreferredWidth(70);
        table.getColumnModel().getColumn(4).setPreferredWidth(260);
        table.setFillsViewportHeight(true);

        JPanel diffHolder = new JPanel(new BorderLayout());
        diffHolder.add(new JLabel("Select a file to see the changes.", SwingConstants.CENTER), BorderLayout.CENTER);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) {
                return;
            }
            int r = table.getSelectedRow();
            diffHolder.removeAll();
            if (r >= 0) {
                diffHolder.add(diffView(items.get(r)), BorderLayout.CENTER);
            }
            diffHolder.revalidate();
            diffHolder.repaint();
        });

        JScrollPane listScroll = new JScrollPane(table);
        listScroll.setPreferredSize(new Dimension(800, Math.min(220, 40 + 22 * items.size())));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, listScroll, diffHolder);
        split.setResizeWeight(0.25);
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        p.add(new JLabel("<html>Tick the files to change. Nothing is written until you press <b>Apply selected</b>; "
                + "afterwards <b>Undo these changes</b> in the Copilot Agent window puts every file back.</html>"), BorderLayout.NORTH);
        p.add(split, BorderLayout.CENTER);
        p.setPreferredSize(new Dimension(1150, 720));
        if (!items.isEmpty()) {
            table.getSelectionModel().setSelectionInterval(0, 0);
        }

        Object apply = "Apply selected";
        DialogDescriptor dd = new DialogDescriptor(p, title, true, new Object[]{apply, DialogDescriptor.CANCEL_OPTION},
                apply, DialogDescriptor.DEFAULT_ALIGN, null, null);
        Dialog dlg = DialogDisplayer.getDefault().createDialog(dd);
        dlg.setVisible(true);
        dlg.dispose();
        if (table.isEditing()) {
            table.getCellEditor().stopCellEditing();
        }
        return dd.getValue() == apply;
    }

    private static JComponent diffView(Item it) {
        String name = it.path == null || it.path.isEmpty() ? "code" : it.path;
        String mime = mimeOf(name);
        String before = it.oldContent == null ? "" : it.oldContent;
        String after = it.delete ? "" : it.newContent;
        try {
            DiffController dc = DiffController.create(
                    StreamSource.createSource("current", (it.oldContent == null ? "(new file) " : "Current: ") + name, mime,
                            new StringReader(before)),
                    StreamSource.createSource("copilot", (it.delete ? "(deleted) " : "Copilot: ") + name, mime,
                            new StringReader(after)));
            return dc.getJComponent();
        } catch (IOException | RuntimeException e) {
            JTextArea ta = new JTextArea(after);
            ta.setEditable(false);
            return new JScrollPane(ta);
        }
    }

    static String mimeOf(String path) {
        String p = path.toLowerCase(Locale.ROOT);
        if (p.endsWith(".blade.php")) return "text/x-blade";
        if (p.endsWith(".php")) return "text/x-php5";
        if (p.endsWith(".js") || p.endsWith(".mjs")) return "text/javascript";
        if (p.endsWith(".ts")) return "text/typescript";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html";
        if (p.endsWith(".json")) return "text/x-json";
        if (p.endsWith(".xml")) return "text/xml";
        if (p.endsWith(".java")) return "text/x-java";
        if (p.endsWith(".sql")) return "text/x-sql";
        return "text/plain";
    }

    private static final class Model extends AbstractTableModel {
        private final List<Item> items;
        private static final String[] COLS = {"Apply", "Change", "File", "Lines", "Note"};

        Model(List<Item> items) {
            this.items = items;
        }

        @Override public int getRowCount() { return items.size(); }
        @Override public int getColumnCount() { return COLS.length; }
        @Override public String getColumnName(int c) { return COLS[c]; }
        @Override public Class<?> getColumnClass(int c) { return c == 0 ? Boolean.class : String.class; }

        @Override
        public boolean isCellEditable(int r, int c) {
            Item it = items.get(r);
            return c == 0 || (c == 2 && !it.delete && it.oldContent == null);
        }

        @Override
        public Object getValueAt(int r, int c) {
            Item it = items.get(r);
            switch (c) {
                case 0: return it.selected;
                case 1: return it.action();
                case 2: return it.path == null ? "" : it.path;
                case 3: return it.lines();
                default: return it.note;
            }
        }

        @Override
        public void setValueAt(Object v, int r, int c) {
            Item it = items.get(r);
            if (c == 0) {
                it.selected = Boolean.TRUE.equals(v) && it.path != null && !it.path.isEmpty() && !it.broken;
            } else if (c == 2) {
                String safe = AgentProtocol.safePath(String.valueOf(v));
                it.path = safe == null ? "" : safe;
                it.selected = safe != null;
                it.note = safe == null ? "unsafe or empty path" : "path typed by you";
            }
            fireTableRowsUpdated(r, r);
        }
    }

    // ------------------------------------------------------------------ apply / undo

    /** Write the selected items (not on the EDT). Items whose file changed since the review are skipped. */
    static Undo apply(Path root, List<Item> items) {
        Undo u = new Undo(root);
        FileObject rootFo = FileUtil.toFileObject(root.toFile());
        if (rootFo == null) {
            u.problems.add("Project folder not found: " + root);
            return u;
        }
        for (Item it : items) {
            if (!it.selected || it.path == null || it.path.isEmpty()) {
                continue;
            }
            String rel = AgentProtocol.safePath(it.path);
            Path target = rel == null ? null : root.resolve(rel).normalize();
            if (target == null || !target.startsWith(root)) {
                u.problems.add(it.path + ": outside the project, skipped");
                continue;
            }
            try {
                String raw = Files.isRegularFile(target) ? Files.readString(target, StandardCharsets.UTF_8) : null;
                if (!same(raw, it.oldContent)) {
                    u.problems.add(rel + ": changed since the review, skipped");
                    continue;
                }
                if (it.delete) {
                    if (raw != null) {
                        FileObject fo = FileUtil.toFileObject(target.toFile());
                        if (fo != null) {
                            u.before.put(rel, raw);
                            fo.delete();
                        }
                    }
                    continue;
                }
                u.before.put(rel, raw);
                FileObject fo = raw == null ? FileUtil.createData(rootFo, rel) : FileUtil.toFileObject(target.toFile());
                write(fo, it.newContent, raw != null && raw.contains("\r\n") ? "\r\n" : "\n");
            } catch (IOException | RuntimeException e) {
                u.problems.add(rel + ": " + e.getMessage());
            }
        }
        return u;
    }

    /** Put every file back as it was before {@link #apply}. Returns the problems (empty = all restored). */
    static List<String> undo(Undo u) {
        List<String> problems = new ArrayList<>();
        FileObject rootFo = FileUtil.toFileObject(u.root.toFile());
        for (Map.Entry<String, String> e : u.before.entrySet()) {
            Path target = u.root.resolve(e.getKey());
            try {
                FileObject fo = FileUtil.toFileObject(target.toFile());
                if (e.getValue() == null) {
                    if (fo != null) {
                        fo.delete();
                    }
                } else {
                    if (fo == null) {
                        fo = FileUtil.createData(rootFo, e.getKey());
                    }
                    write(fo, e.getValue(), e.getValue().contains("\r\n") ? "\r\n" : "\n");
                }
            } catch (IOException | RuntimeException ex) {
                problems.add(e.getKey() + ": " + ex.getMessage());
            }
        }
        return problems;
    }

    /** Write through the open editor document when there is one (stays in sync, saved), else to disk. */
    private static void write(FileObject fo, String content, String lineSep) throws IOException {
        String text = normalize(content);
        DataObject dobj = DataObject.find(fo);
        EditorCookie ec = dobj.getLookup().lookup(EditorCookie.class);
        if (ec != null && ec.getDocument() instanceof StyledDocument) {
            StyledDocument doc = (StyledDocument) ec.getDocument();
            final BadLocationException[] err = {null};
            try {
                NbDocument.runAtomicAsUser(doc, () -> {
                    try {
                        doc.remove(0, doc.getLength());
                        doc.insertString(0, text, null);
                    } catch (BadLocationException ex) {
                        err[0] = ex;
                    }
                });
            } catch (BadLocationException ex) {
                err[0] = ex; // read-only / guarded text
            }
            if (err[0] != null) {
                throw new IOException("could not edit the open file: " + err[0].getMessage());
            }
            ec.saveDocument();
            return;
        }
        String out = "\r\n".equals(lineSep) ? text.replace("\n", "\r\n") : text;
        FileLock lock = fo.lock();
        try (OutputStream os = fo.getOutputStream(lock)) {
            os.write(out.getBytes(StandardCharsets.UTF_8));
        } finally {
            lock.releaseLock();
        }
    }

    /** Open a project file in the editor. */
    static void open(Path root, String rel) {
        try {
            FileObject fo = FileUtil.toFileObject(root.resolve(rel).toFile());
            if (fo != null) {
                EditorCookie ec = DataObject.find(fo).getLookup().lookup(EditorCookie.class);
                if (ec != null) {
                    ec.open();
                }
            }
        } catch (IOException ignored) {
        }
    }

    private static String normalize(String s) {
        return s == null ? null : s.replace("\r\n", "\n");
    }

    private static boolean same(String a, String b) {
        return a == null ? b == null : b != null && normalize(a).equals(normalize(b));
    }
}
