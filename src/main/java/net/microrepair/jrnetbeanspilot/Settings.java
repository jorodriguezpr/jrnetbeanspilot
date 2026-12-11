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

import java.util.prefs.Preferences;
import org.openide.util.NbPreferences;

/** Settings (Tools > Options > Miscellaneous > Copilot App), kept in the NetBeans user folder. */
public final class Settings {

    public static final String DEFAULT_EXE = "C:\\Program Files (x86)\\Microsoft\\Copilot\\Application\\copilotapp.exe";
    public static final String DEFAULT_INSTRUCTION = "Answer with the complete code in a single fenced code block.";

    private Settings() {
    }

    static Preferences prefs() {
        return NbPreferences.forModule(Settings.class);
    }

    public static String copilotExe() { return prefs().get("copilotExe", DEFAULT_EXE); }
    public static int timeoutSeconds() { return Math.max(20, prefs().getInt("timeoutSeconds", 180)); }
    public static boolean newChatEachQuestion() { return prefs().getBoolean("newChatEachQuestion", false); }
    public static boolean includeSelection() { return prefs().getBoolean("includeSelection", true); }
    public static String codeInstruction() { return prefs().get("codeInstruction", DEFAULT_INSTRUCTION); }
    /** auto = replace the selection / insert at the cursor; clipboard = only copy. */
    public static String insertMode() { return prefs().get("insertMode", "auto"); }
    /** pick | all | first */
    public static String multipleBlocks() { return prefs().get("multipleBlocks", "pick"); }
    /** ask | always | never */
    public static String autoRestartCopilot() { return prefs().get("autoRestartCopilot", "ask"); }

    // ---- where questions go
    public static final String DEFAULT_JRBT_URL = "http://127.0.0.1:11435/v1";
    public static final String DEFAULT_JRBT_MODEL = "glm-5.3-flash";
    /** copilot = the Microsoft Copilot app; jrbtbrain = the jrbtbrain bridge (OpenAI-compatible, on this PC). */
    public static String backend() { return "jrbtbrain".equals(prefs().get("backend", "copilot")) ? "jrbtbrain" : "copilot"; }
    public static boolean useJrbt() { return "jrbtbrain".equals(backend()); }
    public static void setBackend(String b) { prefs().put("backend", "jrbtbrain".equals(b) ? "jrbtbrain" : "copilot"); }
    /** Name shown in the UI for the current backend. */
    public static String backendName() { return useJrbt() ? "jrbtbrain" : "Copilot"; }
    public static String jrbtUrl() { return prefs().get("jrbtUrl", DEFAULT_JRBT_URL); }
    public static String jrbtModel() { return prefs().get("jrbtModel", DEFAULT_JRBT_MODEL); }
    /** Project-file characters per question with jrbtbrain (no chat box limit; the phone link is the limit). */
    public static int jrbtContextBudget() { return Math.max(2000, prefs().getInt("jrbtContextBudget", 40000)); }
    /** Most characters of one jrbtbrain chat kept as history (older turns are dropped). */
    public static int jrbtHistoryChars() { return Math.max(10000, prefs().getInt("jrbtHistoryChars", 150000)); }

    // ---- privacy filter
    /** jrbtbrain = filter what goes to jrbtbrain; always = also for the Copilot app; off. */
    public static String privacyFilter() { return prefs().get("privacyFilter", "jrbtbrain"); }
    public static boolean privacyActive() {
        String m = privacyFilter();
        return "always".equals(m) || ("jrbtbrain".equals(m) && useJrbt());
    }
    /** When private data is found: redact (send with placeholders) | ask (show what and confirm) | block (do not send). */
    public static String privacyFound() { return prefs().get("privacyFound", "redact"); }
    /** Extra private words/names, one per line (patients, clients, company names...). */
    public static String privateWords() { return prefs().get("privateWords", ""); }

    // ---- Copilot Agent panel
    /** Most characters of project files sent with one question (Copilot's chat box has a limit). */
    public static int contextBudget() {
        return useJrbt() ? jrbtContextBudget() : Math.max(2000, prefs().getInt("contextBudget", 18000));
    }
    /** How many related files are found (and pre-ticked) for the working file. */
    public static int maxRelatedFiles() { return Math.max(0, prefs().getInt("maxRelatedFiles", 8)); }
    /** Characters of the project file list sent with the first question (0 = none). */
    public static int treeChars() { return Math.max(0, prefs().getInt("treeChars", 1500)); }
    /** When Copilot asks for files (NEED FILE): ask | always | never send them. */
    public static String sendNeededFiles() { return prefs().get("sendNeededFiles", "ask"); }
    /** Most automatic "here are the files you asked for" rounds per request. */
    public static int maxNeedRounds() { return Math.max(0, prefs().getInt("maxNeedRounds", 3)); }
    /** php executable for checks and artisan ("php" = from PATH). */
    public static String phpExe() { return prefs().get("phpExe", "php"); }
    /** Check the written files (php -l, Blade @if/@endif balance) after applying. */
    public static boolean checkAfterApply() { return prefs().getBoolean("checkAfterApply", true); }
    /** When the check finds problems: ask | always | never send them to Copilot to fix. */
    public static String sendProblems() { return prefs().get("sendProblems", "ask"); }
    /** Most automatic fix rounds after one apply. */
    public static int maxFixRounds() { return Math.max(0, prefs().getInt("maxFixRounds", 2)); }
    /** Save a git stash checkpoint (working tree untouched) before applying. */
    public static boolean gitCheckpoint() { return prefs().getBoolean("gitCheckpoint", true); }
    /** Laravel: send table columns (from the migrations) with the first question. */
    public static boolean laravelColumns() { return prefs().getBoolean("laravelColumns", true); }
    /** Laravel: send the .env setting names (never values). */
    public static boolean laravelEnv() { return prefs().getBoolean("laravelEnv", true); }
    /** Laravel: send php artisan route:list (runs the app's code to list the routes). */
    public static boolean laravelRoutes() { return prefs().getBoolean("laravelRoutes", false); }
    /** Save chats (NetBeans user folder) so they can be reopened. */
    public static boolean saveChats() { return prefs().getBoolean("saveChats", true); }
}
