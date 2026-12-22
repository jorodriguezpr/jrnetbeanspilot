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
import net.microrepair.jrnetbeanspilot.AgentTopComponent;
import net.microrepair.jrnetbeanspilot.laravel.ui.LaravelTools;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/**
 * 0.5.0: Tools &gt; Laravel Tools (and the editor's right-click &gt; Laravel Tools). The tools need no AI and work
 * with Copilot on or off; their results and changes appear in the Copilot Agent window ("Laravel Tools" while
 * Copilot is off).
 */
public final class LaravelMenu {

    private LaravelMenu() {
    }

    private static LaravelTools tools() {
        return AgentTopComponent.laravelTools();
    }

    private static void expert(String shown, String request) {
        tools().expert(shown, request, true, null, null);
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.Open")
    @ActionRegistration(displayName = "Open the Laravel Tools Window")
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 100, separatorAfter = 150)
    public static final class Open implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            tools();
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.ReviewFile")
    @ActionRegistration(displayName = "Laravel Expert: Review This File (no AI)")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 200),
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
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 210)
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
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 230)
    public static final class CheckNames implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            expert("Check the route and view names", "/expert check the route and view names");
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.Version")
    @ActionRegistration(displayName = "Laravel Expert: Version and Upgrade Check")
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 240, separatorAfter = 250)
    public static final class Version implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            expert("Version and upgrade check", "/expert upgrade");
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.VisualBuilder")
    @ActionRegistration(displayName = "Visual Builder (Drag and Drop Pages)...")
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 290)
    public static final class VisualBuilder implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            tools().visualBuilder();
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.FromTable")
    @ActionRegistration(displayName = "Generate from a Database Table...")
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 300)
    public static final class FromTable implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            tools().fromTable();
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.MoreGenerators")
    @ActionRegistration(displayName = "More Generators...")
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 310)
    public static final class MoreGenerators implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            tools().moreGenerators();
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.DuplicateTab")
    @ActionRegistration(displayName = "Duplicate a Tab...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 320),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 200, separatorBefore = 150)
    })
    public static final class DuplicateTab implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            tools().duplicateTab();
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.DuplicatePage")
    @ActionRegistration(displayName = "Duplicate a Page / Form...")
    @ActionReferences({
        @ActionReference(path = "Menu/Tools/Laravel Tools", position = 330),
        @ActionReference(path = "Editors/Popup/Laravel Tools", position = 210)
    })
    public static final class DuplicatePage implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            tools().duplicatePage();
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.FormFromDocument")
    @ActionRegistration(displayName = "Form from PDF/DOCX...")
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 340)
    public static final class FormFromDocument implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            tools().formFromDocument();
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.CustomizeForm")
    @ActionRegistration(displayName = "Customize a Form with Copilot...", lazy = false)
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 350, separatorAfter = 360)
    public static final class CustomizeForm extends CopilotAction {
        public CustomizeForm() {
            super("Customize a Form with Copilot...");
        }

        @Override
        protected void run(ActionEvent e) {
            tools().customizeForm();
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.FixLastError")
    @ActionRegistration(displayName = "Fix the Last Laravel Error...")
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 400)
    public static final class FixLastError implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            tools().fixLastError();
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.RunTests")
    @ActionRegistration(displayName = "Run Tests")
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 410)
    public static final class RunTests implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            tools().runTests();
        }
    }

    @ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.laravel.Docs")
    @ActionRegistration(displayName = "Laravel Docs (offline)...")
    @ActionReference(path = "Menu/Tools/Laravel Tools", position = 420)
    public static final class Docs implements ActionListener {
        @Override
        public void actionPerformed(ActionEvent e) {
            tools().docs();
        }
    }
}
