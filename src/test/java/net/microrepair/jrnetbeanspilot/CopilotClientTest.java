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

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** 0.5.0: the messages of the Laravel tools become one Copilot question. */
class CopilotClientTest {

    @Test
    void theConversationBecomesOneQuestion() {
        String p = CopilotClient.prompt(List.of(
                Map.of("role", "system", "content", "Answer with JSON only."),
                Map.of("role", "user", "content", "  The form:\n{}  "),
                Map.of("role", "assistant", "content", "{\"a\":1}"),
                Map.of("role", "user", "content", ""),
                Map.of("role", "user", "content", "Now add a field.")));
        assertEquals("Answer with JSON only.\n\nThe form:\n{}\n\n(Your earlier answer:)\n{\"a\":1}\n\nNow add a field.", p);
    }
}
