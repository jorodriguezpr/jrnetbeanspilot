<!--
  JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
  Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com> - https://microrepair.net
  Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
-->

# Changelog

## 0.10.0 - 2026-12-23

- **Make a function for an event** in the Visual Builder: a button, form or field with no script shows a box in the Part tab under JavaScript. Pick the event (click, submit, input, change, keyup, focus ...), then pick where the code goes: the page's script, or a local .js file the page loads.
  - **Make the function** writes a function named after the part's id and the event. It also writes the line that ties it to the part by its id, or by name for radio buttons and check boxes. The body starts with what that event usually needs.
  - A button or form with no id gets one from its text.
  - The code opens in the code window first. **Update code** adds it and **Cancel** leaves everything as it was.
  - Page code goes at the end of the page's last script (`@push('scripts')` included), and Undo takes it back. File code is added to the end of the file at once.
  - The handler shows in the Part tab right away, marked **not built yet** until the page is built. Its **Code** opens the script that holds it.
  - Parts that already have a handler can add one for **Another event**.

## 0.9.0 - 2026-12-23

- **Edit code for every part of the Visual Builder**: the **</>** button of a part on the page, or **Edit code** at the top of the Part tab, opens its code in the code window with **Cancel** and **Update code**. That includes blocks, headings, fields, forms, cards, tab headers, tabs, columns and includes.
  - The code shows at its line in the view the page makes, with the lines around it.
  - **Update code** reads the code back into the page (no AI), and Undo takes it back.
  - What the code does not show is kept: extra rules, a select's model, included files opened here.
  - A field must stay a field, and forms, tabs and line items keep their kind. Otherwise the window explains why and stays open. Other parts can become several parts, or a Blade code part kept word for word.
  - Tab headers and panes are read together, so they stay linked. A column or tab shows what is inside it.
  - An include that is not opened here shows its Blade line and its own file, and **Update code** writes the file.
- **Tools → Copilot App** now holds every action of the plugin:
  - the Copilot Agent actions (Explain, Add Comments, Write Tests, Optimize);
  - all the Laravel Tools, the Visual Builder included;
  - **Settings...**;
  - **About JR NetBeans Pilot**: the version, developer, web site, GitHub, project page, license and third-party software, and this installation's versions and settings, with **Copy details** for a support request.

## 0.8.3 - 2026-12-22

- **Edit code for Blade code parts**: double-click a Blade code part, or press **Edit code** in the Part tab, to open its code in the code window.
  - The code shows at its line in the view the page makes, with the lines around it.
  - **Update code** (on only after a change) puts it in the part, and Undo takes it back. **Cancel** leaves it as it was. Esc cancels and Ctrl+S updates.
  - Build page or Live writes it into the file.

## 0.8.2 - 2026-12-22

- **The JavaScript window**: **Code**, next to each handler of a part, shows the JavaScript that runs, where it is.
  - It shows the whole listener, also an inline `function () { ... }`, and the function it calls, with the file's line numbers and a few lines around.
  - Change it there and press **Update code** (on only after a change), or **Cancel**.
  - The code goes back into its own file, often the main page. That is the open NetBeans editor (Ctrl+Z undoes it) or the file on disk (Undo in the Laravel Tools window).
  - A file changed in the meantime is never overwritten.
  - Esc cancels and Ctrl+S updates. **All the JavaScript of this part** shows every handler together.
- Functions are listed at their own line (the line before could be shown when the definition started a line).

## 0.8.1 - 2026-12-22

- **Edit included files inside the page**: double-click an include (or **Edit it here**) and its parts become editable in place, without closing the main page.
  - **Edit all included files here** (Page tab) opens them all.
  - Build page and Live write the page and every included file opened in it, each with its own design.
  - **Open it alone** is still there.
- **JavaScript where it is**: the buttons and forms of included files get their handlers from the main page's scripts (and from the included files and JS files). Line numbers come from the files on disk, so **Open** goes to the right line.
  - Delegated jQuery handlers (`$(document).on("click", "#id", ...)`) are found too.
  - An included file opened alone also reads the scripts of the pages that include it.
- **Field names of existing pages never change by themselves**: renaming a label renames the field only for fields made in the builder.

## 0.8.0 - 2026-12-22

Visual Builder: tabs and includes of existing pages.

- **Tabs**: Bootstrap tabs (BS4 and BS5, tab or pill, `<a href>` or `<button data-bs-target>`) are read as one tabs part, also when their header is apart from the panes.
  - The header stays where the page has it, with its own element, classes, link ids, icons and pane classes.
  - Tabs added in the builder get a header and a pane in the same style.
  - Duplicate a Tab's BEGIN / END comments stay with their tab.
- **Includes**: `@include` / `@includeIf` lines become include parts.
  - The canvas shows the included file's parts (forms, Aire fields, tabs, includes inside includes).
  - Double-click opens that file in the builder; a missing file is reported.
- **Wrappers kept**: elements with their own classes or attributes (cards, card headers, flex rows ...) stay as written around their parts. A wrapper of a single field is still written by the builder.
- **Blade code parts are drawn as HTML** on the canvas (without scripts, event handlers or Blade). Headings keep their icon and classes, and the page title comes from the first heading.

## 0.7.0 - 2026-12-22

Visual Builder: Laravel Aire, the real app, and the page's JavaScript.

- **Laravel Aire**: pages written with Aire (`{{ Aire::open()->route(...)->bind(...) }}`, `{{ Aire::input(...) }}`, `<x-aire::form>`, `<x-aire::input />`) open as parts and are written back as Aire.
  - The route, `bind`, ids, classes and modifiers the builder doesn't model are kept word for word.
  - New parts can be Aire calls, Aire components or plain HTML, for the whole page or per part.
- **App (live)**: the page as the running app shows it, in the builder, reloaded after each Live change. For a page written by hand, Live asks first.
- **JavaScript links**: inline handlers (onclick, onsubmit, onchange, @click, wire:click) and listeners attached by id, class, name or form are shown on each part, with Open to see the handler in NetBeans. **Runs when clicked / sent / changed** chooses one of the page's functions.
- **The parts' own HTML attributes** (id, class, data-*, Alpine and Livewire attributes) are kept when a page is read and built again, and can be changed in the Part tab.
- Blade code parts now keep `@csrf`, `@method` and `@error` blocks written inside them.

## 0.6.0 - 2026-12-22

The Visual Builder: drag-and-drop Laravel pages, without AI.

- **Tools → Laravel Tools → Visual Builder (Drag and Drop Pages)...** opens the builder in the browser, on 127.0.0.1 only, with a random key in its address.
- **About 30 parts**: fields, choices (options typed or taken from a model), forms, cards, columns, tabs, headings, paragraphs, message boxes, tables with rows from a model, buttons and links.
- **The Blade view, live**: the Code tab shows the view and the controller as you build. **Live** writes the view on every change, with Undo afterwards.
- **Build page**: these files go to the window's review:
  - the view, inside the project's layout and with its CSS (Tailwind, Bootstrap 5 or none);
  - a controller with validation rules from the parts;
  - the routes;
  - the design (`resources/builder/<name>.json`);
  - for "save in a new table", a migration and a model.

  Views and controllers the builder did not make are never replaced.
- **From a table**: a form from a database table or from the migrations.
- **Describe it**: rules make a page, a module or a modal from a list of fields, with line items ("an invoices module with number, date, lines (product, quantity integer, price decimal)"). Rules also make simple changes ("add city; remove fax; make email required; rename title to Subject; two columns"). Copilot, when it is on, is asked only for what the rules can't do.
- **Modules**: a list with search, filters, sorting and paging, plus add, show, change and delete pages, one resource controller and `Route::resource`.
- **Modals**: a Blade component with a native dialog and its form; it reopens after validation errors.
- **Line items**: master-detail rows people add and remove. They are saved as a list in one column, or in their own table with a line model; the table, model and `hasMany` relation are made for you.
- **Open a Blade view...**: reads an existing page, including one written by hand, into parts. What the rules can't read stays as Blade code. The layout, other sections, CSS, record values and the page's own variables are kept, and only that view is written again, after the review.
- **Livewire** (Made with): pages, modules and modals as Livewire 3 (or 2) components.
  - A module is one component with live search, filters, sortable columns, paging, and add / change in a dialog.
  - Values are kept in one `$form` array, so no field name clashes with Livewire's own names.
  - Empty texts are saved as null.
- **JSON API**: an API-only design, or "Also a JSON API" for a module. It makes an API controller, resource, requests, `Route::apiResource`, a feature test and an OpenAPI 3 file (`docs/openapi/<name>.yaml`).
- **Blade code** part, and field names are now unique within each form instead of across the whole page.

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
