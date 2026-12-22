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
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JMenuItem;
import net.microrepair.jrnetbeanspilot.Settings;
import org.openide.awt.DynamicMenuContent;
import org.openide.awt.StatusDisplayer;
import org.openide.util.actions.Presenter;

/**
 * An action of the Copilot features: its menu item is hidden while Copilot is off (Tools &gt; Options &gt;
 * Miscellaneous &gt; Copilot App &gt; Use Copilot), or shows {@link #offName()} when the action does something
 * else then. A shortcut that still reaches a hidden action only shows {@link Settings#COPILOT_OFF} in the status
 * bar. Registered with {@code lazy = false}.
 */
public abstract class CopilotAction extends AbstractAction implements Presenter.Menu, Presenter.Popup {

    private final String onName;

    protected CopilotAction(String onName) {
        super(onName);
        this.onName = onName;
    }

    /** The menu text while Copilot is off; null (the default) hides the item. */
    protected String offName() {
        return null;
    }

    /** What the action does (Copilot is on, or {@link #offName()} is not null). */
    protected abstract void run(ActionEvent e);

    final String currentName() {
        return Settings.copilotEnabled() ? onName : offName();
    }

    @Override
    public final void actionPerformed(ActionEvent e) {
        if (currentName() == null) {
            StatusDisplayer.getDefault().setStatusText(Settings.COPILOT_OFF);
            return;
        }
        run(e);
    }

    @Override
    public JMenuItem getMenuPresenter() {
        return new Item(this);
    }

    @Override
    public JMenuItem getPopupPresenter() {
        return new Item(this);
    }

    /** A menu item that is there only while its action is available (checked each time the menu opens). */
    private static final class Item extends JMenuItem implements DynamicMenuContent {
        private final CopilotAction action;

        Item(CopilotAction action) {
            super(action.onName);
            this.action = action;
            addActionListener(action::actionPerformed);
        }

        @Override
        public JComponent[] getMenuPresenters() {
            String n = action.currentName();
            if (n == null) {
                return new JComponent[0];
            }
            setText(n);
            return new JComponent[] {this};
        }

        @Override
        public JComponent[] synchMenuPresenters(JComponent[] items) {
            return getMenuPresenters();
        }
    }
}
