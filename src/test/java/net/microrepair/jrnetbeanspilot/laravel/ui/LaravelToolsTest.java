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

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import javax.swing.JComponent;
import net.microrepair.jrnetbeanspilot.laravel.ChangeJournal;
import net.microrepair.jrnetbeanspilot.laravel.ChatClient;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelExpert;
import net.microrepair.jrnetbeanspilot.laravel.expert.TestProject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** 0.5.0: the Laravel tools in the agent window, with Copilot off (no AI): requests, templates first, notes. */
class LaravelToolsTest {

    @TempDir
    Path dir;

    /** The window as the tools see it; records what they show. */
    private static final class FakeHost implements LaravelHost {
        final Path root;
        final boolean copilot;
        final List<String> users = new ArrayList<>();
        final List<String> notes = new ArrayList<>();
        final List<Change> changes = new ArrayList<>();
        String who = "";
        boolean running;
        final CountDownLatch done = new CountDownLatch(1);

        FakeHost(Path root, boolean copilot) {
            this.root = root;
            this.copilot = copilot;
        }

        @Override public Path root() { return root; }
        @Override public String editorRel(Path root) { return ""; }
        @Override public String selection() { return ""; }
        @Override public boolean busy() { return running; }
        @Override public void running(boolean on) { running = on; if (!on) { done.countDown(); } }
        @Override public void user(String text) { users.add(text); }
        @Override public void note(String text) { notes.add(text); }
        @Override public void status(String text) { }
        @Override public void result(Path root, String who, String message, List<String> notes, List<Change> changes,
                List<JComponent> extra) {
            this.who = who;
            this.changes.addAll(changes);
        }
        @Override public void written(Path root, String who, String message, List<String> notes, ChangeJournal.Turn turn,
                List<JComponent> extra) { }
        @Override public boolean copilot() { return copilot; }
        @Override public LaravelExpert.Ai expertAi() { return null; }
        @Override public ChatClient copilotClient(String title) { throw new IllegalStateException("no Copilot in tests"); }
        @Override public void askCopilot(String request, boolean agent, List<String> files) {
            throw new IllegalStateException("no Copilot in tests");
        }
        @Override public List<String> filesIn(String text) { return List.of(); }
        @Override public String php() { return "php"; }
    }

    private FakeHost run(boolean copilot, String request, java.util.Set<String> onlyKinds, AtomicBoolean shown)
            throws Exception {
        new TestProject(dir).laravel(11);
        FakeHost h = new FakeHost(dir, copilot);
        CountDownLatch cb = new CountDownLatch(1);
        javax.swing.SwingUtilities.invokeAndWait(() -> new LaravelTools(h).expert(request, request, true, onlyKinds, r -> {
            shown.set(r);
            cb.countDown();
        }));
        assertTrue(cb.await(60, TimeUnit.SECONDS), "the experts answered");
        return h;
    }

    @Test
    void aCrudRequestBecomesChangesToReviewWithoutAi() throws Exception {
        AtomicBoolean shown = new AtomicBoolean();
        FakeHost h = run(false, "crud for products with name, price decimal", null, shown);
        assertTrue(shown.get());
        assertEquals(List.of("crud for products with name, price decimal"), h.users);
        assertTrue(h.who.startsWith("Laravel expert (no AI)"), h.who);
        assertTrue(h.changes.stream().anyMatch(c -> c.path.equals("app/Models/Product.php") && c.create), "model");
        assertTrue(h.changes.stream().anyMatch(c -> c.path.startsWith("database/migrations/")
                && c.path.contains("create_products_table")), "migration");
        assertFalse(h.running);
    }

    @Test
    void templatesFirstStaysQuietWhenNoTemplateFits() throws Exception {
        AtomicBoolean shown = new AtomicBoolean(true);
        FakeHost h = run(true, "why is the home page slow when I log in?", LaravelTools.TEMPLATE_KINDS, shown);
        assertFalse(shown.get(), "Copilot gets it");
        assertTrue(h.users.isEmpty() && h.notes.isEmpty() && h.changes.isEmpty(), "nothing shown");
    }

    @Test
    void templatesFirstMakesACrudAndOffersTheRestToCopilot() throws Exception {
        AtomicBoolean shown = new AtomicBoolean();
        FakeHost h = run(true, "crud for products with name, price decimal and send an email when one is created",
                LaravelTools.TEMPLATE_KINDS, shown);
        assertTrue(shown.get());
        assertEquals(1, h.users.size(), "the request is shown once");
        assertFalse(h.changes.isEmpty());
        assertTrue(LaravelTools.moreThanTemplate("crud for products with name and send an email"));
        assertFalse(LaravelTools.moreThanTemplate("crud for products with name, price decimal"));
    }

    @Test
    void withCopilotOffAnUnknownRequestSaysSo() throws Exception {
        AtomicBoolean shown = new AtomicBoolean(true);
        FakeHost h = run(false, "why is the home page slow when I log in?", null, shown);
        assertFalse(shown.get());
        assertEquals(1, h.notes.size());
        assertTrue(h.notes.get(0).contains("Copilot is off"), h.notes.get(0));
    }

    @Test
    void notALaravelProjectGetsANote() throws Exception {
        FakeHost h = new FakeHost(dir, false);
        javax.swing.SwingUtilities.invokeAndWait(() -> new LaravelTools(h).duplicateTab());
        assertEquals(1, h.notes.size());
        assertTrue(h.notes.get(0).contains("Laravel project"));
    }

    @Test
    void aPluginPartThatCannotLoadAsksForARestart() {
        // what NetBeans throws when an update was installed while it ran and the old version is still loaded
        assertTrue(LaravelTools.restartNeeded(new NoClassDefFoundError("net/microrepair/jrnetbeanspilot/laravel/rad/RadProject")));
        assertTrue(LaravelTools.restartNeeded(new NoSuchMethodError("addGridAction")));
        assertTrue(LaravelTools.restartNeeded(new IllegalStateException(new ClassNotFoundException("RadProject"))));
        assertFalse(LaravelTools.restartNeeded(new IllegalStateException("a normal error")));
        assertTrue(LaravelTools.RESTART_NEEDED.contains("Close NetBeans and open it again"));
    }
}
