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
package net.microrepair.jrnetbeanspilot.actions;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.function.Consumer;
import net.microrepair.jrnetbeanspilot.AgentTopComponent;
import net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * 0.5.0: Tools &gt; Laravel Tools (and the editor's right-click &gt; Laravel Tools); 0.9.0: also in Tools &gt; Copilot App;
 * 0.12.0: the RAD tools (trace a button, add a grid button, check the queries); 0.13.0: Connect to an API; 0.14.0: Quick connect, API functions. The tools need no AI and work
 * with Copilot on or off; their results and changes appear in the Copilot Agent window ("Laravel Tools" while
 * Copilot is off).
 */
public final class LaravelMenu {

    private LaravelMenu() {
    }

    private static LaravelTools tools() {
        return AgentTopComponent.laravelTools();
    }

    /** Runs a menu tool; a plugin part that cannot load (an update not yet finished) says "restart NetBeans". */
    private static void run(Consumer<LaravelTools> tool) {
        LaravelTools t = null;
        try {
            t = tools();
            tool.accept(t);
        } catch (RuntimeException | LinkageError ex) {
            if (!LaravelTools.restartNeeded(ex)) {
                throw ex;
            }
            LaravelTools.tellRestart(t == null ? null : t.host());
        }
    }

    private static void expert(String shown, String request) {
        run(t -> t.expert(shown, request, true, null, null));
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.Open")
    @ActionRegistration(displayName = "Open the Laravel Tools Window")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 100, separatorAfter = 150),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 700, separatorBefore = 650)
    })
    public static final class Open implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> { });
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.ReviewFile")
    @ActionRegistration(displayName = "Laravel Expert: Review This File (no AI)")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 200),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 800),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 100)
    })
    public static final class ReviewFile implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            expert("Review this file", "/expert review this file");
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.ReviewProject")
    @ActionRegistration(displayName = "Laravel Expert: Review the Project (no AI)")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 210),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 810)
    })
    public static final class ReviewProject implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            expert("Review the project", "/expert review the project");
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.ImproveFile")
    @ActionRegistration(displayName = "Laravel Expert: Apply the Automatic Fixes to This File")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 220),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 820),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 110)
    })
    public static final class ImproveFile implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            expert("Improve this file", "/expert improve this file");
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.CheckNames")
    @ActionRegistration(displayName = "Laravel Expert: Find Wrong Route and View Names")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 230),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 830)
    })
    public static final class CheckNames implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            expert("Check the route and view names", "/expert check the route and view names");
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.Version")
    @ActionRegistration(displayName = "Laravel Expert: Version and Upgrade Check")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 240, separatorAfter = 250),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 840, separatorAfter = 850)
    })
    public static final class Version implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            expert("Version and upgrade check", "/expert upgrade");
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.VisualBuilder")
    @ActionRegistration(displayName = "Visual Builder (Drag and Drop Pages)...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 290),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 890)
    })
    public static final class VisualBuilder implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.visualBuilder());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.FromTable")
    @ActionRegistration(displayName = "Generate from a Database Table...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 300),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 900)
    })
    public static final class FromTable implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.fromTable());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.MoreGenerators")
    @ActionRegistration(displayName = "More Generators...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 310),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 910)
    })
    public static final class MoreGenerators implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.moreGenerators());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.DuplicateTab")
    @ActionRegistration(displayName = "Duplicate a Tab...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 320),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 920),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 200, separatorBefore = 150)
    })
    public static final class DuplicateTab implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.duplicateTab());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.DuplicatePage")
    @ActionRegistration(displayName = "Duplicate a Page / Form...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 330),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 930),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 210)
    })
    public static final class DuplicatePage implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.duplicatePage());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.Style")
    @ActionRegistration(displayName = "Style a Page, Form or Module...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 335),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 935),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 220)
    })
    public static final class Style implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.style(""));
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.FormFromDocument")
    @ActionRegistration(displayName = "Form from PDF/DOCX...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 340),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 940)
    })
    public static final class FormFromDocument implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.formFromDocument());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.CustomizeForm")
    @ActionRegistration(displayName = "Customize a Form with Copilot...", lazy = false)
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 350, separatorAfter = 360),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 950, separatorAfter = 960)
    })
    public static final class CustomizeForm extends CopilotAction {
        public CustomizeForm() {
            super("Customize a Form with Copilot...");
        }

        @Override
        protected void run(ActionEvent e) {
            LaravelMenu.run(t -> t.customizeForm());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.TraceButton")
    @ActionRegistration(displayName = "Trace This Button, Link or Form (Page to Controller)")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 370),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 970),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 300, separatorBefore = 290)
    })
    public static final class TraceButton implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.traceButton());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.GridAction")
    @ActionRegistration(displayName = "Add an Action Button to a Data Grid...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 375),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 975),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 310)
    })
    public static final class GridAction implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.addGridAction());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.CheckQueries")
    @ActionRegistration(displayName = "Check Queries Against the Database...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 380),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 980),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 320)
    })
    public static final class CheckQueries implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.checkQueries());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.QuickConnectApi")
    @ActionRegistration(displayName = "Quick Connect to an API (Call It, Then Make the Code)...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 383),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 983),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 328)
    })
    public static final class QuickConnectApi implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.quickConnect());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.ConnectApi")
    @ActionRegistration(displayName = "Connect to an API (Client, Pages, Models)...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 385),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 985),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 330)
    })
    public static final class ConnectApi implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.connectApi());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.ApiFunctions")
    @ActionRegistration(displayName = "API Functions (List, Edit, Call)...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 387, separatorAfter = 390),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 987, separatorAfter = 990),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 332)
    })
    public static final class ApiFunctions implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.apiFunctions());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.FixLastError")
    @ActionRegistration(displayName = "Fix the Last Laravel Error...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 400),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 1000)
    })
    public static final class FixLastError implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.fixLastError());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.RunTests")
    @ActionRegistration(displayName = "Run Tests")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 410),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 1010)
    })
    public static final class RunTests implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.runTests());
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.Docs")
    @ActionRegistration(displayName = "Laravel Docs (offline)...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 420),
        @ActionReference(path = "Menu/Tools/Copilot App", position = 1020)
    })
    public static final class Docs implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            run(t -> t.docs());
        }
    }
}
