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
package net.microrepair.jrnetbeanspilot.actions;

import java.awt.event.ActionEvent;
import java.util.List;
import net.microrepair.jrnetbeanspilot.AgentTopComponent;
import org.openide.awt.ActionID;
import org.openide.awt.ActionReference;
import org.openide.awt.ActionReferences;
import org.openide.awt.ActionRegistration;

/** Editor right-click > Copilot Agent > Write Tests (the selection, or the whole file). */
@ActionID(category = "Tools", id = "net.microrepair.jrnetbeanspilot.actions.AgentTestsAction")
@ActionRegistration(displayName = "Write Tests", lazy = false)
@ActionReferences({
    @ActionReference(path = "Editors/Popup/Copilot Agent", position = 300),
    @ActionReference(path = "Menu/Tools/Copilot App", position = 330)
})
public final class AgentTestsAction extends CopilotAction {

    public AgentTestsAction() {
        super("Write Tests");
    }

    @Override
    protected void run(ActionEvent e) {
        AgentTopComponent.quick("Write automated tests for the selected code (or, without a selection, the file I am working on). For Laravel use PHPUnit feature or unit tests in tests/, following the project's conventions and factories. Create the test files.", true, List.of());
    }
}
