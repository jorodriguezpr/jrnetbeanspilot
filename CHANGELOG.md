<!--
  JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
  Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com> - https://microrepair.net
  Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
-->

# Changelog

## 0.2.0 - 2026-12-11

New **Copilot Agent** window (Window → Copilot Agent, Tools → Copilot App, `Ctrl+Alt+Shift+A`): a chat with the Copilot app that knows your project and can change its files.

- Each question carries the file you are editing and its related files. For Laravel: a view brings the controllers that render it, the views that extend or include it, its components and the models those controllers use; a controller brings its views, models, form requests and routes; a model brings the controllers that use it, its migration, factory and policy. Other projects: relative includes/imports and composer PSR-4 classes. A short project file list goes with the first question of a chat.
- **Files...** to tick/untick related files or add others; a size limit (18,000 characters by default) keeps the question within what Copilot accepts. Follow-up questions in the same chat send only new or changed files.
- Agent mode: Copilot answers with complete files marked with their paths (`// FILE: app/...`). The plugin lists them for review with a side-by-side diff, warns when an update looks partial, and writes only the files you tick. **Undo these changes** puts every file back and removes the files it created.
- Copilot can ask for more files (`NEED FILE: path`); the plugin sends them (a button, or automatically - see Options), up to 3 rounds per question.
- `DELETE FILE: path` is offered unticked; `RUN: command` lines are shown with a Copy button and are never run by the plugin.
- Each code block also has Insert at cursor, Copy and Open.
- Paths are checked: nothing outside the project folder is written.
- New options: characters per question, related files, project file list size, sending requested files, rounds.

## 0.1.0 - 2026-11-24

First release: a NetBeans 21+ plugin that asks the Microsoft Copilot Windows app for code.

- **Ask Copilot and Insert Code** (`Ctrl+Alt+Shift+C`, editor right-click menu, Tools → Copilot App): the question, plus the selected code with its file name and language, goes to Copilot. The code comes back at the cursor or in place of the selection, re-indented, as one undo step.
- **Ask Copilot and Show the Answer** (`Ctrl+Alt+Shift+E`): shown in Window → Output → Copilot App.
- Also: insert the last answer again, new chat, restart Copilot with accessibility, check the connection.
- Settings under Tools → Options → Miscellaneous → Copilot App.
- Uses the bridge from JR Copilot Code 0.1.3: works with the work and consumer Copilot screens, keeps Copilot visible while it answers, and switches HTML previews to code.
- Apache License 2.0.
