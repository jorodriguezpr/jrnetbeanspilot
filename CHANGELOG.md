<!--
  JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
  Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com> - https://microrepair.net
  Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
-->

# Changelog

## 0.5.0 - 2026-12-22

The Laravel tools of JR NetBeans AI Brain, without AI, and Copilot as the only AI.

- **Tools → Laravel Tools** (and right-click → Laravel Tools), no AI needed:
  - the Laravel experts: CRUD pages or an API, new fields, relationships, list tools, policies, factories and seeders, controller tests, reviews, automatic fixes, wrong route and view names, the version and upgrade check (`/expert ...` in the window);
  - Generate from a Database Table;
  - Duplicate a Tab and Duplicate a Page / Form;
  - Form from PDF/DOCX with its Laravel pages;
  - Fix the Last Laravel Error;
  - Run Tests (asks first when the tests could touch the real database);
  - Laravel Docs (offline);
  - route, view, config, translation and column names in the editor, with Ctrl+click.

  Results show in the Copilot Agent window, and changes go through its review, check and Undo.
- **Copilot helps the Laravel tools when it is on**: the fields of a new entity, the rest of a longer request after a template, errors and failing tests the experts can't fix, refining and customizing forms.
- **Templates first in Agent mode**: a request a template covers is made by the template first, without asking Copilot.
- **Use Copilot** (Options, on by default): when off, the Copilot menus and actions are hidden, nothing is sent to Copilot, and the window becomes the Laravel tools' window.
- **jrbtbrain removed**: this plugin uses only the Copilot app. For other AI providers, use JR NetBeans AI Brain.
- **The privacy filter is now on by default for the Copilot app** (`on` / `off`; the old values `always` and `jrbtbrain` mean on).

## 0.4.0 - 2026-12-11

Questions can now go to **jrbtbrain** instead of the Copilot app, and a **privacy filter** keeps personal data out.

- **AI: Copilot app or jrbtbrain.** Choose it in the Copilot Agent window (the **AI** list next to Plan first) or in Tools → Options. jrbtbrain is reached at its OpenAI-compatible address on this PC (default `http://127.0.0.1:11435/v1`) with the model you pick (**Load models** lists what the bridge offers). Answers stream in; Cancel stops them. The plugin keeps the chat history itself, because the bridge doesn't (older turns are dropped past 150,000 characters, the first question with the project stays). Without the chat box limit, 40,000 characters of project files go per question by default. The quick actions (Ctrl+Alt+Shift+C/E) use the same choice, and **Check the connection** tests the bridge and the model.
- **Privacy filter: only code goes out.** On for jrbtbrain by default (or for both, or off):
  - Files that hold data are left out, even when Copilot asks for them: `.env`, CSV/Excel, SQL dumps (migrations still go), logs, SQLite, PDFs, X12/HL7 files, keys and certificates, and anything under `storage/`, `logs/`, `backups/`, `dumps/`. Code in folders like `app/Data/` still goes.
  - Private values are replaced by placeholders such as `__EMAIL_1__`: e-mail addresses, phone numbers, SSNs, card numbers (Luhn-checked), Medicare ids, public IP addresses, API keys, tokens, private keys, passwords in code and URLs, and the values of personal/health fields (`date_of_birth`, `mrn`, `patient_id`, `member_id`, `subscriber_id`, `npi`, `diagnosis`, `first_name`, `last_name`, FHIR `given`/`family`, `address`, `city`, `phone`...). Validation rules, labels, column definitions, `{{ old(...) }}`, class names and messages are left alone.
  - Your own private words (patient, client or company names) in Options, and per project in `.jrpilot/private-words.txt`.
  - The placeholders in the answer are put back on this PC before review, so the files written keep the real values. The real values are never sent.
  - When something is found: **redact** (send with placeholders, a note in the chat says what was replaced), **ask** (confirm first) or **block** (don't send). The Output window shows exactly what was sent.
  - It's pattern based and lowers the risk; it is not a guarantee. A name in free text is only caught when it's in your private words.
- Tested on four real Laravel projects for false positives, and with a local server that answers like the bridge.

## 0.3.0 - 2026-12-11

The Copilot Agent window does more of what Copilot can't do by itself.

- **Check and fix loop.** After applying, the written files are checked: PHP files with `php -l`, and Blade files for an `@if`/`@foreach`/`@section`... left open. Problems are shown with **Ask Copilot to fix them**, which sends the problems with the files as they are now (or sends them automatically - see Options), up to 2 rounds.
- **Edits for big files.** Copilot may answer with an `EDIT: path` block of `SEARCH`/`REPLACE` pairs instead of the whole file. Each SEARCH must match the current file once: exactly, or line by line ignoring indentation (the new lines then take the file's indentation). An edit that does not match is shown as failed and can't be applied.
- **Plan first.** With **Plan first** ticked, Copilot first answers with a plan (one step per file). Untick steps you don't want and press **Run the plan**: the plugin asks for each step in turn and opens its review; after you apply it, it goes on. When a step is not applied, has problems, or gives no files, the plan pauses with **Continue** and **Skip**.
- **Editor right-click → Copilot Agent:** Fix with Copilot..., Explain, Add Comments, Write Tests, Optimize - on the selection or the whole file. **Fix with Copilot** takes the error message (pasted, or from the clipboard when it looks like one), sends the project files it names (stack trace paths), the cursor line and `php -l` of the file. Also in Tools → Copilot App.
- **Project notes:** `.jrpilot/notes.md` (More → Project notes) is sent with the first question of every chat. Copilot can propose notes with `REMEMBER: ...`, added with one click.
- **@mentions:** `@ProductController`, `@layouts.app`, `@routes/web.php` in a question send those files along.
- **Laravel facts** with the first question: table columns read from the migrations (creates, added/dropped/renamed columns) and the `.env` setting names (never values). Optional: the routes from `php artisan route:list` (off by default because it starts the app).
- **Saved chats** per project (More → Saved chats...), kept in the NetBeans user folder, not in the project. Reopened chats keep their Review buttons.
- **Git:** before applying, a checkpoint is saved as a git stash entry without touching your files (`git stash list`). More → Git: review my uncommitted changes (sends the diff); write a commit message and commit (you edit the message; runs `git add -A` and `git commit` as you).
- Options: PHP executable, check after applying, sending problems, fix rounds, git checkpoint, Laravel facts, saving chats. The options page scrolls.
- Live-tested with the Copilot app: EDIT answers apply; plans copied from the app (list numbers lost, lines repeated, `\_`) are read correctly.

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
