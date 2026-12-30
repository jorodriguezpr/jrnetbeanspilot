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
    /** 0.16.0: "design a table" / "change the products table" / "diseña una tabla". */
    private static final Pattern ASK_TABLE = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:design|create|make|new|change|alter|modify|edit|"
            + "dise[nñ]a(?:r)?|crea(?:r)?|cambia(?:r)?|modifica(?:r)?|edita(?:r)?)\\b.*\\b(?:tables?|tablas?)\\b(?!.*\\b(?:grid|datos)\\b)"
            + "|^\\s*table\\s+designer\\b|^\\s*dise[nñ]ador\\s+de\\s+tablas\\b");
    /** 0.15.0: "make a data grid for orders" / "crea un grid de datos para pedidos". */
    private static final Pattern ASK_DATAGRID = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:make|create|build|generate|add|crea(?:r)?|haz|hacer"
            + "|genera(?:r)?|agrega(?:r)?)\\b.*\\b(?:data\\s*grid|datagrid|grid\\s+de\\s+datos|tabla\\s+de\\s+datos|data\\s*table)\\b");
    /** 0.14.0: "quick connect to an API" / "conexión rápida a una API". */
    private static final Pattern ASK_API_QUICK = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:quick\\s*connect|conexi[oó]n\\s+r[aá]pida"
            + "|conecta(?:r)?\\s+r[aá]pido)\\b");
    /** 0.14.0: "show the API functions" / "lista las funciones de la API". */
    private static final Pattern ASK_API_LIST = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:list|show|edit|open|lista(?:r)?|muestra(?:r)?"
            + "|ver|edita(?:r)?|abre|abrir)\\b.*\\b(?:api\\s+(?:functions|calls)|functions\\s+that\\s+call\\s+(?:an?\\s+)?apis?"
            + "|funciones\\s+(?:de\\s+)?(?:la\\s+|las\\s+)?apis?|llamadas\\s+(?:a\\s+)?(?:la\\s+|las\\s+)?apis?)\\b");
    /** 0.17.0: "show the app map" / "mapa de la aplicación". */
    private static final Pattern ASK_APPMAP = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:show|open|make|draw|list|muestra(?:r)?|abre|abrir|haz|ver)?\\b.*"
            + "\\b(?:app\\s*map|map\\s+of\\s+the\\s+(?:app|application|project)|mapa\\s+de\\s+la\\s+(?:app|aplicaci[oó]n)|mapa\\s+del\\s+proyecto)\\b");
    /** 0.17.0: "who can open each page" / "roles and access" / "permisos por rol". */
    private static final Pattern ASK_ACCESS = Pattern.compile("(?iu)\\b(?:routes?\\s*(?:&|and)\\s*access|roles?\\s*(?:x|and|&|by|per)\\s*pages?"
            + "|page\\s+access|access\\s+(?:control|rules|matrix)|who\\s+(?:can|may)\\s+open|permisos?\\s+(?:por|de)\\s+(?:rol|roles|p[aá]gina)"
            + "|roles?\\s+y\\s+(?:p[aá]ginas|permisos|acceso)|control\\s+de\\s+acceso|qui[eé]n\\s+puede\\s+abrir)\\b");
    /** 0.17.0: "edit the menu" / "menu editor" / "edita el menú". */
    private static final Pattern ASK_MENU = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:(?:make|create|build|edit|change|arrange|add|crea(?:r)?|haz|"
            + "edita(?:r)?|cambia(?:r)?|organiza(?:r)?)\\b.*\\b(?:the\\s+|a\\s+|el\\s+|un\\s+)?(?:app'?s\\s+)?(?:menu|men[uú]|navigation\\s+bar|navbar)(?![\\w\\u00C0-\\u024F])"
            + "|menu\\s+editor|editor\\s+de(?:l)?\\s+men[uú])");
    /** 0.17.0: "audit trail" / "keep records per user" / "auditoría". */
    private static final Pattern ASK_AUDIT = Pattern.compile("(?iu)\\b(?:audit\\s*(?:trail|log)|record\\s+ownership|own(?:ed)?\\s+records|records?\\s+per\\s+user"
            + "|history\\s+of\\s+changes|auditor[ií]a|historial\\s+de\\s+cambios|registros\\s+por\\s+usuario)\\b");
    /** 0.18.0: "make a dashboard" / "crea un panel de control". */
    private static final Pattern ASK_DASHBOARD = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:make|create|build|edit|change|add|design|open|crea(?:r)?|haz|hacer"
            + "|edita(?:r)?|cambia(?:r)?|agrega(?:r)?|dise[nñ]a(?:r)?|arma(?:r)?)\\b.*\\b(?:dashboard|panel\\s+de\\s+control|tablero(?:\\s+de\\s+control)?|cuadro\\s+de\\s+mando)\\b"
            + "|\\bdashboard\\s+builder\\b|\\bcreador\\s+de\\s+paneles\\b");
    /** 0.18.0: "query builder" / "build a query" / "crea una consulta". */
    private static final Pattern ASK_QUERYBUILDER = Pattern.compile("(?iu)\\b(?:query\\s+builder|visual\\s+query|constructor\\s+de\\s+consultas)\\b"
            + "|^\\s*(?:/expert\\s+)?(?:build|make|create|design|write|new|crea(?:r)?|haz|dise[nñ]a(?:r)?|arma(?:r)?)\\b.*\\b(?:an?\\s+|una?\\s+)?(?:query|consulta)\\b");
    /** 0.18.0: "translate the app" / "multi-language" / "traduce la aplicación". */
    private static final Pattern ASK_LANG = Pattern.compile("(?iu)\\b(?:multi[-\\s]?(?:language|lingual)|translat(?:e|ion|ions)\\b.*\\b(?:app|application|site|views?|pages?)"
            + "|languages?\\s+switcher|traduc(?:e|ir|ci[oó]n|ciones)\\b.*\\b(?:app|aplicaci[oó]n|sitio|vistas?|p[aá]ginas?)|varios\\s+idiomas|multi\\s*idioma|selector\\s+de\\s+idioma)");
    private static final Pattern ASK_QUERIES = Pattern.compile("(?iu)^\\s*(?:/expert\\s+)?(?:check|verify|revisa|verifica|comprueba)"
            + "\\b.*\\b(?:quer(?:y|ies)|consultas?|tables?\\s+and\\s+columns|tablas\\s+y\\s+columnas)\\b");

    /** The RAD tool a typed request asks for: "trace", "grid", "queries", or "" for none. */
    public static String radKind(String request) {
        return ASK_TRACE.matcher(request).find() ? "trace" : ASK_GRID.matcher(request).find() ? "grid"
                : ASK_QUERIES.matcher(request).find() ? "queries" : ASK_DATAGRID.matcher(request).find() ? "datagrid"
                : ASK_APPMAP.matcher(request).find() ? "appmap" : ASK_ACCESS.matcher(request).find() ? "access"
                : ASK_AUDIT.matcher(request).find() ? "audit" : ASK_DASHBOARD.matcher(request).find() ? "dashboard"
                : ASK_LANG.matcher(request).find() ? "lang" : ASK_QUERYBUILDER.matcher(request).find() ? "querybuilder"
                : ASK_MENU.matcher(request).find() ? "menu"
                : ASK_TABLE.matcher(request).find() ? "table"
                : ASK_API_QUICK.matcher(request).find() ? "apiquick"
                : ASK_API_LIST.matcher(request).find() ? "apifunctions" : ASK_API.matcher(request).find() ? "api" : "";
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
            case "table":
                tableDesigner();
                return true;
            case "datagrid":
                dataGrid();
                return true;
            case "appmap":
                appMap();
                return true;
            case "access":
                routesAccess();
                return true;
            case "menu":
                menuEditor();
                return true;
            case "audit":
                auditTrail();
                return true;
            case "dashboard":
                dashboard();
                return true;
            case "querybuilder":
                queryBuilder();
                return true;
            case "lang":
                languages();
                return true;
            case "apiquick":
                quickConnect();
                return true;
            case "apifunctions":
                apiFunctions();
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
        addGridAction(root, file, caret, "");
    }

    /**
     * The grid button dialog for the grids of a file (the editor's, or a page of the Visual Builder); {@code tableId}:
     * that grid first (all of the file's grids are offered when it is not found).
     */
    void addGridAction(Path root, String file, int caret, String tableId) {
        if (!idle()) {
            return;
        }
        host.running(true);
        host.status("Grid button: reading the grid, its route, its controller and its buttons ...");
        work(() -> {
            try {
                RadProject p = rad(root);
                GridAction ga = new GridAction(p);
                List<GridAction.Grid> grids = ga.grids(file, caret);
                if (tableId != null && !tableId.isEmpty()) {
                    List<GridAction.Grid> chosen = new ArrayList<>();
                    for (GridAction.Grid g : grids) {
                        if (g.tableId.equals(tableId)) {
                            chosen.add(g);
                        }
                    }
                    if (!chosen.isEmpty()) {
                        grids = chosen;
                    }
                }
                if (grids.isEmpty()) {
                    ui(() -> host.note("Add a grid button: no DataTables grid ($('#id').DataTable({...}) with an ajax URL) was found in "
                            + file + (file.endsWith(".blade.php") ? " or the pages that include it" : " or the views that call it")
                            + "."));
                    return;
                }
                DbSchema db = DbSchema.cached(root, "", LaravelEditor.schemaCache());
                List<GridAction.Grid> offered = grids;
                GridActionDialog.Choice ch = onEdt(() -> GridActionDialog.show(ga, offered, g -> {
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
        connectApi(null);
    }

    /** The wizard, empty or with a spec from Quick connect (secrets included). */
    private void connectApi(ApiSpec start) {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        host.status("Connect to an API: reading the models and the APIs made before ...");
        work(() -> {
            boolean quick = false;
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root));
                Map<String, ApiSpec> saved = savedSpecs(root);
                Map<String, List<String>> models = modelColumns(root, p);
                ApiSpec spec = onEdt(() -> ApiClientWizard.show(saved, models, p.auth, start));
                if (spec == ApiClientWizard.QUICK) {
                    quick = true;
                    return;
                }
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
                boolean q = quick;
                ui(() -> {
                    host.running(false);
                    if (q) {
                        quickConnect();
                    }
                });
            }
        });
    }

    /** The APIs described before (.jrpilot/api/*.json), by name. */
    private static Map<String, ApiSpec> savedSpecs(Path root) throws IOException {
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
        return saved;
    }

    /** The models of the project and their columns (database, migrations, or $fillable). */
    private static Map<String, List<String>> modelColumns(Path root, LaravelProfile p) {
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
        return models;
    }

    /** The controllers under app/Http/Controllers, as Api/BillingController (without .php and the base Controller). */
    private static List<String> controllers(Path root) throws IOException {
        List<String> out = new ArrayList<>();
        Path dir = root.resolve("app/Http/Controllers");
        if (!Files.isDirectory(dir)) {
            return out;
        }
        try (java.util.stream.Stream<Path> files = Files.walk(dir)) {
            files.filter(f -> f.toString().endsWith(".php")).forEach(f -> {
                String rel = dir.relativize(f).toString().replace('\\', '/').replaceFirst("\\.php$", "");
                if (!rel.equals("Controller") && rel.matches("(?:[A-Z]\\w*/)*[A-Z]\\w*")) {
                    out.add(rel);
                }
            });
        }
        out.sort(String::compareToIgnoreCase);
        return out;
    }

    /**
     * 0.14.0: "Quick connect to an API": one screen to type the URL and the sign-in and Connect; the code is made from
     * the real answer: the client and data classes, a function in a new or an existing controller with its route,
     * and optionally a new model (migration + class) or an existing one that saves the answer. Reviewed before writing.
     */
    public void quickConnect() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        host.status("Quick connect: reading the controllers, models and the APIs made before ...");
        work(() -> {
            ApiSpec[] toWizard = {null};
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root));
                Map<String, ApiSpec> saved = savedSpecs(root);
                Map<String, List<String>> models = modelColumns(root, p);
                List<String> ctls = controllers(root);
                QuickConnectDialog.Result r = onEdt(() -> QuickConnectDialog.show(saved, models, ctls, p.apiRoutes, p.auth));
                if (r == null) {
                    return;
                }
                if (r.wizard) {
                    toWizard[0] = r.spec;
                    return;
                }
                List<Change> changes = new ArrayList<>();
                List<String> notes = new ArrayList<>();
                ApiSpec.Endpoint e = r.spec.endpoints.stream().filter(x -> x.name.equals(r.endpoint)).findFirst().orElseThrow();
                if (r.model.equals("new")) {
                    net.microrepair.jrnetbeanspilot.laravel.apiclient.ModelFromApi m =
                            net.microrepair.jrnetbeanspilot.laravel.apiclient.ModelFromApi.plan(e.record(), r.newModel, r.newKey);
                    e.mappings.removeIf(x -> x.model.equals(m.model));
                    e.mappings.add(m.mapping());
                    String stamp = java.time.LocalDateTime.now().format(java.time.format.DateTimeFormatter.ofPattern("yyyy_MM_dd_HHmmss"));
                    changes.addAll(m.files(p::exists, stamp));
                    notes.add("Run php artisan migrate to make the " + m.table + " table" + (m.keyColumn.isEmpty() ? "."
                            : " (rows are found again by " + m.keyColumn + ", so saving twice updates them)."));
                }
                net.microrepair.jrnetbeanspilot.laravel.apiclient.ControllerApiWriter w =
                        new net.microrepair.jrnetbeanspilot.laravel.apiclient.ControllerApiWriter(p, r.spec, r.endpoint, r.target);
                changes.addAll(w.generate());
                notes.addAll(w.notes);
                StringBuilder msg = new StringBuilder();
                msg.append(e.method).append(" ").append(r.spec.baseUrl).append(e.path).append(" as a function of ").append(r.target.controller)
                        .append(" (no AI):\n\n");
                for (String line : w.made) {
                    msg.append("- ").append(line).append("\n");
                }
                if (w.made.isEmpty()) {
                    msg.append("- ").append(r.target.controller).append("@").append(e.name).append(" (no route)\n");
                }
                msg.append("\nThe ").append(r.spec.name).append(" client: ").append(r.spec.folder()).append("/").append(r.spec.clientClass())
                        .append(".php (sign-in in .env).\nSee and edit every API function: Laravel Tools > API Functions.");
                ui(() -> {
                    host.user("Quick connect: " + e.method + " " + e.path + " -> " + r.target.controller + "@" + e.name);
                    host.result(root, "Quick connect to an API (no AI)", msg.toString().strip(), notes, changes, List.of());
                });
            } catch (Exception ex) {
                ui(() -> host.note("Quick connect: " + ex.getMessage()));
            } finally {
                ui(() -> {
                    host.running(false);
                    if (toWizard[0] != null) {
                        connectApi(toWizard[0]);
                    }
                });
            }
        });
    }

    /**
     * 0.16.0: the table designer: a new table (migration, model, and optionally CRUD pages or a data grid), or the
     * changes of a table that is there (one migration with its undo; the model follows; new columns go to the forms).
     */
    public void tableDesigner() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        String file = host.editorRel(root);
        host.running(true);
        host.status("Table designer: reading the models and tables ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root));
                DbSchema db = DbSchema.cached(root, "", LaravelEditor.schemaCache());
                List<String> models = net.microrepair.jrnetbeanspilot.laravel.expert.GridGenerator.models(p);
                List<String> tables = new ArrayList<>(p.tables.keySet());
                if (db != null) {
                    for (DbSchema.Table t : db.tables) {
                        if (!tables.contains(t.qualified())) {
                            tables.add(t.qualified());
                        }
                    }
                }
                tables.sort(String::compareToIgnoreCase);
                java.util.regex.Matcher fm = java.util.regex.Pattern.compile("^app/Models/(\\w+)\\.php$").matcher(file);
                String preferred = fm.find() ? fm.group(1) : "";
                net.microrepair.jrnetbeanspilot.laravel.expert.TableDesigner.Design d = onEdt(() -> TableDesignerDialog.show(models, tables, preferred,
                        m -> net.microrepair.jrnetbeanspilot.laravel.expert.TableDesigner.of(p, m, db),
                        x -> new net.microrepair.jrnetbeanspilot.laravel.expert.TableDesigner(p, x).problem()));
                if (d == null) {
                    return;
                }
                net.microrepair.jrnetbeanspilot.laravel.expert.TableDesigner td = new net.microrepair.jrnetbeanspilot.laravel.expert.TableDesigner(p, d);
                List<Change> changes = td.generate();
                String msg = (d.existing ? "The changes of the " + d.table + " table" : "The new " + d.table + " table and the " + d.model + " model")
                        + (d.make.equals("crud") ? ", with CRUD pages" : d.make.equals("grid") ? ", with a data grid" : "") + " (no AI). "
                        + "After applying: php artisan migrate" + (d.existing ? " (php artisan migrate:rollback undoes it)." : ".");
                ui(() -> {
                    host.user((d.existing ? "Change the table " : "New table ") + d.table);
                    host.result(root, "Table designer (no AI)", msg, td.notes, changes, List.of());
                });
            } catch (Exception ex) {
                ui(() -> host.note("Table designer: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /**
     * 0.15.0: "Data Grid for a Model": a server-side DataTables page for a model with search, filters, sorting,
     * totals, add / edit / view in a window, inline edit, delete, bulk delete, export (Excel, CSV, PDF, print) and
     * import (CSV, Excel, JSON). Made by rules; reviewed before writing.
     */
    public void dataGrid() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        String file = host.editorRel(root);
        host.running(true);
        host.status("Data grid: reading the models and their columns ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root));
                DbSchema db = DbSchema.cached(root, "", LaravelEditor.schemaCache());
                List<String> models = net.microrepair.jrnetbeanspilot.laravel.expert.GridGenerator.models(p);
                java.util.regex.Matcher fm = java.util.regex.Pattern.compile("^app/Models/(\\w+)\\.php$").matcher(file);
                String preferred = fm.find() ? fm.group(1) : "";
                net.microrepair.jrnetbeanspilot.laravel.expert.GridGenerator.Spec spec = onEdt(() -> GridDialog.show(models, preferred,
                        m -> net.microrepair.jrnetbeanspilot.laravel.expert.GridGenerator.forModel(p, m, db)));
                if (spec == null) {
                    return;
                }
                net.microrepair.jrnetbeanspilot.laravel.expert.GridGenerator g = new net.microrepair.jrnetbeanspilot.laravel.expert.GridGenerator(p, spec);
                List<Change> changes = g.generate();
                StringBuilder msg = new StringBuilder();
                msg.append("The data grid of ").append(spec.entity.model).append(" (no AI):\n\n");
                msg.append("- page: ").append(spec.url).append(" (route ").append(g.routeName()).append(".index)\n");
                msg.append("- ").append(spec.controller).append(": data, add / edit").append(spec.inline ? " / inline edit" : "")
                        .append(spec.delete ? ", delete" : "").append(spec.bulk ? ", bulk delete" : "")
                        .append(spec.export.isEmpty() ? "" : ", export " + String.join(", ", spec.export))
                        .append(spec.importOn ? ", import CSV / Excel / JSON" : "").append("\n");
                long shown = spec.columns.stream().filter(c -> c.show).count();
                msg.append("- ").append(shown).append(" columns shown");
                long totals = spec.columns.stream().filter(c -> c.show && c.total).count();
                msg.append(totals > 0 ? ", " + totals + " with a total in the footer" : "").append("\n");
                msg.append("\nOpen ").append(spec.url).append(" in your app after applying (php artisan serve).");
                ui(() -> {
                    host.user("Data grid for " + spec.entity.model);
                    host.result(root, "Data grid (no AI)", msg.toString(), g.notes, changes, List.of());
                });
            } catch (Exception ex) {
                ui(() -> host.note("Data grid: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    // ---------------------------------------------------------------- 0.17.0: app map, access, menu, audit

    /** The route names of config/jrmenu.php; null when the app has no menu. */
    private static java.util.Set<String> menuRoutes(LaravelProfile p) {
        if (!p.exists(net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder.FILE)) {
            return null;
        }
        java.util.Set<String> out = new java.util.LinkedHashSet<>();
        for (net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder.Item i : net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder.current(p).items) {
            if (!i.route.isEmpty()) {
                out.add(i.route);
            }
        }
        return out;
    }

    /** config/jraccess.php when the app has it; null when not. */
    private static net.microrepair.jrnetbeanspilot.laravel.expert.AccessConfig accessOf(LaravelProfile p) {
        String t = p.read(net.microrepair.jrnetbeanspilot.laravel.expert.AccessConfig.FILE);
        return t.isEmpty() ? null : net.microrepair.jrnetbeanspilot.laravel.expert.AccessConfig.parse(t);
    }

    /**
     * 0.17.0: the App map: every page and route with its controller, views, models, middleware and who may open it;
     * the models; the views nothing opens; warnings (data guests can change, a missing controller). No AI.
     */
    public void appMap() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        host.status("App map: reading the routes, controllers, models and views ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root));
                net.microrepair.jrnetbeanspilot.laravel.rad.AppMap map = net.microrepair.jrnetbeanspilot.laravel.rad.AppMap.of(rad(root), accessOf(p), menuRoutes(p));
                List<RadResultsWindow.Row> rows = new ArrayList<>();
                for (net.microrepair.jrnetbeanspilot.laravel.rad.AppMap.Entry e : map.entries) {
                    rows.add(new RadResultsWindow.Row(e.kind, e.text, e.depth, e.file, e.line));
                }
                String md = map.markdown(root.getFileName().toString());
                ui(() -> {
                    host.user("App map");
                    host.result(root, "App map (no AI)", map.summary + "\n\nThe map is open in its own window: double-click a line to open "
                            + "its file. Copy gives it as Markdown.", List.of(), List.of(), List.of());
                    RadResultsWindow.show("App map: " + root.getFileName(), map.summary, rows, root, md);
                });
            } catch (Exception ex) {
                ui(() -> host.note("App map: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /**
     * 0.17.0: Routes & Access: roles x pages in config/jraccess.php, checked on every web page; a Users & roles page,
     * @jrcan for Blade, jraccess:role, feature tests. Reviewed before writing.
     */
    public void routesAccess() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        host.status("Routes & Access: reading the routes and config/jraccess.php ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root)).withDatabase(DbSchema.cached(root, "", LaravelEditor.schemaCache()));
                net.microrepair.jrnetbeanspilot.laravel.expert.AccessConfig current = net.microrepair.jrnetbeanspilot.laravel.expert.AccessGenerator.current(p);
                List<net.microrepair.jrnetbeanspilot.laravel.rad.AppMap.Page> pages = net.microrepair.jrnetbeanspilot.laravel.rad.AppMap.accessPages(rad(root).routes(), current);
                String own = net.microrepair.jrnetbeanspilot.laravel.expert.AccessGenerator.ownRoles(p);
                AccessDialog.Result r = onEdt(() -> AccessDialog.show(current, pages, own));
                if (r == null) {
                    return;
                }
                net.microrepair.jrnetbeanspilot.laravel.expert.AccessGenerator g = new net.microrepair.jrnetbeanspilot.laravel.expert.AccessGenerator(p, r.config);
                g.usersPage = r.usersPage;
                g.tests = r.tests;
                List<Change> changes = g.generate();
                String msg = "Routes & Access (no AI): " + r.config.roles.size() + " roles, " + r.config.pages.size() + " page rules; a page "
                        + "without a rule: " + r.config.policy + ". After applying: php artisan migrate (when the users get the role column)"
                        + (r.usersPage ? ", then php artisan jraccess:role you@example.com " + r.config.superRole + " and open /access/users." : ".");
                ui(() -> {
                    host.user("Routes & Access");
                    host.result(root, "Routes & Access (no AI)", msg, g.notes, changes, List.of());
                });
            } catch (Exception ex) {
                ui(() -> host.note("Routes & Access: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /** 0.17.0: the Menu Editor: config/jrmenu.php and one partial in the layout; pages the user may not open are left out. */
    public void menuEditor() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        host.status("Menu editor: reading the pages and the layouts ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root));
                net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder.Spec current = net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder.current(p);
                java.util.Map<String, String> pages = new java.util.LinkedHashMap<>();
                for (net.microrepair.jrnetbeanspilot.laravel.rad.RouteMap.Route rt : net.microrepair.jrnetbeanspilot.laravel.rad.AppMap.menuPages(rad(root).routes())) {
                    pages.put(rt.name, "/" + rt.uri);
                }
                List<String> layouts = net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder.layouts(p);
                net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder.Spec s = onEdt(() -> MenuDialog.show(current, pages, layouts,
                        l -> p.read(l).matches("(?s).*@include\\(\\s*['\"]layouts\\.navigation['\"]\\s*\\).*")));
                if (s == null) {
                    return;
                }
                net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder g = new net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder(p, s);
                List<Change> changes = g.generate();
                long groups = s.items.stream().map(i -> i.group).filter(x -> !x.isBlank()).distinct().count();
                String msg = "The menu (no AI): " + s.items.size() + " links" + (groups > 0 ? " in " + groups + (groups == 1 ? " group" : " groups") : "")
                        + (s.layout.isEmpty() ? "; not put in a layout (@include('vendor.jrmenu.menu') shows it)." : ", at the top of " + s.layout + ".");
                ui(() -> {
                    host.user("Menu editor");
                    if (changes.isEmpty()) {
                        host.note("Menu editor: nothing to change, the menu is already like this.");
                    } else {
                        host.result(root, "Menu editor (no AI)", msg, g.notes, changes, List.of());
                    }
                });
            } catch (Exception ex) {
                ui(() -> host.note("Menu editor: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /** 0.17.0: Audit trail & record ownership per model, and the Audit trail page. */
    public void auditTrail() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        host.status("Audit trail: reading the models ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root)).withDatabase(DbSchema.cached(root, "", LaravelEditor.schemaCache()));
                net.microrepair.jrnetbeanspilot.laravel.expert.AuditGenerator g = net.microrepair.jrnetbeanspilot.laravel.expert.AuditGenerator.of(p);
                boolean access = p.exists(net.microrepair.jrnetbeanspilot.laravel.expert.AccessConfig.FILE);
                Boolean ok = onEdt(() -> AuditDialog.show(g, access));
                if (ok == null || !ok) {
                    return;
                }
                List<Change> changes = g.generate();
                long audited = g.models.stream().filter(m -> m.audit).count();
                long owned = g.models.stream().filter(m -> m.own).count();
                String msg = "Audit trail & ownership (no AI): " + audited + (audited == 1 ? " model" : " models") + " audited, " + owned
                        + (owned == 1 ? " model" : " models") + " kept per user." + (g.viewer ? " After applying: php artisan migrate, then open /audit." : "");
                ui(() -> {
                    host.user("Audit trail & ownership");
                    if (changes.isEmpty()) {
                        host.note("Audit trail: nothing to change, the models are already like this.");
                    } else {
                        host.result(root, "Audit trail & ownership (no AI)", msg, g.notes, changes, List.of());
                    }
                });
            } catch (Exception ex) {
                ui(() -> host.note("Audit trail: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    // ---------------------------------------------------------------- 0.18.0: dashboard, query builder, languages

    /** 0.18.0: the Dashboard builder: numbers, charts, latest records and saved queries on one page. */
    public void dashboard() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        host.status("Dashboard: reading the models and the routes ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root)).withDatabase(DbSchema.cached(root, "", LaravelEditor.schemaCache()));
                net.microrepair.jrnetbeanspilot.laravel.expert.AppData data = net.microrepair.jrnetbeanspilot.laravel.expert.AppData.of(p);
                List<String> taken = new ArrayList<>();
                List<String> routes = new ArrayList<>();
                for (net.microrepair.jrnetbeanspilot.laravel.rad.RouteMap.Route rt : rad(root).routes().routes) {
                    if (rt.name == null || !rt.name.startsWith("jrdashboard.")) {
                        taken.add(rt.uri.replaceAll("^/+|/+$", ""));
                    }
                }
                for (net.microrepair.jrnetbeanspilot.laravel.rad.RouteMap.Route rt : net.microrepair.jrnetbeanspilot.laravel.rad.AppMap.menuPages(rad(root).routes())) {
                    routes.add(rt.name);
                }
                net.microrepair.jrnetbeanspilot.laravel.expert.DashboardGenerator.Spec current = net.microrepair.jrnetbeanspilot.laravel.expert.DashboardGenerator.current(p, p.read("routes/web.php"));
                if (!p.exists(net.microrepair.jrnetbeanspilot.laravel.expert.DashboardGenerator.FILE)) {
                    current.url = net.microrepair.jrnetbeanspilot.laravel.expert.DashboardGenerator.freeUrl(taken);
                }
                List<String> queries = new ArrayList<>(net.microrepair.jrnetbeanspilot.laravel.expert.QueryDesigner.saved(root).keySet());
                boolean menu = p.exists(net.microrepair.jrnetbeanspilot.laravel.expert.MenuBuilder.FILE);
                net.microrepair.jrnetbeanspilot.laravel.expert.DashboardGenerator.Spec s = onEdt(() -> DashboardDialog.show(current, data, routes, queries, menu,
                        x -> new net.microrepair.jrnetbeanspilot.laravel.expert.DashboardGenerator(p, data, x, taken).problem()));
                if (s == null) {
                    return;
                }
                net.microrepair.jrnetbeanspilot.laravel.expert.DashboardGenerator g = new net.microrepair.jrnetbeanspilot.laravel.expert.DashboardGenerator(p, data, s, taken);
                List<Change> changes = g.generate();
                String msg = "The dashboard (no AI): " + s.widgets.size() + " widgets at " + s.url + (s.auth ? " (logged-in users)" : "") + ".";
                ui(() -> {
                    host.user("Dashboard builder");
                    if (changes.isEmpty()) {
                        host.note("Dashboard: nothing to change, it is already like this.");
                    } else {
                        host.result(root, "Dashboard builder (no AI)", msg, g.notes, changes, List.of());
                    }
                });
            } catch (Exception ex) {
                ui(() -> host.note("Dashboard: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /** 0.18.0: the visual Query builder: a class of app/Queries (and a JSON / CSV page), with a preview of its rows. */
    public void queryBuilder() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        host.status("Query builder: reading the tables ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root)).withDatabase(DbSchema.cached(root, "", LaravelEditor.schemaCache()));
                net.microrepair.jrnetbeanspilot.laravel.expert.AppData data = net.microrepair.jrnetbeanspilot.laravel.expert.AppData.of(p);
                if (data.sources.isEmpty()) {
                    ui(() -> host.note("Query builder: no tables were found (no models or migrations, and the database was not read)."));
                    return;
                }
                java.util.Map<String, net.microrepair.jrnetbeanspilot.laravel.expert.QueryDesigner.Spec> saved = net.microrepair.jrnetbeanspilot.laravel.expert.QueryDesigner.saved(root);
                String php = host.php();
                QueryDialog.Result r = onEdt(() -> QueryDialog.show(saved, data,
                        x -> {
                            net.microrepair.jrnetbeanspilot.laravel.expert.QueryDesigner d = new net.microrepair.jrnetbeanspilot.laravel.expert.QueryDesigner(p, data, x);
                            String problem = d.problem();
                            return problem.isEmpty() ? d.code() : "!" + problem;
                        },
                        (x, params) -> {
                            try {
                                return new net.microrepair.jrnetbeanspilot.laravel.expert.QueryDesigner(p, data, x).preview(php, params, 50, new CommandRunner(), 60);
                            } catch (IOException ex) {
                                return java.util.Map.of("error", String.valueOf(ex.getMessage()));
                            }
                        }));
                if (r == null) {
                    return;
                }
                net.microrepair.jrnetbeanspilot.laravel.expert.QueryDesigner g = new net.microrepair.jrnetbeanspilot.laravel.expert.QueryDesigner(p, data, r.spec);
                g.tests = r.tests;
                g.force = r.force;
                List<Change> changes = g.generate();
                String msg = "The query " + r.spec.name + " (no AI): app/Queries/" + r.spec.name + ".php with query() and get()"
                        + (r.spec.page ? "; its page: /queries/" + net.microrepair.jrnetbeanspilot.laravel.expert.QueryDesigner.slug(r.spec.name) + " (JSON, ?format=csv)" : "") + ".";
                ui(() -> {
                    host.user("Query builder");
                    if (changes.isEmpty()) {
                        host.note(g.notes.isEmpty() ? "Query builder: nothing to change, the query is already like this." : "Query builder: " + String.join(" ", g.notes));
                    } else {
                        host.result(root, "Query builder (no AI)", msg, g.notes, changes, List.of());
                    }
                });
            } catch (Exception ex) {
                ui(() -> host.note("Query builder: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    // ---------------------------------------------------------------- 0.19.0: no migrations

    /** 0.19.0: turns the no migrations mode of this project on or off (DB_NO_MIGRATIONS in its .env). */
    public void noMigrationsMode() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        boolean on = net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.enabled(root);
        String text = on
                ? "No migrations mode is ON for this project (.env: DB_NO_MIGRATIONS=true).\n\n"
                + "The tools write SQL scripts in database/sql/ instead of migrations.\n\nTurn it off (the tools write migrations again)?"
                : "No migrations mode: for projects whose database is changed with SQL run by hand.\n\n"
                + "- Every tool that makes a migration (Table Designer, CRUD, grids, access, audit trail, API models,\n"
                + "  Visual Builder, form pages, add a field, error fixes, Copilot's answers) writes a SQL script\n"
                + "  in database/sql/ instead, with the exact SQL of your connection (read with Laravel's pretend\n"
                + "  mode: nothing is run).\n"
                + "- The script is safe to run twice: it checks first that each table, column or index does not exist.\n"
                + "- Anything that drops, renames or changes existing columns or tables is written as comments\n"
                + "  and is never run unless you remove the comment marks.\n"
                + "- You run the script in your SQL tool, or with the Run button (it asks first).\n\n"
                + "It adds DB_NO_MIGRATIONS=true to the project's .env (you review it first). Turn it on?";
        Object[] options = on ? new Object[] {"Turn it off", "Keep it on"} : new Object[] {"Turn it on", "Cancel"};
        int a = javax.swing.JOptionPane.showOptionDialog(null, text, "No migrations mode", javax.swing.JOptionPane.DEFAULT_OPTION,
                javax.swing.JOptionPane.QUESTION_MESSAGE, null, options, options[on ? 1 : 0]);
        if (a != 0) {
            return;
        }
        try {
            Change c = net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.envChange(root, !on);
            host.user("No migrations mode " + (on ? "off" : "on"));
            if (c == null) {
                host.note("No migrations mode: the .env already says so.");
                return;
            }
            List<String> notes = new ArrayList<>();
            if (!on) {
                notes.add("To also block php artisan migrate and the commands that drop tables (migrate:fresh, refresh, reset, "
                        + "rollback, db:wipe), use Laravel Tools > Protect My Database.");
                notes.add("If the project caches its config (php artisan config:cache), run php artisan config:clear after "
                        + "the change.");
            }
            host.result(root, "No migrations mode (no AI)", on ? "No migrations mode OFF: the tools write migrations again."
                    : "No migrations mode ON: the tools write SQL scripts in database/sql/ instead of migrations.", notes,
                    List.of(c), List.of());
        } catch (IOException ex) {
            host.note("No migrations mode: " + ex.getMessage());
        }
    }

    /** 0.19.0: runs a SQL script on the project's database (the open .sql file, or one chosen), after asking. */
    public void runSqlScript() {
        Path root = laravelRoot();
        if (root == null) {
            return;
        }
        Path file = null;
        String open = host.editorRel(root);
        if (open != null && open.toLowerCase(Locale.ROOT).endsWith(".sql")) {
            file = root.resolve(open);
        } else {
            Path dir = root.resolve(net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.DIR);
            javax.swing.JFileChooser fc = new javax.swing.JFileChooser(Files.isDirectory(dir) ? dir.toFile() : root.toFile());
            fc.setDialogTitle("Run a SQL script on the database");
            fc.setFileFilter(new javax.swing.filechooser.FileNameExtensionFilter("SQL scripts (*.sql)", "sql"));
            if (fc.showOpenDialog(null) != javax.swing.JFileChooser.APPROVE_OPTION) {
                return;
            }
            file = fc.getSelectedFile().toPath();
        }
        host.user("Run SQL script: " + file.getFileName());
        SqlScriptRun.run(root, host.php(), List.of(file), host::note);
    }

    /** 0.19.0: adds (or removes) the guard that blocks the Laravel commands that could delete or change tables. */
    public void protectDatabase() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        Path provider = root.resolve(net.microrepair.jrnetbeanspilot.laravel.expert.DbProtect.PROVIDER);
        boolean installed;
        try {
            installed = Files.isRegularFile(provider)
                    && net.microrepair.jrnetbeanspilot.laravel.expert.DbProtect.installed(Files.readString(provider));
        } catch (IOException ex) {
            host.note("Protect my database: " + ex.getMessage());
            return;
        }
        boolean prohibit = net.microrepair.jrnetbeanspilot.laravel.expert.DbProtect.hasProhibit(root);
        String text = installed
                ? "The database protection is in app/Providers/AppServiceProvider.php.\n\nRemove it?"
                : "Protect my database: adds a few lines to app/Providers/AppServiceProvider.php (boot) that make\n"
                + "Laravel refuse these commands:\n\n"
                + "- always: migrate:fresh, migrate:refresh, migrate:reset, migrate:rollback, db:wipe\n"
                + (prohibit ? "  (with Laravel's own DB::prohibitDestructiveCommands() too)\n" : "")
                + "- while the .env says DB_NO_MIGRATIONS=true (no migrations mode): migrate and migrate:install\n\n"
                + "The lines are marked and can be removed with this same tool. You review the change first.\n\nAdd it?";
        Object[] options = installed ? new Object[] {"Remove it", "Keep it"} : new Object[] {"Add it", "Cancel"};
        int a = javax.swing.JOptionPane.showOptionDialog(null, text, "Protect my database", javax.swing.JOptionPane.DEFAULT_OPTION,
                javax.swing.JOptionPane.QUESTION_MESSAGE, null, options, options[installed ? 1 : 0]);
        if (a != 0) {
            return;
        }
        try {
            Change c = net.microrepair.jrnetbeanspilot.laravel.expert.DbProtect.change(root, !installed);
            host.user("Protect my database" + (installed ? ": remove" : ""));
            if (c == null) {
                host.note("Protect my database: nothing to change.");
                return;
            }
            List<String> notes = new ArrayList<>();
            if (!installed) {
                notes.add("Test it: php artisan migrate:fresh must now stop with \"Blocked by the database protection\" (nothing is run).");
                if (!net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.enabled(root)) {
                    notes.add("Plain php artisan migrate is blocked only in no migrations mode (Laravel Tools > No Migrations Mode).");
                }
                notes.add("The check of DB_NO_MIGRATIONS reads the .env: with a cached config (php artisan config:cache) only the "
                        + "always-blocked commands stay blocked.");
            }
            host.result(root, "Protect my database (no AI)", installed ? "Removes the database protection from AppServiceProvider."
                    : "Blocks the Laravel commands that could delete or change tables.", notes, List.of(c), List.of());
        } catch (IOException ex) {
            host.note("Protect my database: " + ex.getMessage());
        }
    }

    /** 0.18.0: Languages: texts in __(), lang/{locale}.json edited in a table, a language switcher on every page. */
    public void languages() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.running(true);
        host.status("Languages: reading the views and the translations ...");
        work(() -> {
            try {
                LaravelProfile p = LaravelProfile.of(root, info(root));
                net.microrepair.jrnetbeanspilot.laravel.expert.LangGenerator.Spec current = net.microrepair.jrnetbeanspilot.laravel.expert.LangGenerator.current(p);
                java.util.Map<String, Integer> views = net.microrepair.jrnetbeanspilot.laravel.expert.LangGenerator.views(p);
                net.microrepair.jrnetbeanspilot.laravel.expert.LangGenerator.Spec s = onEdt(() -> LangDialog.show(current, views,
                        wrap -> net.microrepair.jrnetbeanspilot.laravel.expert.LangGenerator.texts(p, wrap)));
                if (s == null) {
                    return;
                }
                net.microrepair.jrnetbeanspilot.laravel.expert.LangGenerator g = new net.microrepair.jrnetbeanspilot.laravel.expert.LangGenerator(p, s);
                List<Change> changes = g.generate();
                String msg = "Languages (no AI): " + String.join(", ", s.locales.values()) + (s.wrap.isEmpty() ? "" : "; texts put in __() in "
                        + s.wrap.size() + (s.wrap.size() == 1 ? " view" : " views")) + ".";
                ui(() -> {
                    host.user("Languages");
                    if (changes.isEmpty()) {
                        host.note("Languages: nothing to change.");
                    } else {
                        host.result(root, "Languages (no AI)", msg, g.notes, changes, List.of());
                    }
                });
            } catch (Exception ex) {
                ui(() -> host.note("Languages: " + ex.getMessage()));
            } finally {
                ui(() -> host.running(false));
            }
        });
    }

    /** 0.14.0: "API Functions": every function of app/ that calls an API, to edit, open or call. */
    public void apiFunctions() {
        Path root = laravelRoot();
        if (root == null || !idle()) {
            return;
        }
        host.status("API functions: reading app/ ...");
        work(() -> {
            try {
                List<net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.Function> rows = scanApiCalls(root);
                ui(() -> {
                    host.status("");
                    ApiFunctionsWindow.show(root.getFileName().toString(), rows, apiActions(root));
                });
            } catch (Exception ex) {
                ui(() -> host.note("API functions: " + ex.getMessage()));
            }
        });
    }

    private static List<net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.Function> scanApiCalls(Path root) throws IOException {
        List<String> clients = new ArrayList<>();
        for (ApiSpec s : savedSpecs(root).values()) {
            clients.add(s.namespace() + "\\" + s.clientClass());
        }
        return net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.scan(root, clients);
    }

    private ApiFunctionsWindow.Actions apiActions(Path root) {
        return new ApiFunctionsWindow.Actions() {
            @Override
            public void open(net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.Function f) {
                new NbIde().open(root.resolve(f.file), f.line);
            }

            @Override
            public void edit(net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.Function f) {
                editApiFunction(root, f.file, f.method);
            }

            @Override
            public void call(net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.Function f) {
                callApiFunction(root, f);
            }

            @Override
            public void add() {
                quickConnect();
            }

            @Override
            public List<net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.Function> refresh() throws Exception {
                return scanApiCalls(root);
            }
        };
    }

    /** The text of a project file: the editor's when it is open (unsaved changes included), else the disk's. */
    private static String fileText(Path file) throws IOException {
        String open = new NbIde().openText(file);
        return open != null ? open : Files.readString(file, java.nio.charset.StandardCharsets.UTF_8);
    }

    /** 0.14.0: the API code editor for one function of a file. */
    void editApiFunction(Path root, String rel, String method) {
        Path file = root.resolve(rel);
        String text;
        try {
            text = fileText(file);
        } catch (IOException ex) {
            host.note("Could not read " + rel + ": " + ex.getMessage());
            return;
        }
        net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.Part part = net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.find(text, method);
        if (part == null) {
            host.note(method + "() is no longer in " + rel + ": refresh the API functions.");
            return;
        }
        String[] current = {part.text.replace("\r\n", "\n"), method};
        ApiCodeEditor.show("Edit " + rel.replaceFirst("^.*/", "").replaceFirst("\\.php$", "") + "@" + method, rel + ":" + part.line, current[0],
                new ApiCodeEditor.Actions() {
                    @Override
                    public String update(String function) {
                        try {
                            String now = fileText(file);
                            String after = net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.replace(now, current[1], current[0], function);
                            ChangeJournal j = new ChangeJournal(root, () -> false);
                            j.begin();
                            j.file(file);
                            if (!new NbIde().replaceOpenText(file, after)) {
                                Files.writeString(file, after, java.nio.charset.StandardCharsets.UTF_8);
                            }
                            ChangeJournal.Turn t = j.end();
                            String name = net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.nameOf(function);
                            current[0] = net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.find(after, name).text.replace("\r\n", "\n");
                            current[1] = name;
                            ui(() -> host.written(root, "API code editor", "Updated " + name + "() in " + rel + ".", List.of(), t, List.of()));
                            return "";
                        } catch (IllegalArgumentException | IllegalStateException ex) {
                            return ex.getMessage();
                        } catch (IOException ex) {
                            return "Could not write " + rel + ": " + ex.getMessage();
                        }
                    }

                    @Override
                    public String check(String function) {
                        String problem = net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.check(function);
                        if (!problem.isEmpty()) {
                            return problem;
                        }
                        try {
                            Path tmp = Files.createTempFile("jrpilot-check", ".php");
                            try {
                                Files.writeString(tmp, "<?php\nclass JrPilotCheck\n{\n" + function + "\n}\n", java.nio.charset.StandardCharsets.UTF_8);
                                String php = host.php();
                                String cmd = (php.contains(" ") ? "\"" + php + "\"" : php) + " -l \"" + tmp + "\"";
                                CommandRunner.Result res = new CommandRunner().run(cmd, root, 30, line -> { });
                                if (res.exit == 0) {
                                    return "";
                                }
                                String out = res.output.toString().replace(tmp.toString(), "the function").strip();
                                // line numbers of the check file: 3 lines before the function
                                java.util.regex.Matcher m = java.util.regex.Pattern.compile("on line (\\d+)").matcher(out);
                                StringBuffer b = new StringBuffer();
                                while (m.find()) {
                                    m.appendReplacement(b, "on line " + Math.max(1, Integer.parseInt(m.group(1)) - 3 + 1));
                                }
                                m.appendTail(b);
                                return b.toString().isEmpty() ? "php -l failed (exit " + res.exit + ")" : b.toString();
                            } finally {
                                Files.deleteIfExists(tmp);
                            }
                        } catch (IOException ex) {
                            return "Could not run " + host.php() + " -l: " + ex.getMessage() + " (Tools > Options sets the php command)";
                        }
                    }

                    @Override
                    public void openFile() {
                        try {
                            net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.Part now =
                                    net.microrepair.jrnetbeanspilot.laravel.rad.MethodText.find(fileText(file), current[1]);
                            new NbIde().open(file, now == null ? 1 : now.line);
                        } catch (IOException ex) {
                            new NbIde().open(file, 1);
                        }
                    }
                });
    }

    /** 0.14.0: calls the endpoint of a function JR Pilot made, with the sign-in of .env, and shows the answer. */
    void callApiFunction(Path root, net.microrepair.jrnetbeanspilot.laravel.rad.ApiCalls.Function f) {
        ApiSpec s;
        try {
            s = savedSpecs(root).get(f.api());
        } catch (IOException ex) {
            s = null;
        }
        if (s == null) {
            host.note("The " + f.api() + " API is not described in .jrpilot/api/ any more.");
            return;
        }
        ApiSpec spec = s;
        ApiSpec.Endpoint e = spec.endpoints.stream().filter(x -> x.name.equals(f.endpoint())).findFirst().orElse(null);
        if (e == null) {
            host.note("The " + f.api() + " API has no endpoint " + f.endpoint() + " any more.");
            return;
        }
        Map<String, String> env = dotEnv(root);
        String pre = spec.envPrefix();
        spec.auth.token = env.getOrDefault(pre + (spec.auth.type.equals("bearer") ? "_TOKEN" : "_KEY"), "");
        spec.auth.user = env.getOrDefault(pre + "_USERNAME", "");
        spec.auth.password = env.getOrDefault(pre + "_PASSWORD", "");
        spec.auth.clientId = env.getOrDefault(pre + "_CLIENT_ID", "");
        spec.auth.clientSecret = env.getOrDefault(pre + "_CLIENT_SECRET", "");
        if (!env.getOrDefault(pre + "_URL", "").isBlank()) {
            spec.baseUrl = env.get(pre + "_URL");
        }
        Map<String, String> values = new java.util.LinkedHashMap<>();
        for (String pp : e.pathParams()) {
            NotifyDescriptor.InputLine in = new NotifyDescriptor.InputLine("Value of {" + pp + "}:", "Call " + e.method + " " + e.path);
            if (DialogDisplayer.getDefault().notify(in) != NotifyDescriptor.OK_OPTION) {
                return;
            }
            values.put(pp, in.getInputText().strip());
        }
        host.status("Calling " + e.method + " " + e.path + " ...");
        work(() -> {
            String msg;
            try {
                net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiTry.Answer a = net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiTry.call(spec, e, values);
                String bodyText = a.json() ? prettyOrRaw(a.body) : a.body;
                msg = e.method + " " + net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiTry.url(spec, e, values)
                        .replaceAll("([?&](?:api_key|key|token|access_token)=)[^&]*", "$1***") + "\n\n" + a.status + "  (" + a.ms + " ms)\n\n"
                        + (bodyText.length() > 20000 ? bodyText.substring(0, 20000) + "\n..." : bodyText);
            } catch (IOException ex) {
                msg = "Could not reach the API: " + ex.getMessage();
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                return;
            }
            String text = msg;
            ui(() -> {
                host.status("");
                javax.swing.JTextArea area = new javax.swing.JTextArea(text, 24, 90);
                area.setEditable(false);
                area.setFont(new java.awt.Font(java.awt.Font.MONOSPACED, java.awt.Font.PLAIN, area.getFont().getSize()));
                area.setCaretPosition(0);
                DialogDisplayer.getDefault().notifyLater(new NotifyDescriptor.Message(new javax.swing.JScrollPane(area),
                        NotifyDescriptor.PLAIN_MESSAGE));
            });
        });
    }

    private static String prettyOrRaw(String json) {
        try {
            return net.microrepair.jrnetbeanspilot.laravel.apiclient.JsonShape.pretty(json);
        } catch (IllegalArgumentException ex) {
            return json;
        }
    }

    /** KEY=value lines of the project's .env (quotes taken off). */
    static Map<String, String> dotEnv(Path root) {
        Map<String, String> out = new java.util.LinkedHashMap<>();
        try {
            for (String line : Files.readAllLines(root.resolve(".env"), java.nio.charset.StandardCharsets.UTF_8)) {
                java.util.regex.Matcher m = java.util.regex.Pattern.compile("^\\s*([A-Z0-9_]+)\\s*=\\s*(.*?)\\s*$").matcher(line);
                if (m.find()) {
                    String v = m.group(2);
                    if (v.length() >= 2 && (v.startsWith("\"") && v.endsWith("\"") || v.startsWith("'") && v.endsWith("'"))) {
                        v = v.substring(1, v.length() - 1).replace("\\\"", "\"").replace("\\\\", "\\");
                    } else {
                        v = v.replaceFirst("\\s+#.*$", "");
                    }
                    out.put(m.group(1), v);
                }
            }
        } catch (IOException ex) {
            // no .env: empty
        }
        return out;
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
                boolean noMigrations = net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.enabled(root);
                String php = host.php();
                LaravelFormKit.Report r = LaravelFormKit.install(root, pi, theme, false, j, new NbIde(), !noMigrations ? null
                        : (rel, text) -> net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.script(rel,
                                net.microrepair.jrnetbeanspilot.laravel.expert.NoMigrations.translate(root, php, text, new CommandRunner(), 120)));
                ChangeJournal.Turn t = j.end();
                List<String> notes = new ArrayList<>(r.notes);
                notes.add(noMigrations ? "Then create the table with its SQL script and open /forms/<id> (php artisan serve)."
                        : "Then run php artisan migrate in a terminal and open /forms/<id> (php artisan serve).");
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

            @Override
            public boolean gridAction(Path root, String fileRel, String tableId) {
                ui(() -> {
                    java.awt.Frame main = org.openide.windows.WindowManager.getDefault().getMainWindow();
                    main.toFront();
                    main.requestFocus();
                    host.user("Visual Builder: add an action button to " + (tableId.isEmpty() ? "a grid of " + fileRel : "the grid #" + tableId));
                    addGridAction(root, fileRel, -1, tableId);
                });
                return true;
            }
        };
    }
}
