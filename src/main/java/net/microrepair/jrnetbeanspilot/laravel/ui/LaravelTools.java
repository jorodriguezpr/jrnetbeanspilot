// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo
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
package net.microrepair.jrnetbeanspilot.laravel.ui;

import java.awt.BorderLayout;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;
import net.microrepair.jrnetbeanspilot.laravel.ChangeJournal;
import net.microrepair.jrnetbeanspilot.laravel.ChatClient;
import net.microrepair.jrnetbeanspilot.laravel.CommandRunner;
import net.microrepair.jrnetbeanspilot.laravel.Json;
import net.microrepair.jrnetbeanspilot.laravel.LaravelLog;
import net.microrepair.jrnetbeanspilot.laravel.ProjectInfo;
import net.microrepair.jrnetbeanspilot.laravel.TestRunner;
import net.microrepair.jrnetbeanspilot.laravel.builder.BuilderServer;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.DbSchema;
import net.microrepair.jrnetbeanspilot.laravel.expert.ErrorFixer;
import net.microrepair.jrnetbeanspilot.laravel.expert.Generators;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelExpert;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelProfile;
import net.microrepair.jrnetbeanspilot.laravel.expert.PageDuplicator;
import net.microrepair.jrnetbeanspilot.laravel.expert.TabDuplicator;
import net.microrepair.jrnetbeanspilot.laravel.expert.ThemeStyler;
import net.microrepair.jrnetbeanspilot.laravel.forms.DocModel;
import net.microrepair.jrnetbeanspilot.laravel.forms.DocumentLayout;
import net.microrepair.jrnetbeanspilot.laravel.forms.DocxExtractor;
import net.microrepair.jrnetbeanspilot.laravel.forms.FormCustomizer;
import net.microrepair.jrnetbeanspilot.laravel.forms.FormRefiner;
import net.microrepair.jrnetbeanspilot.laravel.forms.FormSchema;
import net.microrepair.jrnetbeanspilot.laravel.forms.LaravelFormKit;
import net.microrepair.jrnetbeanspilot.laravel.forms.PdfExtractor;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiClientGenerator;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiSpec;
import net.microrepair.jrnetbeanspilot.laravel.rad.ButtonTrace;
import net.microrepair.jrnetbeanspilot.laravel.rad.GridAction;
import net.microrepair.jrnetbeanspilot.laravel.rad.QueryChecker;
import net.microrepair.jrnetbeanspilot.laravel.rad.RadProject;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;
import org.openide.util.RequestProcessor;

/**
 * 0.5.0: the Laravel tools (from JRNetbeansAIBrain): Laravel experts (CRUD, fields, relationships, reviews,
 * automatic fixes, versions), generators, Generate from a Database Table, Duplicate a Tab / Page, Laravel Docs,
 * Fix the Last Laravel Error, Run Tests and Form from PDF/DOCX. They need no AI; when Copilot is on it helps where
 * a rule is not enough (the fields of a new entity, the rest of a longer request, an error or failing tests the
 * experts cannot fix, refining and customizing a form). Changes go through the window's review.
 */
public final class LaravelTools {

    private static final RequestProcessor RP = new RequestProcessor("jrnetbeanspilot-laravel", 1);

    /** The template kinds tried before Copilot in Agent mode (only when they produce changes). */
    public static final Set<String> TEMPLATE_KINDS = Set.of("crud", "field", "relation", "list", "policy", "factory",
            "tests");
    /** A request that asks for more than one thing: after a template, Copilot can do the rest. */
    private static final Pattern MORE_THAN_TEMPLATE = Pattern.compile("(?iu)(;|\\n|"
            + "\\b(?:then|also|luego|despu[eé]s|adem[aá]s|tambi[eé]n)\\b|\\b(?:and|y)\\s+(?:show|display|send|validate|"
            + "export|print|email|notify|calculate|update|use|make|create|add|change|put|muestra|mostrar|env[ií]a|valida|"
            + "exporta|imprime|calcula|actualiza|usa|crea|agrega|cambia|pon)\\b)");
    public static final String EXPERTS_KNOW = "The Laravel experts know: CRUD pages or an API for a new table (\"crud "
            + "for products with name, price decimal\"), new fields (\"add a field notes text to products\"), "
            + "relationships, list tools, policies, factories and tests (Tools > Laravel Tools > More Generators), reviews "
            + "(\"review the project\"), automatic fixes (\"improve this file\") and the Laravel version (\"upgrade\").";

    private final LaravelHost host;
    private String acceptedRisk = "";
    private String lastForm = "";
    private volatile CommandRunner tests;

    /** The window the tools write to. */
    public LaravelHost host() {
        return host;
    }

    public LaravelTools(LaravelHost host) {
        this.host = host;
    }

    // ---------------------------------------------------------------- helpers

    /**
     * 0.13.0: shown when a part of the plugin cannot be loaded: NetBeans installed an update while it was running and still
     * runs part of the old version, so a tool fails before it can say anything. A restart finishes the update.
     */
    public static final String RESTART_NEEDED = "JR NetBeans Pilot was updated while NetBeans was running, and NetBeans still "
            + "runs part of the old version, so this tool cannot start. Close NetBeans and open it again to finish the update.";

    /** A class or method of the plugin is missing or does not match: the update is not fully loaded. */
    public static boolean restartNeeded(Throwable t) {
        for (Throwable c = t; c != null; c = c.getCause()) {
            if (c instanceof LinkageError || c instanceof ClassNotFoundException) {
                return true;
            }
        }
        return false;
    }

    /** Tells the user to restart NetBeans: a message box and a note in the window. Any thread. */
    public static void tellRestart(LaravelHost host) {
        ui(() -> {
            if (host != null) {
                try {
                    host.running(false);
                    host.note(RESTART_NEEDED);
                } catch (RuntimeException | LinkageError ignored) {
                    // the window itself may be the part that cannot load: the message box still shows
                }
            }
            DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(RESTART_NEEDED, NotifyDescriptor.WARNING_MESSAGE));
        });
    }

    /** A tool's work off the event thread; a plugin part that cannot load is told as "restart NetBeans", not lost. */
    private void work(Runnable r) {
        RP.post(() -> {
            try {
                r.run();
            } catch (RuntimeException | LinkageError ex) {
                if (!restartNeeded(ex)) {
                    throw ex;
                }
                tellRestart(host);
            }
        });
    }

    private static void ui(Runnable r) {
        SwingUtilities.invokeLater(r);
    }

    /** Runs a dialog on the EDT from a worker thread and returns what it gave. */
    private static <T> T onEdt(Supplier<T> s) throws Exception {
        AtomicReference<T> out = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> out.set(s.get()));
        return out.get();
    }

    private static ProjectInfo info(Path root) {
        return ProjectInfo.detect(root, "");
    }

    public static boolean isLaravel(Path root) {
        return root != null && Files.isRegularFile(root.resolve("artisan"));
    }

    /** The project root of a Laravel project, or null with a note. */
    private Path laravelRoot() {
        Path root = host.root();
        if (!isLaravel(root)) {
            host.note("Open a file of your Laravel project in the editor first (a project with an artisan file).");
            return null;
        }
        return root;
    }

    private boolean idle() {
        if (host.busy()) {
            host.status("Wait until the running question or tool is done.");
            return false;
        }
        return true;
    }

    /** Markdown of the experts as plain text for the transcript. */
    static String plain(String md) {
        return md == null ? "" : md.replaceAll("\\[([^\\]]+)\\]\\(jrbrain:[^)]*\\)", "$1").replace("**", "")
                .replace("`", "").replaceAll("(?m)^#+\\s*", "").strip();
    }

    /** A request asks for more than a template makes. */
    public static boolean moreThanTemplate(String request) {
        return MORE_THAN_TEMPLATE.matcher(request).find();
    }

    private static JButton button(String text, Runnable r) {
        JButton b = new JButton(text);
        b.addActionListener(e -> {
            b.setEnabled(false);
            r.run();
        });
        return b;
    }

    private static List<String> paths(List<Change> changes) {
        List<String> out = new ArrayList<>();
        for (Change c : changes) {
            out.add(c.path);
        }
        return out;
    }

    // ---------------------------------------------------------------- the experts

    /**
     * The Laravel experts answer {@code request}. {@code edit} = their changes are offered for review (else only
     * listed). {@code onlyKinds}: only results of these kinds with changes count (the templates tried before
     * Copilot; nothing is shown otherwise); {@code done} gets true when a result was shown (on the EDT).
     */
    public void expert(String shown, String request, boolean edit, Set<String> onlyKinds, Consumer<Boolean> done) {
        if (radAsked(request.replaceFirst("(?i)^\\s*/expert\\s*", ""))) {
            if (done != null) {
                done.accept(true);
            }
            return;
        }
        if (ThemeStyler.asked(request)) {
            // the Style expert has a wizard: the words of the request are its starting point
            if (done != null) {
                done.accept(true);
            }
            style(request.replaceFirst("(?i)^\\s*/expert\\s*", ""));
            return;
        }
        Path root = onlyKinds == null ? laravelRoot() : host.root();
        if (root == null || !isLaravel(root) || !idle()) {
            if (done != null) {
                done.accept(false);
            }
            return;
        }
        String file = host.editorRel(root);
        if (onlyKinds == null) {
            host.user(shown);
        }
        host.running(true);
        host.status("Laravel expert: reading the project ...");
        boolean copilot = host.copilot();
        LaravelExpert.Ai ai = copilot ? host.expertAi() : null;
        work(() -> {
            boolean shownResult = false;
            try {
                long t0 = System.currentTimeMillis();
                LaravelExpert ex = new LaravelExpert(root, info(root), ai).withDatabase(
                        DbSchema.cached(root, "", LaravelEditor.schemaCache()));
                LaravelExpert.Result res = ex.handle(request, file);
                if (res == null || onlyKinds != null && (!onlyKinds.contains(res.kind) || res.changes.isEmpty())) {
                    if (onlyKinds == null) {
                        ui(() -> host.note("The Laravel experts do not handle this request. " + EXPERTS_KNOW
                                + (copilot ? " Ask without /expert to ask Copilot."
                                        : " Copilot is off, so nothing else answers it (Tools > Options > Miscellaneous > "
                                        + "Copilot App).")));
                    }
                } else {
                    shownResult = true;
                    long ms = System.currentTimeMillis() - t0;
                    ui(() -> show(root, shown, request, res, edit, onlyKinds != null, ms));
                }
            } catch (RuntimeException ex) {
                ui(() -> host.note("Laravel expert: " + ex.getMessage()));
                shownResult = onlyKinds == null;
            } finally {
                boolean r = shownResult;
                ui(() -> {
                    host.running(false);
                    if (done != null) {
                        done.accept(r);
                    }
                });
            }
        });
    }

    private void show(Path root, String shown, String request, LaravelExpert.Result res, boolean edit, boolean template,
            long ms) {
        if (template) {
            host.user(shown);
        }
        List<String> notes = new ArrayList<>(res.notes);
        List<Change> changes = res.changes;
        if (!changes.isEmpty() && !edit) {
            notes.add(0, "Nothing is changed with Agent unticked: tick Agent and ask again to get these " + changes.size()
                    + " files as changes to review.");
            changes = List.of();
        }
        List<JComponent> extra = new ArrayList<>();
        if (res.migration || changes.stream().anyMatch(c -> c.path.startsWith("database/migrations/"))) {
            notes.add("After applying: run php artisan migrate in a terminal.");
        }
        if (res.tests && !changes.isEmpty()) {
            extra.add(button("Run the tests", this::runTests));
        }
        if (template && host.copilot() && moreThanTemplate(request)) {
            notes.add("The template made only part of the request. Apply its files, then let Copilot do the rest.");
            List<String> made = paths(res.changes);
            extra.add(button("Ask Copilot for the rest", () -> host.askCopilot("My last request is only partly done: "
                    + "the IDE's Laravel templates made " + String.join(", ", made) + ". Do the rest of that request "
                    + "now. Do not redo or rewrite what the templates made.\n\nThe request: " + request, true, made)));
        }
        String time = String.format(Locale.ROOT, "%.1f s", ms / 1000.0);
        host.result(root, "Laravel expert" + (res.usedAi ? " (asked Copilot)" : " (no AI)") + " · " + time,
                plain(res.message), notes, changes, extra);
    }

    // ---------------------------------------------------------------- menu tools

    public void duplicateTab() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        String file = host.editorRel(root);
        host.running(true);
        host.status("Duplicate a tab: reading the page ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root));
                String page = TabDuplicator.pageFor(p, file);
                if (page.isEmpty()) {
                    ui(() -> host.note("Duplicate a tab: open the Blade page that has the tabs (the one with the tab "
                            + "headers and the @include of each tab's body) or one of its tab files, then try again."
                            + (file.isEmpty() ? "" : " " + file + " has no tabs and no page includes it.")));
                    return;
                }
                TabDuplicator d = new TabDuplicator(p, page);
                TabDuplicator.Plan plan = onEdt(() -> DuplicateTabDialog.show(d, page));
                if (plan == null) {
                    return;
                }
                List<Change> changes = d.generate(plan);
                String msg = "New tab \"" + plan.title + "\", a copy of \"" + plan.source.label + "\" in " + page
                        + " (no AI):\n\n" + plain(TabDuplicator.describe(plan))
                        + "\nThe new code is between BEGIN and END comments.";
                ui(() -> {
                    host.user("Duplicate the tab \"" + plan.source.label + "\" as \"" + plan.title + "\"");
                    host.result(root, "Duplicate a tab", msg, plan.notes, changes, List.of());
                });
            } catch (Exception ex) {
                ui(() -> host.note("Duplicate a tab: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    public void duplicatePage() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        String file = host.editorRel(root);
        if (PageDuplicator.viewOf(file).isEmpty()) {
            host.note("Duplicate a page: open the Blade page (the .blade.php file in resources/views) in the editor, "
                    + "then try again.");
            return;
        }
        host.running(true);
        work(() -> {
            try {
                PageDuplicator d = new PageDuplicator(LaravelProfile.of(root, info(root)));
                PageDuplicator.Plan plan = onEdt(() -> DuplicatePageDialog.show(d, file));
                if (plan == null) {
                    return;
                }
                List<Change> changes = d.generate(plan);
                String msg = "New page \"" + plan.title() + "\", a copy of " + file + " (no AI):\n\n"
                        + plain(PageDuplicator.describe(plan)) + "\nThe new code is between BEGIN and END comments.";
                ui(() -> {
                    host.user("Duplicate the page " + file + " as \"" + plan.title() + "\"");
                    host.result(root, "Duplicate a page", msg, plan.notes, changes, List.of());
                });
            } catch (Exception ex) {
                ui(() -> host.note("Duplicate a page: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /**
     * 0.11.0: the Style expert. A wizard gives the Blade file in the editor, its module's pages, every file they include
     * (tabs, forms, modals) one theme: a stylesheet made from the chosen colors, font and shape, linked and scoped to
     * them only. No AI; Copilot (when on) can turn a description into settings. Changes go through the review.
     */
    public void style(String words) {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        String file = host.editorRel(root);
        if (PageDuplicator.viewOf(file).isEmpty()) {
            host.note("Style a page: open the Blade file of the page, form, modal or module (a .blade.php file in "
                    + "resources/views) in the editor, then try again.");
            return;
        }
        host.running(true);
        host.status("Style expert: reading the page and the files it includes ...");
        LaravelExpert.Ai ai = host.copilot() ? host.expertAi() : null;
        work(() -> {
            try {
                ThemeStyler st = new ThemeStyler(LaravelProfile.of(root, info(root)));
                ThemeStyler.Target t = st.target(file);
                Function<String, String> ask = ai == null ? null : prompt -> {
                    try {
                        return ai.ask(List.of(Map.<String, Object>of("role", "user", "content", prompt)));
                    } catch (IOException ex) {
                        throw new java.io.UncheckedIOException(ex);
                    }
                };
                ThemeStyler.Plan plan = onEdt(() -> ThemeWizard.show(t, words, ask));
                if (plan == null) {
                    return;
                }
                List<String> notes = new ArrayList<>();
                List<Change> changes = st.changes(t, plan, notes);
                String msg = ThemeStyler.describe(t, plan);
                ui(() -> {
                    host.user((plan.remove ? "Remove the theme of " : "Style ") + t.title);
                    if (changes.isEmpty()) {
                        host.note("Style expert: nothing to change, the files already have this theme.");
                    } else {
                        host.result(root, "Style expert (no AI)", msg, notes, changes, List.of());
                    }
                });
            } catch (Exception ex) {
                ui(() -> host.note("Style expert: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    // ---------------------------------------------------------------- 0.12.0: RAD tools

    /** The project as the RAD tools read it: the editor's unsaved text of open files counts. */
    private static RadProject rad(Path root) {
        return new RadProject(LaravelProfile.of(root, info(root)), f -> {
            try {
                return new NbIde().openText(f);
            } catch (RuntimeException | LinkageError ex) {
                return null;
            }
        });
    }

    private static final Pattern ASK_TRACE = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:trace|rastrea|sigue)\\b.*\\b(?:button|link|"
            + "form|bot[oó]n|enlace|formulario|this|este|esto)\\b");
    private static final Pattern ASK_GRID = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:add|new|agrega|a[nñ]ade|nuevo)\\b.*"
            + "\\b(?:action|button|acci[oó]n|bot[oó]n)\\b.*\\b(?:grid|datatables?|table|tabla)\\b");
    private static final Pattern ASK_API = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:connect|call|consume|use|integrate|conecta(?:r|rse)?"
            + "|llama(?:r)?|consum(?:e|ir)|integra(?:r)?|usa(?:r)?)\\b.*\\b(?:an?|the|una?|la|el|external|externa|rest)?\\s*(?:external\\s+|rest\\s+)?"
            + "(?:api|web\\s*service|servicio\\s+web)\\b");
    private static final Pattern ASK_QUERIES = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:check|verify|revisa|verifica|comprueba)"
            + "\\b.*\\b(?:quer(?:y|ies)|consultas?|tables?\\s+and\\s+columns|tablas\\s+y\\s+columnas)\\b");

    /** The RAD tool a typed request asks for: "trace", "grid", "queries", or "" for none. */
    public static String radKind(String request) {
        return ASK_TRACE.matcher(request).find() ? "trace" : ASK_GRID.matcher(request).find() ? "grid"
                : ASK_QUERIES.matcher(request).find() ? "queries" : ASK_API.matcher(request).find() ? "api" : "";
    }

    /** A typed request that one of the RAD tools answers (it then runs); false when none does. */
    public boolean radAsked(String request) {
        switch (radKind(request)) {
            case "trace":
                traceButton();
                return true;
            case "grid":
                addGridAction();
                return true;
            case "queries":
                checkQueries();
                return true;
            case "api":
                connectApi();
                return true;
            default:
                return false;
        }
    }

    /**
     * 0.12.0: the whole path of the button, link or form under the cursor: element, JavaScript, request, route,
     * controller method (what it reads, checks, changes, answers). No AI. The steps open in a window; the trace is
     * also written in the transcript.
     */
    public void traceButton() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        String file = host.editorRel(root);
        int caret = host.caret();
        if (file.isEmpty() || caret < 0) {
            host.note("Trace: open the page (a Blade view) or the PHP file that builds the button, put the cursor on the button, "
                    + "link or form, then try again.");
            return;
        }
        host.running(true);
        host.status("Trace: reading the page, its scripts, the routes and the controller ...");
        work(() -> {
            try {
                ButtonTrace t = ButtonTrace.of(rad(root), file, caret);
                String text = t.text();
                List<RadResultsWindow.Row> rows = new ArrayList<>();
                for (ButtonTrace.Step s : t.steps) {
                    rows.add(new RadResultsWindow.Row(s.kind, s.text, s.depth, s.file, s.line));
                }
                long gaps = t.steps.stream().filter(s -> s.kind.equals("gap")).count();
                String summary = (t.element == null ? "No element at the cursor." : t.element.describe()) + "\n"
                        + t.routes.size() + (t.routes.size() == 1 ? " route" : " routes") + ", " + t.actions.size()
                        + (t.actions.size() == 1 ? " controller method" : " controller methods")
                        + (gaps == 0 ? "" : ", " + gaps + (gaps == 1 ? " gap" : " gaps") + " (marked \u2716)");
                ui(() -> {
                    host.user("Trace " + (t.element == null ? "the element at the cursor" : "<" + t.element.tag + ">") + " in " + file);
                    host.result(root, "Trace (no AI)", text, List.of(), List.of(), List.of());
                    RadResultsWindow.show("Trace: " + file, summary, rows, root, text);
                });
            } catch (Exception ex) {
                ui(() -> host.note("Trace: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /**
     * 0.12.0: a new action button for the DataTables grid of the page (or the grid's controller) in the editor: the
     * button in the action column, its click handler, its route and its controller method, in the style of the code
     * that is there. No AI; the changes go through the review.
     */
    public void addGridAction() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        String file = host.editorRel(root);
        int caret = host.caret();
        if (file.isEmpty()) {
            host.note("Add a grid button: open the page with the DataTables grid (or its controller), then try again.");
            return;
        }
        host.running(true);
        host.status("Grid button: reading the grid, its route, its controller and its buttons ...");
        work(() -> {
            try {
                RadProject p = rad(root);
                GridAction ga = new GridAction(p);
                List<GridAction.Grid> grids = ga.grids(file, caret);
                if (grids.isEmpty()) {
                    ui(() -> host.note("Add a grid button: no DataTables grid ($('#id').DataTable({...}) with an ajax URL) was found in "
                            + file + (file.endsWith(".blade.php") ? " or the pages that include it" : " or the views that call it")
                            + "."));
                    return;
                }
                DbSchema db = DbSchema.cached(root, "", LaravelEditor.schemaCache());
                GridActionDialog.Choice ch = onEdt(() -> GridActionDialog.show(ga, grids, g -> {
                    List<String> cols = new ArrayList<>();
                    DbSchema.Table t = db == null || g.table.isEmpty() ? null : db.tableOrView(g.table);
                    if (t != null) {
                        t.columns.forEach(c -> cols.add(c.name));
                    }
                    return cols;
                }));
                if (ch == null) {
                    return;
                }
                List<String> notes = new ArrayList<>();
                List<Change> changes = ga.generate(ch.grid, ch.plan, notes);
                GridAction.Plan plan = ch.plan;
                StringBuilder msg = new StringBuilder();
                msg.append("New button \"").append(plan.label).append("\" in the grid #").append(ch.grid.tableId).append(" (no AI):\n\n");
                msg.append("- The button in the action column of ").append(ch.grid.route.controller).append("::")
                        .append(ch.grid.dataMethod).append("(), copied from the ").append(ch.grid.templateClass.isEmpty() ? "last button"
                        : "." + ch.grid.templateClass + " button").append(plan.roles.isEmpty() ? "" : ", only for " + String.join(", ",
                        plan.roles)).append("\n");
                msg.append("- Its click handler (.").append(plan.cssClass).append(") in ")
                        .append(ch.grid.handlerFile.isEmpty() ? ch.grid.viewFile : ch.grid.handlerFile).append("\n");
                if (!plan.kind.equals("page")) {
                    msg.append("- The route ").append(plan.kind.equals("download") ? "GET" : "POST").append(" /").append(plan.uri)
                            .append(" in ").append(ch.grid.route.file).append("\n");
                    msg.append("- The method ").append(ch.grid.route.controller).append("::").append(plan.method).append("()")
                            .append(plan.roles.isEmpty() ? "" : " with the same role check").append("\n");
                } else {
                    msg.append("- It opens ").append(plan.page.label()).append(" (").append(plan.page.action()).append(")\n");
                }
                ui(() -> {
                    host.user("Add the button \"" + plan.label + "\" to the grid #" + ch.grid.tableId);
                    host.result(root, "Grid button (no AI)", msg.toString().strip(), notes, changes, List.of());
                });
            } catch (Exception ex) {
                ui(() -> host.note("Grid button: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /**
     * 0.12.0: the tables and columns the PHP code uses, checked against the real database of each query's
     * connection (structure only), with the values the code writes to and looks for in each column. No AI.
     */
    public void checkQueries() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        String file = host.editorRel(root);
        boolean php = file.endsWith(".php") && !file.endsWith(".blade.php");
        String[] scopes = php ? new String[] {"This file (" + file + ")", "All controllers (app/Http/Controllers)",
            "The whole app folder (app/)"} : new String[] {"All controllers (app/Http/Controllers)", "The whole app folder (app/)"};
        javax.swing.JComboBox<String> scope = new javax.swing.JComboBox<>(scopes);
        javax.swing.JCheckBox again = new javax.swing.JCheckBox("Read the database structure again (tables, views and columns; no rows)");
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        JPanel top = new JPanel(new BorderLayout(6, 0));
        top.add(new JLabel("Check:"), BorderLayout.WEST);
        top.add(scope, BorderLayout.CENTER);
        p.add(top, BorderLayout.NORTH);
        p.add(again, BorderLayout.CENTER);
        p.add(new JLabel("<html><small>Each query is checked on its own connection (DB::connection, the model's $connection). The "
                + "structure is read with the project's PHP and settings; the code is not run.</small></html>"), BorderLayout.SOUTH);
        if (DialogDisplayer.getDefault().notify(new DialogDescriptor(p, "Check Queries Against the Database"))
                != DialogDescriptor.OK_OPTION) {
            return;
        }
        String chosen = String.valueOf(scope.getSelectedItem());
        boolean reread = again.isSelected();
        host.running(true);
        host.user("Check the queries of " + (chosen.startsWith("This file") ? file : chosen.replaceFirst(" \\(.*$", "").toLowerCase(Locale.ROOT)));
        work(() -> {
            try {
                RadProject rp = rad(root);
                List<String> files = chosen.startsWith("This file") ? List.of(file) : chosen.startsWith("All controllers")
                        ? rp.files("app/Http/Controllers", ".php", 3000) : rp.files("app", ".php", 5000);
                Map<String, Boolean> fresh = new ConcurrentHashMap<>();
                QueryChecker.Report r = QueryChecker.check(rp, files, conn -> {
                    DbSchema db = reread ? null : DbSchema.cached(root, conn, LaravelEditor.schemaCache());
                    if (db == null || !db.viewsRead && fresh.putIfAbsent(conn, true) == null) {
                        ui(() -> host.status("Reading the structure of " + (conn.isEmpty() ? "the default connection" : "connection '"
                                + conn + "'") + " with " + host.php() + " ..."));
                        db = DbSchema.read(root, conn, host.php(), LaravelEditor.schemaCache(), new CommandRunner(), 120);
                    }
                    return db;
                });
                String text = r.text();
                List<RadResultsWindow.Row> rows = new ArrayList<>();
                for (String level : new String[] {"error", "warning", "info"}) {
                    for (QueryChecker.Finding f : r.findings) {
                        if (f.level.equals(level)) {
                            rows.add(new RadResultsWindow.Row(level, f.text, 0, f.file, f.line));
                        }
                    }
                }
                for (Map.Entry<String, Map<String, List<String>>> col : r.values.entrySet()) {
                    rows.add(new RadResultsWindow.Row("value", "Values of " + col.getKey() + ":", 0, "", 0));
                    for (Map.Entry<String, List<String>> v : col.getValue().entrySet()) {
                        for (String where : v.getValue()) {
                            String loc = where.replaceFirst("^(?:set|looked for) ", "");
                            int colon = loc.lastIndexOf(':');
                            rows.add(new RadResultsWindow.Row("value", "'" + v.getKey() + "' " + (where.startsWith("set") ? "set"
                                    : "looked for"), 1, colon < 0 ? loc : loc.substring(0, colon), colon < 0 ? 0
                                    : Integer.parseInt(loc.substring(colon + 1))));
                        }
                    }
                }
                String summary = text.split("\n", 3).length > 1 ? text.split("\n", 3)[0] + "\n" + text.split("\n", 3)[1] : text;
                ui(() -> {
                    host.result(root, "Check queries (no AI)", text, List.of(), List.of(), List.of());
                    if (!rows.isEmpty()) {
                        RadResultsWindow.show("Queries checked against the database", summary, rows, root, text);
                    }
                });
            } catch (Exception ex) {
                ui(() -> host.note("Check queries: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /**
     * 0.13.0: "Connect to an API": a wizard describes an API (on the network or the internet), its endpoints with sample
     * JSON and the models that send or receive its data; then the client, data classes, settings, pages, commands
     * and tests are made by rules (no AI) and shown for review.
     */
    public void connectApi() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        host.status("Connect to an API: reading the models and the APIs made before ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root));
                Map<String, ApiSpec> saved = new java.util.TreeMap<>();
                Path dir = root.resolve(".jrpilot/api");
                if (Files.isDirectory(dir)) {
                    try (java.util.stream.Stream<Path> files = Files.list(dir)) {
                        files.filter(f -> f.toString().endsWith(".json")).forEach(f -> {
                            try {
                                ApiSpec sp = ApiSpec.fromJson(Files.readString(f));
                                if (sp != null) {
                                    saved.put(sp.name, sp);
                                }
                            } catch (IOException | RuntimeException ex) {
                                // not a spec: left out
                            }
                        });
                    }
                }
                DbSchema db = DbSchema.cached(root, "", LaravelEditor.schemaCache());
                Map<String, List<String>> models = new java.util.TreeMap<>();
                RadProject rp = rad(root);
                for (net.microrepair.jrnetbeanspilot.laravel.expert.LaravelIndex.Model m : rp.index.models.values()) {
                    List<String> cols = new ArrayList<>();
                    DbSchema.Table t = db == null ? null : db.tableOrView(m.table);
                    if (t != null) {
                        t.columns.forEach(c -> cols.add(c.name));
                    } else if (p.tables.containsKey(m.table)) {
                        cols.addAll(p.tables.get(m.table).keySet());
                    } else {
                        cols.addAll(m.fillable);
                    }
                    models.put(m.name, cols);
                }
                ApiSpec spec = onEdt(() -> ApiClientWizard.show(saved, models, p.auth));
                if (spec == null) {
                    return;
                }
                ApiClientGenerator g = new ApiClientGenerator(p, spec);
                List<Change> changes = g.generate();
                StringBuilder msg = new StringBuilder();
                msg.append("The ").append(spec.name).append(" API (").append(spec.baseUrl).append("), no AI:\n\n");
                msg.append(ApiClientWizard.summary(spec));
                msg.append("\nAfter applying:\n- php artisan test --filter=").append(spec.name).append("ApiTest (the API is not called)\n");
                if (spec.pages) {
                    msg.append("- open /").append(spec.slug()).append(" to call the API from the pages\n");
                }
                msg.append("- in code: app(").append(spec.namespace()).append("\\").append(spec.clientClass()).append("::class)->")
                        .append(spec.endpoints.get(0).name).append("(...)\n");
                ui(() -> {
                    host.user("Connect to the " + spec.name + " API (" + spec.endpoints.size() + (spec.endpoints.size() == 1 ? " endpoint)"
                            : " endpoints)"));
                    host.result(root, "Connect to an API (no AI)", msg.toString().strip(), g.notes, changes, List.of());
                });
            } catch (Exception ex) {
                ui(() -> host.note("Connect to an API: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /** The database structure is read with the project's own PHP and settings (no rows); pages or an API follow. */
    public void fromTable() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        work(() -> {
            try {
                DbSchema db = DbSchema.cached(root, "", LaravelEditor.schemaCache());
                while (true) {
                    if (db == null) {
                        ui(() -> host.status("Reading the database structure with " + host.php() + " (tables, columns,"
                                + " keys; no rows) ..."));
                        db = DbSchema.read(root, "", host.php(), LaravelEditor.schemaCache(), new CommandRunner(), 120);
                    }
                    DbSchema fdb = db;
                    LaravelProfile p = LaravelProfile.of(root, info(root)).withDatabase(fdb);
                    DbTableDialog.Choice ch = onEdt(() -> DbTableDialog.show(p, fdb));
                    if (ch == null) {
                        return;
                    }
                    if (ch.reread) {
                        db = null;
                        continue;
                    }
                    LaravelExpert.Result res = new LaravelExpert(root, info(root), null).withDatabase(fdb)
                            .fromTable(ch.table, ch.model, ch.api);
                    ui(() -> {
                        host.user("Generate " + (ch.api ? "an API" : "pages") + " from the table " + ch.table.qualified()
                                + " (model " + ch.model + ")");
                        host.result(root, "Generate from a table (no AI)", plain(res.message), res.notes, res.changes,
                                List.of());
                    });
                    return;
                }
            } catch (Exception ex) {
                ui(() -> host.note("Generate from a table: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /** A dialog that becomes an expert request (relationship, list tools, policy, seeder, tests). */
    public void moreGenerators() {
        Path root = laravelRoot();
        if (root == null) {
            return;
        }
        List<String> models = new Generators(LaravelProfile.of(root, info(root))).models();
        if (models.isEmpty()) {
            host.note("This project has no models in app/Models yet. Create one first, for example: /expert crud for "
                    + "products with name, price decimal");
            return;
        }
        String request = GenerateDialog.show(models);
        if (request != null) {
            expert(request, request, true, null, null);
        }
    }

    public void docs() {
        String sel = host.selection().strip();
        DocsWindow.show(host.root(), sel.length() > 2 && sel.length() < 80 && !sel.contains("\n") ? sel : "");
    }

    /** The newest error in storage/logs: the expert's fix, else (Copilot on) Copilot's. */
    public void fixLastError() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        LaravelLog.Entry e;
        try {
            e = LaravelLog.lastError(root);
        } catch (IOException | RuntimeException ex) {
            host.note("Could not read the Laravel log: " + ex.getMessage());
            return;
        }
        if (e == null) {
            host.note("There is no error in storage/logs/laravel*.log.");
            return;
        }
        try {
            if (new ErrorFixer(LaravelProfile.of(root, info(root))).fix(e.message, e.frames) != null) {
                expert("Fix the last Laravel error", "/expert fix the last error", true, null, null);
                return;
            }
        } catch (RuntimeException ignored) {
            // Copilot tries it
        }
        if (!host.copilot()) {
            host.note("The newest error in " + e.file + " (" + e.time + "):\n\n" + e.describe() + "\n\nThe Laravel expert "
                    + "has no automatic fix for it. Copilot is off (Tools > Options > Miscellaneous > Copilot App).");
            return;
        }
        JTextArea area = new JTextArea(e.describe(), 16, 90);
        area.setLineWrap(true);
        area.setCaretPosition(0);
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.setBorder(BorderFactory.createEmptyBorder(8, 8, 4, 8));
        p.add(new JLabel("<html>The newest error in " + e.file + " (" + e.time + "). Data values were taken out; remove "
                + "anything else that should not be sent.<br>OK sends it to Copilot, which looks for the cause and fixes "
                + "it.</html>"), BorderLayout.NORTH);
        p.add(new JScrollPane(area), BorderLayout.CENTER);
        DialogDescriptor dd = new DialogDescriptor(p, "Fix the last Laravel error");
        if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION || area.getText().isBlank()) {
            return;
        }
        String text = area.getText().strip().replace("```", "'''");
        host.askCopilot("Fix this error of my Laravel application. [value] marks a data value that was taken out.\n\n```\n"
                + text + "\n```\n\nFind the cause in the files, explain it in one or two sentences, and fix it.", true,
                host.filesIn(text));
    }

    /** Pest or PHPUnit; when tests fail and Copilot is on, it can fix them. */
    public void runTests() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        if (TestRunner.command(root).isEmpty()) {
            host.note("This project has no Pest or PHPUnit in vendor/bin. Run composer install first.");
            return;
        }
        String risk = TestRunner.databaseRisk(root);
        if (!risk.isEmpty() && !risk.equals(acceptedRisk)) {
            JButton run = new JButton("Run the tests anyway");
            JButton cancel = new JButton("Cancel");
            JTextArea t = new JTextArea(risk, 5, 60);
            t.setEditable(false);
            t.setLineWrap(true);
            t.setWrapStyleWord(true);
            DialogDescriptor dd = new DialogDescriptor(new JScrollPane(t), "The tests can erase your database", true,
                    new Object[] {run, cancel}, cancel, DialogDescriptor.DEFAULT_ALIGN, null, null);
            if (DialogDisplayer.getDefault().notify(dd) != run) {
                host.note("The tests were not run. " + risk);
                return;
            }
            acceptedRisk = risk;
        }
        host.user("Run the tests");
        host.running(true);
        work(() -> {
            CommandRunner runner = new CommandRunner();
            tests = runner;
            try {
                TestRunner.Report r = TestRunner.run(root, runner, 1200, line -> ui(() -> host.status("Tests: " + line)));
                ui(() -> afterTests(root, r));
            } catch (IOException | RuntimeException ex) {
                ui(() -> host.note("The tests could not run: " + ex.getMessage()));
            } finally {
                tests = null;
                ui(() -> host.running(false));
            }
        });
    }

    /** Stops the running tests (the window's Cancel). */
    public void cancel() {
        CommandRunner r = tests;
        if (r != null) {
            r.stop();
        }
    }

    private void afterTests(Path root, TestRunner.Report r) {
        host.status("Tests: " + r.summary() + ".");
        if (r.stopped) {
            host.note("The tests were stopped.");
            return;
        }
        if (r.passed()) {
            host.note(r.tests == 0 ? "The project has no tests yet." : "All tests pass (" + r.summary() + ").");
            return;
        }
        StringBuilder b = new StringBuilder(r.summary()).append('.');
        for (int k = 0; k < Math.min(8, r.failures.size()); k++) {
            b.append("\n- ").append(r.failures.get(k).test);
        }
        if (r.failures.size() > 8) {
            b.append("\n- ...");
        }
        String out = r.output.strip();
        String tail = out.length() > 6000 ? "..." + out.substring(out.length() - 6000) : out;
        List<JComponent> extra = new ArrayList<>();
        if (host.copilot()) {
            extra.add(button("Ask Copilot to fix them", () -> host.askCopilot("These tests of my Laravel project fail. "
                    + "Find the cause and fix the code (or the test, when the test is wrong). The test output:\n\n```\n"
                    + tail.replace("```", "'''") + "\n```", true, host.filesIn(tail))));
        }
        extra.add(button("Run the tests again", this::runTests));
        host.result(root, "Tests", b + "\n\n" + tail, List.of(), List.of(), extra);
    }

    // ---------------------------------------------------------------- forms

    /** Form from PDF/DOCX: the form JSON by rules (Copilot refines it when on), then the pages that show it. */
    public void formFromDocument() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        ProjectInfo pi = info(root);
        FormFromDocumentDialog.Spec spec = FormFromDocumentDialog.show(root, pi);
        if (spec == null) {
            return;
        }
        host.user("Form from " + spec.document.getFileName() + " -> resources/forms/" + spec.id + ".json"
                + (spec.refine ? " (refined by Copilot)" : ""));
        host.running(true);
        work(() -> {
            try {
                buildForm(root, pi, spec);
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    private void buildForm(Path root, ProjectInfo pi, FormFromDocumentDialog.Spec spec) {
        String fname = spec.document.getFileName().toString();
        List<String> notes = new ArrayList<>();
        DocModel doc;
        try {
            ui(() -> host.status("Reading " + fname + " ..."));
            doc = fname.toLowerCase(Locale.ROOT).endsWith(".pdf") ? PdfExtractor.read(spec.document)
                    : DocxExtractor.read(spec.document);
        } catch (IOException | RuntimeException ex) {
            ui(() -> host.note("Could not read " + fname + ": " + ex.getMessage()));
            return;
        }
        notes.addAll(doc.warnings);
        boolean document = "document".equals(spec.layout);
        Map<String, Object> form = FormSchema.draft(doc, spec.id, spec.title, document);
        if (document) {
            DocumentLayout.attach(form, doc);
        }
        boolean refined = false;
        if (spec.refine && host.copilot()) {
            try {
                FormRefiner.Result r = FormRefiner.refine(host.copilotClient("Copilot designs the form"), doc, form, null,
                        List.of(), msg -> ui(() -> host.status(msg)));
                form = r.form;
                refined = r.refined;
                notes.addAll(r.warnings.size() > 8 ? r.warnings.subList(0, 8) : r.warnings);
            } catch (ChatClient.CancelledException ex) {
                notes.add("Copilot was stopped; the form made by rules is kept.");
            } catch (IOException | RuntimeException ex) {
                notes.add("Copilot could not refine the form (" + ex.getMessage() + "); the form made by rules is used.");
            }
        }
        ChangeJournal j = new ChangeJournal(root, () -> false);
        j.begin();
        String rel;
        List<String> assets = new ArrayList<>();
        try {
            assets.addAll(DocumentLayout.writeAssets(root, form, doc, spec.document, j, new NbIde()));
            rel = LaravelFormKit.writeForm(root, form, j, new NbIde());
        } catch (IOException | RuntimeException ex) {
            j.end();
            ui(() -> host.note("Could not write the form: " + ex.getMessage()));
            return;
        }
        ChangeJournal.Turn t = j.end();
        lastForm = spec.id;
        String msg = "Wrote " + rel + (assets.isEmpty() ? "" : " and " + assets.size() + " page file(s)") + ": "
                + FormSchema.stats(form) + (refined ? " (refined by Copilot)" : " (made by rules, no AI)") + ".\nIt is "
                + "open in the editor: check the labels, types, required fields and conditions (show_if); the pages "
                + "read it each time.";
        List<JComponent> extra = new ArrayList<>();
        if (spec.installKit || !LaravelFormKit.installed(root)) {
            String th = spec.theme == null || spec.theme.isEmpty() ? LaravelFormKit.detectTheme(pi) : spec.theme;
            extra.add(button("Install the form pages (" + th + " look)", () -> installKit(root, pi, th)));
        }
        if (host.copilot()) {
            extra.add(button("Customize a form...", this::customizeForm));
        }
        ui(() -> host.written(root, "Form from PDF/DOCX", msg, notes, t, extra));
        new NbIde().open(root.resolve(rel), 1);
    }

    /** The controller, Blade views, JavaScript, migration and routes that show the forms (/forms/&lt;id&gt;). */
    private void installKit(Path root, ProjectInfo pi, String theme) {
        if (!idle()) {
            return;
        }
        host.running(true);
        work(() -> {
            ChangeJournal j = new ChangeJournal(root, () -> false);
            j.begin();
            try {
                LaravelFormKit.Report r = LaravelFormKit.install(root, pi, theme, false, j, new NbIde());
                ChangeJournal.Turn t = j.end();
                List<String> notes = new ArrayList<>(r.notes);
                notes.add("Then run php artisan migrate in a terminal and open /forms/<id> (php artisan serve).");
                String msg = "The form pages (" + r.theme + " look): " + r.written.size() + " file(s) written"
                        + (r.kept.isEmpty() ? "" : ", " + r.kept.size() + " kept because you changed them") + ".";
                ui(() -> host.written(root, "Form pages", msg, notes, t, List.of()));
            } catch (IOException | RuntimeException ex) {
                j.end();
                ui(() -> host.note("Could not install the form pages: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /** Customize a Form (Copilot): say in plain words what to change in a form JSON; the change is reviewed. */
    public void customizeForm() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        if (!host.copilot()) {
            host.note("Customize a Form asks Copilot, and Copilot is off (Tools > Options > Miscellaneous > Copilot App). "
                    + "You can change resources/forms/<id>.json by hand.");
            return;
        }
        List<String> ids = CustomizeFormDialog.forms(root);
        if (ids.isEmpty()) {
            host.note("This project has no form in resources/forms yet. Make one with Tools > Laravel Tools > Form from "
                    + "PDF/DOCX.");
            return;
        }
        Matcher m = Pattern.compile("^resources/forms/([\\w.-]+)\\.json$").matcher(host.editorRel(root));
        CustomizeFormDialog.Request r = CustomizeFormDialog.show(ids, m.find() ? m.group(1) : lastForm, "the Copilot app");
        if (r == null) {
            return;
        }
        lastForm = r.id;
        host.user("Form " + r.id + ": " + r.text);
        host.running(true);
        work(() -> {
            String path = "resources/forms/" + r.id + ".json";
            try {
                Path file = root.resolve(path);
                String open = new NbIde().openText(file);
                String text = (open != null ? open : Files.readString(file)).replace("\r\n", "\n");
                Map<String, Object> form = Json.parseObjectOrNull(text.startsWith("\uFEFF") ? text.substring(1) : text);
                if (form == null || !(form.get("sections") instanceof List)) {
                    throw new IOException(path + " is not a valid form. Fix its JSON first.");
                }
                FormCustomizer.Result res = FormCustomizer.customize(host.copilotClient("Copilot customizes the form"),
                        form, r.text, null, List.of(), 60_000, msg -> ui(() -> host.status(msg)));
                if (res.changes.isEmpty()) {
                    ui(() -> host.result(root, "Customize a form", "The form was not changed: it is already like that, or "
                            + "Copilot did not find the field. Use the field's label or name, and ask for one thing at a "
                            + "time.", res.notes, List.of(), List.of()));
                    return;
                }
                String after = FormSchema.pretty(res.form);
                List<Change> changes = List.of(Change.edit(path, text, after, String.join("; ", res.changes)));
                ui(() -> host.result(root, "Customize a form (Copilot)", "Changes to " + path + ":\n- "
                        + String.join("\n- ", res.changes), res.notes, changes, List.of()));
            } catch (ChatClient.CancelledException ex) {
                ui(() -> host.note("Stopped; the form is as it was."));
            } catch (IOException | RuntimeException ex) {
                ui(() -> host.note("Customize a form: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }
    // ---------------------------------------------------------------- the visual builder

    private static final Map<Path, BuilderServer> BUILDERS = new ConcurrentHashMap<>();

    /**
     * 0.6.0: the Visual Builder, a drag-and-drop page builder in the browser (on 127.0.0.1 only). It makes Blade pages,
     * a controller with validation and the routes without AI; Copilot (when on) only helps with what the rules cannot
     * do from words. Built files come back here for review.
     */
    public void visualBuilder() {
        Path root = laravelRoot();
        if (root == null) {
            return;
        }
        String rel = host.editorRel(root);
        Matcher m = Pattern.compile("^resources/builder/([a-z0-9\\-]+)\\.json$").matcher(rel);
        String open = m.find() ? m.group(1) : "";
        work(() -> {
            try {
                BuilderServer s = BUILDERS.computeIfAbsent(root, r -> new BuilderServer(r, builderHost()));
                s.start();
                String url = s.url(open);
                ui(() -> host.note("Visual Builder for " + root.getFileName() + " is open in your browser. If it did not "
                        + "open, paste this address in the browser (only this computer can use it): " + url));
                browse(url);
            } catch (IOException | RuntimeException ex) {
                ui(() -> host.note("Visual Builder: " + ex.getMessage()));
            }
        });
    }


    private static void browse(String url) {
        try {
            if (java.awt.Desktop.isDesktopSupported() && java.awt.Desktop.getDesktop().isSupported(
                    java.awt.Desktop.Action.BROWSE)) {
                java.awt.Desktop.getDesktop().browse(java.net.URI.create(url));
                return;
            }
        } catch (IOException | RuntimeException ex) {
            // the IDE's way below
        }
        try {
            org.openide.awt.HtmlBrowser.URLDisplayer.getDefault().showURLExternal(new java.net.URL(url));
        } catch (java.net.MalformedURLException ex) {
            // the note has the address
        }
    }

    private BuilderServer.Host builderHost() {
        return new BuilderServer.Host() {
            @Override
            public LaravelExpert.Ai ai() {
                return host.copilot() ? host.expertAi() : null;
            }

            @Override
            public void review(Path root, String message, List<String> notes, List<Change> changes) {
                ui(() -> {
                    host.user("Visual Builder: build the page");
                    host.result(root, "Visual Builder (no AI)", message, notes, changes, List.of());
                });
            }

            @Override
            public void written(Path root, String message, ChangeJournal.Turn turn) {
                ui(() -> host.written(root, "Visual Builder (live)", message, List.of(), turn, List.of()));
            }

            @Override
            public String php() {
                return host.php();
            }

            @Override
            public Path schemaCache() {
                return LaravelEditor.schemaCache();
            }

            @Override
            public void open(Path file, int line) {
                new NbIde().open(file, line);
            }

            @Override
            public String readText(Path file) throws IOException {
                String open = new NbIde().openText(file);
                return open != null ? open : Files.readString(file);
            }

            @Override
            public boolean replaceOpen(Path file, String text) {
                return new NbIde().replaceOpenText(file, text);
            }
        };
    }
}
