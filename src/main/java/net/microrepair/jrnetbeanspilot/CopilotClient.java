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
package net.microrepair.jrnetbeanspilot;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import net.microrepair.jrnetbeanspilot.laravel.ChatClient;

/**
 * 0.5.0: the Copilot app as the AI of the Laravel tools (the fields of a new entity, refining and customizing a
 * form). The messages become one question; the answer's code blocks (JSON) are what the tools read. The privacy
 * filter of the plugin applies as for every question, and each use starts a new Copilot chat.
 */
final class CopilotClient extends ChatClient {

    private final String title;

    CopilotClient(String title) {
        super("copilot", Settings.timeoutSeconds());
        this.title = title;
        named("Copilot");
    }

    @Override
    public String endpoint() {
        return "the Copilot app";
    }

    @Override
    public boolean sendsToCloud() {
        return true;
    }

    @Override
    protected Reply once(List<Map<String, Object>> messages, List<Map<String, Object>> tools, Stream stream)
            throws IOException {
        Pilot.Answer a = Pilot.askBlocking(title, prompt(messages), true);
        Reply r = new Reply();
        if (a.blocks.isEmpty()) {
            r.content.append(a.text);
        } else {
            // the copied answer text has the code without its fences: give the blocks to the tools
            for (CodeText.Block b : a.blocks) {
                r.content.append("```").append(b.language == null ? "" : b.language).append('\n').append(b.code)
                        .append("\n```\n\n");
            }
        }
        return r;
    }

    /** The conversation as one question (the system rules first, then the turns). */
    static String prompt(List<Map<String, Object>> messages) {
        StringBuilder b = new StringBuilder();
        for (Map<String, Object> m : messages) {
            Object c = m.get("content");
            if (c == null || String.valueOf(c).isBlank()) {
                continue;
            }
            String role = String.valueOf(m.get("role"));
            if (b.length() > 0) {
                b.append("\n\n");
            }
            if ("assistant".equals(role)) {
                b.append("(Your earlier answer:)\n");
            }
            b.append(String.valueOf(c).strip());
        }
        return b.toString();
    }

    /** The experts' AI: one question, the answer's text (with its code blocks). */
    static net.microrepair.jrnetbeanspilot.laravel.expert.LaravelExpert.Ai expertAi() {
        CopilotClient c = new CopilotClient("Laravel expert asks Copilot");
        return msgs -> c.chat(msgs, null, new Stream() {
        }).content.toString();
    }
}
