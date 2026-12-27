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

import java.nio.file.Path;
import java.util.List;
import javax.swing.JComponent;
import net.microrepair.jrnetbeanspilot.laravel.ChangeJournal;
import net.microrepair.jrnetbeanspilot.laravel.ChatClient;
import net.microrepair.jrnetbeanspilot.laravel.expert.Change;
import net.microrepair.jrnetbeanspilot.laravel.expert.LaravelExpert;

/**
 * What the Laravel tools need from the window that shows them (the Copilot Agent window): where the project is,
 * the transcript, the review of changes, and Copilot when it is on. Methods are called on the EDT unless noted.
 */
public interface LaravelHost {

    /** The project of the file in the editor (or of the window's context); null when none. */
    Path root();

    /** The editor's file relative to {@code root} ("" when none). */
    String editorRel(Path root);

    /** The editor's selected text ("" when none). */
    String selection();

    /** 0.12.0: the cursor's offset in the editor's text (-1 when no editor has the focus). */
    default int caret() {
        return -1;
    }

    /** True while a question or a tool runs. */
    boolean busy();

    void running(boolean on);

    /** The request, as the user's line of the transcript. */
    void user(String text);

    void note(String text);

    void status(String text);

    /** A result with changes to review and apply (none = only the message and notes). */
    void result(Path root, String who, String message, List<String> notes, List<Change> changes, List<JComponent> extra);

    /** Files that were written already (forms): the card offers Undo. */
    void written(Path root, String who, String message, List<String> notes, ChangeJournal.Turn turn,
            List<JComponent> extra);

    /** Copilot is on (Tools &gt; Options). */
    boolean copilot();

    /** The experts' AI (Copilot), or null when it is off. */
    LaravelExpert.Ai expertAi();

    /** Copilot as an AI client for the form tools (not on the EDT when used). */
    ChatClient copilotClient(String title);

    /** Ask Copilot in the window (Agent mode when {@code agent}), with these project files. */
    void askCopilot(String request, boolean agent, List<String> files);

    /** Project files named in a text (error message, test output). */
    List<String> filesIn(String text);

    /** The php command (Tools &gt; Options). */
    String php();
}
