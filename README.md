<!--
  JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
  Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com> - https://microrepair.net
  Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
-->

# JR NetBeans Pilot

A NetBeans plugin that sends your question to the **Microsoft Copilot app for Windows** and puts the code from the answer into the file you are editing: at the cursor, or in place of the selected code.

The **Copilot Agent** window turns the chat into a coding agent. It sends the file you're editing together with its related files (for Laravel: views, controllers, models, routes...), reads the complete files Copilot answers with, and writes them into your project after you review a diff. It also sends Copilot the files it asks for, and one click undoes everything it wrote.

The **Laravel Tools** (experts, generators, Generate from a Database Table, Duplicate a Tab / Page, Form from PDF/DOCX, Laravel Docs, tests, names in the editor) need no AI; Copilot helps them when it is on. A **privacy filter**, on by default, sends Copilot only code: data files are left out, and personal data, PHI and secrets are replaced by placeholders that are put back on your PC.

It's the NetBeans companion of [JR Copilot Code](https://github.com/jorodriguezpr/jrcopilotcode) (VS Code) and uses the same bridge. It works with both Copilot screens: the work (Microsoft 365) one and the consumer one for personal accounts.

## The Visual Builder

Design Laravel pages by drag and drop, as in a desktop RAD tool. Drop fields and components from the palette, place them in 12 columns, set their properties and events in the Object Inspector, bind them to your models, and pick a theme. **Build page** writes the Blade view, the controller and the routes. You review them before anything is written, and no AI is needed.

![The Visual Builder: palette, canvas and Object Inspector](docs/screenshots/visual-builder.png)

**Place each field where you want it.** Drag a part's right edge and it snaps to the 12 columns:

![Dragging a field's edge to change its width](docs/screenshots/resize-columns.png)

**Pages that look modern from the start.** Every new page gets a theme; pick Modern, Soft, Corporate, Dark or Minimal and your accent color:

| The page you build (Modern) | On a phone |
| --- | --- |
| ![A client form in the Modern theme](docs/screenshots/theme-modern.png) | <img src="docs/screenshots/theme-modern-phone.png" alt="The same form on a phone" width="260"> |

![The same form in the Soft, Corporate, Dark and Minimal themes](docs/screenshots/themes.png)

**Dashboards, charts, scheduling and data**, made in the builder and filled from your models:

![A sales dashboard: stat cards, bar, donut, area, gauge and funnel charts](docs/screenshots/page-dashboard.png)

![Team planning: scheduler, Gantt chart, chat, pivot grid, tree list and a data grid](docs/screenshots/page-planning.png)

**Maps** with your records as pins, and a location picker for forms:

![A store map: list, pins, popup and a delivery route](docs/screenshots/page-maps.png)

## Requirements

- Windows 10 or 11.
- NetBeans **21 or newer**.
- The Microsoft Copilot app (`copilotapp.exe`), installed and signed in.

## Install

1. Download `jrnetbeanspilot-<version>.nbm`.
2. In NetBeans: **Tools → Plugins → Downloaded → Add Plugins...**, choose the `.nbm` file, then **Install**.
3. The plugin is not signed, so NetBeans asks you to confirm. Choose **Continue**.

## Use

| What | How |
|---|---|
| Ask and insert code | **Ctrl+Alt+Shift+C**, the editor's right-click menu, or **Tools → Copilot App** |
| Ask and show the answer | **Ctrl+Alt+Shift+E** (the answer opens in **Window → Output → Copilot App**) |
| Insert the last answer's code again | Tools → Copilot App |
| Start a new Copilot chat | Tools → Copilot App |
| Restart Copilot with accessibility | Tools → Copilot App |
| Check the connection | Tools → Copilot App |
| Explain, Add Comments, Write Tests, Optimize (Copilot Agent) | Tools → Copilot App, or the editor's right-click → Copilot Agent |
| Every Laravel tool, the Visual Builder included | Tools → Copilot App, or Tools → Laravel Tools |
| Settings, and About (version, developer, license) | Tools → Copilot App |

1. Put the cursor where the code should go, or select code you want changed. The selected code, the file name and the language are sent along with your question.
2. Type the question. **Enter** sends it; **Shift+Enter** adds a new line.
3. While Copilot answers, its window stays visible on top, because Copilot pauses its answer when it's completely covered. The keyboard stays in NetBeans. A progress bar with a cancel button shows at the bottom right.
4. The code goes in with the indentation of the line it lands on, as one undo step: **Ctrl+Z** removes it. If the answer has several code blocks, you choose one, or all of them.

The first time, the plugin offers to restart the Copilot app with accessibility on (`--force-renderer-accessibility`), because without it Copilot's chat can't be read. Your chats are kept.

## Copilot Agent window

**Window → Copilot Agent** (or **Ctrl+Alt+Shift+A**, or Tools → Copilot App → Copilot Agent) opens a chat with Copilot that knows your project. Copilot can only chat, so the plugin does the rest: it collects the files, applies Copilot's answer to your project, and fetches the files Copilot asks for.

1. **Context.** Open the file you're working on. The window shows it plus its related files, which all go along with your question. Use **Files...** to untick some or add others.

   | Laravel file you're editing | Related files sent with it |
   |---|---|
   | View (`resources/views/...blade.php`) | controllers that render it, views that extend or include it, its layout, components and partials, the models those controllers use, routes that show it |
   | Controller | the views it renders, the models and form requests it uses, the routes that point to it |
   | Model | controllers that use it, its migration, factory and policy |
   | `routes/*.php` | the controllers and views in it |

   Other projects: files pulled in with relative `require`/`include` (PHP) or `import` (JavaScript/TypeScript), and classes found through composer's PSR-4 map. The first question of a chat also carries a short list of the project's files, so Copilot knows where things are. Later questions in the same chat send only new or changed files.
2. **Ask.** Type your request, for example *improve this layout and make the menu responsive*. Write `@ProductController`, `@layouts.app` or `@routes/web.php` to send other files too. With **Agent** ticked, Copilot is told to answer with the complete content of every file it creates or changes, each one starting with its path (`// FILE: app/Http/Controllers/HomeController.php`). For a big file it may instead send only the changed parts, as `EDIT: path` with `SEARCH`/`REPLACE` pairs.
3. **Review.** **Review and apply** lists the files Copilot wants to create, update, edit or delete, with a side-by-side diff. Updates that look partial (a "rest of the code unchanged" comment, or much shorter than the current file), edits whose SEARCH text isn't in the file, and deletions start unticked. Nothing is written until you press **Apply selected**. In a git project, a checkpoint is saved first as a git stash entry, without touching your files.
4. **Check.** The written files are checked: PHP files with `php -l`, and Blade files for an `@if`, `@foreach` or `@section` left open. Problems come with **Ask Copilot to fix them**, which sends them along with the files as they are now.
5. **Undo.** **Undo these changes** puts every file back and removes the files the plugin created.

**Plan first.** For a bigger job, for example *add a Category module with a migration, model, controller, views and routes*, tick **Plan first**. Copilot answers with a list of steps, one per file. Untick any steps you don't want and press **Run the plan**: the plugin asks Copilot for each step in turn, shows its review, and goes on after you apply it. When a step isn't applied or has problems, the plan pauses with **Continue** and **Skip**.

**Right-click in the editor → Copilot Agent:**

| Action | What it does |
|---|---|
| **Fix with Copilot...** | Paste the error message or stack trace; it's taken from the clipboard when it looks like one. The project files the error names, the cursor line and the result of `php -l` on the file go along. |
| **Explain** | Explains the selection, or the whole file without a selection. |
| **Add Comments** | Adds docblocks and short inline comments without changing what the code does. |
| **Write Tests** | Creates PHPUnit tests in `tests/` for the selection or file. |
| **Optimize** | Improves readability, performance and Laravel best practices without changing behavior. |

**More ▾ menu:**

- **Project notes.** Opens `.jrpilot/notes.md`, your conventions (Laravel version, CSS framework, language of the texts...), which is sent with the first question of every chat. When Copilot writes `REMEMBER: ...`, one click adds it to the notes.
- **Saved chats.** Every chat is saved per project in the NetBeans user folder, not in your project. Reopen or delete them; reopened chats keep their Review buttons.
- **Git: review my uncommitted changes.** Sends your `git diff` and asks Copilot for bugs, security problems and improvements.
- **Git: write a commit message and commit.** Copilot writes the message and you edit it. **Commit** runs `git add -A` and `git commit` with your own git identity.

**Laravel facts** go with the first question of a chat: the table columns read from the migrations, and the names of the `.env` settings (never their values). You can also include the routes from `php artisan route:list`; that's off by default, because it starts your app.

More:

- **Files Copilot asks for.** When Copilot writes `NEED FILE: path`, the plugin sends that file, either when you click the button or automatically (see Options), up to 3 rounds per question.
- **Commands.** Commands Copilot suggests (`RUN: php artisan migrate`) are shown with a Copy button. The plugin never runs them.
- **Single code blocks.** Every block also has **Insert at cursor**, **Copy** and **Open**.
- **Safe paths.** Files are only written inside the project folder.
- **New chat.** Starts a new chat in the Copilot app. The next question sends the project files again.
- **Size limit.** Copilot's chat box has a size limit. Questions are kept under 18,000 characters of project files by default; a 22,700-character question was tested and worked. Files that don't fit are only named, and Copilot can ask for them.

## Laravel Tools (no AI)

**Tools → Laravel Tools** (and right-click in the editor → **Laravel Tools**). These tools come from [JR NetBeans AI Brain](https://github.com/jorodriguezpr/JRNetbeansAIBrain) and need no AI. They work with Copilot on or off. Their results show in the Copilot Agent window (called **Laravel Tools** while Copilot is off), and every change goes through the same review with a diff, the check and **Undo**.

- **Laravel experts**: CRUD pages or an API for a new table (`crud for products with name, price decimal`), new fields (`add a field notes text to products`), relationships, list tools, policies, factories and seeders, controller tests (**More Generators...**), reviews of the file or the project, automatic fixes, wrong route and view names, and the Laravel version and upgrade check. Type `/expert ...` in the window, or use the menu.
- **Generate from a Database Table...**: reads the structure of your database with the project's own PHP and settings (tables, columns, keys; no rows), then makes the pages or an API for the table you pick.
- **Duplicate a Tab...** and **Duplicate a Page / Form...**: copy a tab of a page with tabs, or a whole Blade page, with its routes, controller methods and requests.
- **Style a Page, Form or Module...**: gives the page in the editor one modern, consistent look, including every file it includes. See [Style expert](#style-expert-themes) below.
- **Trace This Button, Link or Form**, **Add an Action Button to a Data Grid...** and **Check Queries Against the Database...**: the RAD tools. See [RAD tools](#rad-tools-trace-grid-buttons-query-check) below.
- **Connect to an API (Client, Pages, Models)...**: everything needed to call an API on your network or on the internet, made from sample JSON. See [Connect to an API](#connect-to-an-api) below.
- **Table Designer**: create a table, or change, rename and remove the columns, indexes and foreign keys of one that is there; one migration with its undo, the model follows. See [Table designer](#table-designer) below.
- **App Map**: every page and route with its controller, views, models, middleware and who may open it; the models; the views nothing opens; warnings. See [App map, access, menu, audit](#app-map-access-menu-audit) below.
- **Routes & Access**: roles x pages, checked on every web page; a Users & roles page; `@jrcan` in Blade.
- **Menu Editor**: the app's menu, by groups, put in the layout; it leaves out the pages the user may not open.
- **Audit Trail & Record Ownership**: who changed what (old and new values), and records each user sees only for themselves.
- **Dashboard Builder**: numbers, charts, the latest records and saved queries on one page; each user sees the numbers of what they may see.
- **Query Builder**: joins, sums and counts, filters with parameters, a preview of the rows; saved as a query class with an optional JSON / CSV page.
- **Languages**: the views' texts put in `__()`, the translations in a table, and a language switcher on every page.
- **Data Grid for a Model**: a server-side grid with search, filters, sorting, totals, a window to add / edit / view, inline edit, bulk delete, export (Excel, CSV, PDF, print) and import (CSV, Excel, JSON). See [Data grid](#data-grid-inline-edit-export-import) below.
- **Quick Connect to an API** and **API Functions**: call an endpoint, then make its function in a new or an existing controller (and a model from its answer); list, edit and call every API function of the app. See [Quick connect and API functions](#quick-connect-and-api-functions) below.
- **Form from PDF/DOCX...**: turns a blank PDF or Word form into `resources/forms/<id>.json`, plus the Laravel pages that show it, either keeping the document's look or as a web form.
- **Fix the Last Laravel Error...**: reads the newest error in `storage/logs` and applies the expert's fix when it knows one.
- **Run Tests**: Pest or PHPUnit. It asks first when the tests could touch your real database.
- **Laravel Docs (offline)**: the documentation for your project's Laravel version (downloaded once, about 3 MB).
- **In the editor**: completion of route, view, config, translation and column names, and Ctrl+click opens them.

**When Copilot is on, it helps where a rule is not enough:**
- the fields of a new entity the request doesn't list;
- the rest of a longer request after a template made its part (**Ask Copilot for the rest**);
- an error or failing tests the experts can't fix (**Ask Copilot to fix them**);
- refining a form, and **Customize a Form with Copilot...**;
- turning your own words for a look into theme settings (**Ask Copilot** in the Style expert).

In Agent mode, a request a template covers (CRUD, field, relationship, list, policy, factory, tests) is made by the template first, without asking Copilot. To turn that off, untick "Laravel templates first" in Options.

## Style expert (themes)

**Tools → Laravel Tools → Style a Page, Form or Module...** (also right-click in the editor → **Laravel Tools**, or type `style this module with a modern blue look` in the window). Open any Blade file of the page first. That can be the page itself, a tab, a form partial or a modal.

**What it styles together**
- **A module:** when the folder holds two or more of index, create, edit and show, all of those pages.
- **Included files:** every file the pages include, 4 levels deep: tabs and their bodies, `_form`, modals and partials.
- **Modals:** Bootstrap `.modal` and `<dialog>`. They get the theme's class, so they match even when the layout shows them elsewhere (for example from `@push('modals')`).
- **Not changed:** files that other pages also include, and Blade components. Inside these pages they take the theme anyway.

**The wizard** has six steps, and you can apply at any step:
1. **What to style.** Shows the files it found, the theme's name, and a choice between everything listed and only the file in the editor.
2. **A look to start from.** Ocean, Royal, Forest, Sunset, Candy, Corporate, Clinic, Midnight (dark), Graphite (dark) or Elegant. You can also describe it: `dark purple with round buttons`, `elegante azul marino, compacto`, `#0f766e and Poppins`. Words are read by rules, with no AI. When Copilot is on, **Ask Copilot** handles words the rules don't know; only your words are sent.
3. **Colors:** a main color, an accent color, the grays, light or dark, the page background (plain, tint or gradient) and the table header.
4. **Font and size:** one font for every control, label and table (14 fonts, or a system font with no download), another font for titles if you like, and the text size.
5. **Shape:** corners, spacing, shadows, and the style of inputs, buttons, tables (striped, lined or rows as cards), tabs (underlined, pills or boxed) and modals (clean, colored header or glass).
6. **Check:** a summary, plus the contrast of buttons, links and text.

A drawing of the theme changes as you choose. **Preview in the browser** shows the theme on a full sample page with a form, tabs, a table with paging, a modal and alerts.

**What it writes**
- **One stylesheet:** `public/css/jrtheme-NAME.css`, made from your settings. Every rule sits inside the class `jrt-NAME`, so the rest of the app keeps its look. It styles inputs, selects, check boxes, file inputs, buttons, cards, tables (DataTables and Laravel pagination too), tabs, modals, alerts, badges and menus. It works with Bootstrap 5, Tailwind or plain CSS, and needs no build step.
- **Text stays readable:** if a color is too light or too dark for text, buttons and links use a darker or lighter shade, so text keeps a contrast of at least 4.5:1.
- **In the Blade files:** whole lines between marked comments. A wrapper goes around each page's content, inside `@section`, inside an `<x-...-layout>` after its slots, or inside `<body>`. The stylesheet link uses `@push` when the layout has a styles stack, and `@once` otherwise. The theme's class is added to each modal.
- **Review and Undo:** every change goes through the review, and **Undo** takes it all back.
- **Changing your mind:** run the wizard again to change the theme; your settings are kept in the stylesheet's first line. Applying replaces the old theme instead of adding a second one. **Remove the theme** gives the files back as they were.

## RAD tools (trace, grid buttons, query check)

Three tools for working on an application that already exists. They read the project's files by rules, need no AI, and work with Copilot on or off.

**Trace This Button, Link or Form (Page to Controller)**

Put the cursor on a button, link, input or form, then run the trace (right-click → **Laravel Tools**, or type `trace this button`). The cursor can be in a Blade view, or in the HTML a controller builds, such as the action column of a DataTables grid. A window lists the path. Double-click a step, or press Enter, to open its file at that line:

1. **The element**, and **the JavaScript that listens to it**: inline handlers, jQuery (`$('#id').on(...)`, `$(document).on('click', '.class', ...)`), `addEventListener`, Alpine and Livewire. It looks in the page, the views that include it, the scripts they load, and any view or script that names the element's id or class.
2. **The requests** that code sends: `$.ajax`, `$.get`/`$.post`, `fetch`, `axios`, `window.location`, a form's action, or a helper function the URL is given to. A URL made of `{{ url() }}`, `{{ route() }}`, variables and `+` is put together, and a value the page adds when it runs shows as `{}`.
3. **The route** each URL reaches, with its name and middleware. Every route file is read: groups with `prefix()`, `name()`, `middleware()` and `controller()`, resources, and route files loaded inside a group.
4. **The controller method:** the request values it reads, its role and permission checks, the tables it reads, writes or deletes on each connection (also in the methods of the same class it calls), the views it renders, and what it answers (JSON, a file, a view, a redirect, grid data).

**Gaps** are marked ✖: no JavaScript for the element, a URL that reaches no route (with the closest routes), a verb no route takes (Laravel would answer 405), or a missing controller or method. The trace is also written in the Agent window, and **Copy as Text** copies it.

**Add an Action Button to a Data Grid...**

Open the page with the grid (`$('#id').DataTable({...})` with an ajax URL), the tab or partial that holds the table, or the grid's controller. From the **Visual Builder** too: select the part that holds the grid (an imported table, a **Blade code** part with a DataTables grid, or an **@include**) and press **Add an action button to this grid...** in the Part tab; with nothing selected, **Add an action button to a grid of this page...**. NetBeans comes to the front with this dialog, for that page and that grid. Then choose the grid, the button's text and what it does:

- **Run an action on the server:** set a column to a value, delete the record, or only find the record and write the rest yourself. It asks "Are you sure?" first unless you untick that.
- **Download a file:** the record's column with the file's path, sent with `Storage::download`.
- **Open a page of the application:** an existing GET route, with the button's value in the URL. No new route or method is made.

You can also choose **only for the roles** (for example Admin), an icon, a color, and the names. The method, URL, route name and CSS class are suggested in the style of the grid's code, and every one can be changed.

What it adds, copied from the code that is there:
- **The button,** in the grid's action column (`addColumn('action', function ($row) {...})`, or `'action' => $buttons` in rows built in a loop). It is a copy of a button of that column: its classes, tooltip, icon and the value it carries (`data-id="'.$row->id.'"`). What that button does, such as opening its modal, is not copied. When the buttons are made in `if`/`else` blocks, the new one goes before the `return`, so every row gets it.
- **Its click handler,** next to the copied button's handler and written like it: the same delegation and quotes, the same way of reading the value, the page's confirm and message library (SweetAlert, Swal, toastr or alert), the CSRF token only when the page has no ajax setup, and the grid refreshed the way that handler refreshes it.
- **The route,** right after the grid's data route, in the same style (with or without the leading slash, `[Controller::class, 'method']` or `'Controller@method'`, a name only when the grid's route has one).
- **The method,** right after the grid's data method. It uses the grid's own query (`DB::table($this->table)`, the connection, or the model), the key column the buttons carry, and the controller's form of JSON answers.
- **With roles,** the check goes on the button and in the method, written the way the controller already checks roles (Spatie `hasRole`/`hasAnyRole`, or `can`).

The controller, the routes file and the page's script are shown as changes to review, and **Undo** takes them all back.

**Check Queries Against the Database...**

Choose this file, all controllers, or the whole `app/` folder. Every query is checked on its own connection (`DB::connection('x')`, or the model's `$connection`), against the structure of that database: tables, views and columns, read with the project's own PHP and settings. No rows are read, and the code is not run.

- **What it reads:** `DB::table()` chains (where, select, orderBy, pluck, join, update, insert, upsert ...), Eloquent model calls (`Order::where(...)->update([...])`, `create([...])`), and raw SQL (`DB::select`, `DB::update`, `DB::statement`), including aliases and joins. A table or column name written in a property (`$this->orders_table`) or a constant is followed.
- **Problems:** a table or column that is not in that database, with the closest real names (`aproved_by` → `approved_by`). Names made at run time are counted, not guessed. A connection that cannot be read is reported once.
- **Values:** for each column the code writes literal values to or looks for (a status column, for example), the values and every place each one is set or looked for. It warns about values that differ only in case, or look like a misspelling of a value the code writes.

## App map, access, menu, audit

Four tools (Tools → Laravel Tools) for the parts every business app needs. None of them needs AI, and every change is shown for review before it is written.

- **App Map:** a window with every route grouped by URL: controller method, views, models, middleware and who may open it. Double-click a line to open its file. It warns about routes that change data and that guests can send, controllers or methods that are not there, views nothing opens, and menu links whose route is gone. Copy gives the map as Markdown.
- **Routes & Access:** name the roles, then tick which roles open each page (`orders.*`, `orders.index` or `/reports/*`; `guest` = not logged in). It writes:
  - `config/jraccess.php` with the rules;
  - a middleware on every web page (403 for a role that may not open it; guests go to the login page);
  - the users' role column, a Users & roles page at `/access/users` (super role only) and `php artisan jraccess:role`;
  - `@jrcan('page.name')` for Blade, and feature tests.

  If the app uses spatie/laravel-permission, its roles are used.
- **Menu Editor:** links (page or URL) in groups, written to `config/jrmenu.php` and shown by one partial at the top of the layout (`@include('vendor.jrmenu.menu')`). The menu leaves out pages the user may not open and routes that are gone, marks the open page and folds on a phone.
- **Audit Trail & Record Ownership:** per model, `Audited` keeps every add, change and delete with who, when, the old and new values, and the page. `OwnedByUser` gives a new record the logged-in user as its owner, and each user then finds only their own records; the super role and the "see all" roles find every record. The Audit trail page at `/audit` has filters and shows one record's history.

After applying: `php artisan migrate`, then `php artisan jraccess:role you@example.com admin`.

## Dashboard, queries, languages, safe regeneration

Three more tools (Tools → Laravel Tools), none of which needs AI:

- **Dashboard Builder:**
  - **Widgets:** numbers with the change from the period before, charts (bars, lines, pies) by month, day or a column, the latest records, and saved queries.
  - **Where they are kept:** `config/jrdashboard.php`, shown at `/dashboard` with Chart.js. Every chart also opens as a table, and shows as simple bars offline.
  - **Who sees what:** the widgets read through their models, so record ownership applies, and a widget can be limited to some roles.
- **Query Builder:**
  - **Building it:** the table, joins, columns with sums and counts, filters with fixed values or parameters, the order and a limit.
  - **Preview:** runs it on the app's database inside a transaction that is rolled back, showing the SQL and the first rows.
  - **What it writes:** `app/Queries/{Name}.php` with `query($params)` and `get($params)`, and optionally `/queries/{name}` (JSON, or CSV with `?format=csv`). The builder opens a saved query again.
- **Languages:**
  - **Texts:** puts the views' visible texts in `__()`.
  - **Translations:** edited in a table and saved in `lang/{code}.json`. Spanish, French, Portuguese and German are filled in for the plugin's own words.
  - **Switcher:** added to the menu. The language of every page follows the switcher, the user's `locale` column or the browser.

**Made again without losing your code:**
- **Keep blocks:** files the generators make again (data grid controllers, pages and tests, query classes, the dashboard page) have `@jrpilot-keep` blocks. Your code inside them stays.
- **Changes elsewhere:** a file changed outside its keep blocks is not overwritten; the review says so.
- **Grid hooks:** each data grid also calls `app/Hooks/{Model}GridHooks.php`, which is written once. Use it to change the rows, the rules, the values saved, what happens after a save, and whether a record may be deleted.

## No migrations mode (SQL scripts) and database protection

For projects whose database is changed with SQL run by hand, not with `php artisan migrate`. Three tools (Tools → Laravel Tools), none of which needs AI:

- **No Migrations Mode (SQL Scripts Instead of Migrations)...** adds `DB_NO_MIGRATIONS=true` to the project's `.env` (you review it first). From then on, every tool that makes a migration writes a SQL script in `database/sql/` instead. That covers Table Designer, CRUD, data grids, access, the audit trail, API models, the Visual Builder, form pages, add a field, error fixes, and Copilot's answers.
  - **The SQL:** it is exactly what Laravel would run on that connection (SQL Server, MySQL, PostgreSQL or SQLite). The plugin reads it with Laravel's "pretend" mode, which runs nothing on the database and makes no `migrations` table.
  - **Safe to run twice:** each statement that adds a table, column, index or key checks first that it does not exist. SQL Server uses `OBJECT_ID`, `COL_LENGTH` and `sys.indexes`; PostgreSQL and SQLite use `IF NOT EXISTS`. Statements a database cannot check in SQL get a `-- jrpilot:skip-if` line, which the Run button reads.
  - **Nothing destructive runs:** a statement that drops, renames or changes an existing table or column is written as comments, under `-- DESTRUCTIVE, NOT RUN`. It runs only if you remove the comment marks.
  - **A migration that cannot be turned into SQL** is left unticked in the review, with the reason.
- **Run a SQL Script on the Database...** (also in the editor's right-click menu, and as a button after applying the scripts) runs a `.sql` file on the project's connection.
  - **Before it runs:** it shows the connection, the database and the statements, and asks. Each script runs in one transaction: if a statement fails, nothing of that script stays (on MySQL, table changes cannot be rolled back; the dialog says so).
  - **If the script was changed:** statements that drop, rename or change something ask a second time.
- **Protect My Database (Block Migrate and Wipe Commands)...** adds a marked block to `AppServiceProvider::boot()`. The same tool removes it.
  - **Always blocked:** `migrate:fresh`, `migrate:refresh`, `migrate:reset`, `migrate:rollback` and `db:wipe`. On Laravel 11 and later it also uses Laravel's own `DB::prohibitDestructiveCommands()`.
  - **Blocked in no migrations mode:** `migrate` and `migrate:install`. That check reads `.env`, so with a cached config (`php artisan config:cache`) only the always-blocked commands stay blocked.

The plugin itself never runs `migrate` or any command that drops tables. Its own database reads (table structure, query preview) only read, and the query preview is always rolled back.

## Table designer

**Tools → Laravel Tools → Table Designer (New or Change a Table: Migration, Model)...** (or type `design a new table for products`). It needs no AI.

- **A new table:** type the model's name; the table's name follows. Add the columns: name, type, size, decimals, nullable, default, unique, index, enum choices (`draft, sent`), and for a **foreign** column the table it points to and **On delete**. Tick created_at / updated_at and soft delete, then choose what to make: the migration and the model, plus CRUD pages or a data grid.
- **Change a table:** choose its model. Every column shows as it is now. Type a new name to rename a column, change its type or size, tick **Remove** to drop it, or **Add a column**.
  - **The migration:** one migration with a `down()` that undoes it. Foreign keys and indexes are dropped before renames and changes, and made again after.
  - **The model:** `$fillable` and `$casts` follow the renamed and removed columns.
  - **New columns:** they can also go to the forms, validation, lists and factory.
  - **Leftovers:** the review lists the places in the code that still use a renamed or removed column.
- On Laravel 10 or older, changing a column needs `doctrine/dbal` (the review says so).
- In no migrations mode the migration becomes a SQL script, and removed or renamed columns are written as comments that do not run (see above).

## Data grid (inline edit, export, import)

**Tools → Laravel Tools → Data Grid for a Model (Inline Edit, Export, Import)...** (or type `make a data grid for orders`). It needs no AI.

1. **Choose the model.** Its columns are read from the database when its structure was read before (Generate from a Database Table), else from the migrations.
2. **For each column:** Show, Search, Sort, Edit in grid, In window, Total, and its Format (text, money, number, date, datetime, boolean, badge). Money columns get a total by default, long text stays out of the grid, and foreign keys show the related record's name.
3. **What the grid does:** the add / edit / view window, inline edit, delete, bulk delete, the export formats, import and its key column. Then the title, the URL (`/orders/grid`), the middleware and the controller's name.

**On the page:**
- **Search and filters:** the search box looks in the text columns, and each column can be filtered. Sorting and paging happen on the server, so big tables stay fast. The footer totals add up all the filtered rows.
- **Add / edit / view:** each in a window, with the right field for each column and the validation errors at the fields.
- **Inline edit:** double-click a cell, change it, press **Enter** (Esc cancels). The value is checked with that column's rule.
- **Delete and bulk delete:** delete one row, or tick rows and delete them together.
- **Export:** Excel, CSV, PDF and Print, with the same search, filters and sorting as the screen.
- **Import:** choose a CSV, Excel or JSON file. Its headings are matched to the columns, then choose **Add new rows**, **Add new rows, update the ones found** or **Only update the rows found** (found by the key column), and **All or nothing**. The report lists how many rows were added, updated and skipped, and the problem of each bad line.

**Fields in the window:**
- **Foreign keys:** a search box over the related table, by its name column.
- **Linked choices:** for example, the state's choices follow the country chosen.
- **Auto-fill:** choosing a product fills its price.
- **Uploads:** columns named like photo, image or file get a drop zone with a preview; run `php artisan storage:link` once.
- **Show when:** a condition (`status=shipped`) shows a field only for those values.
- **Step:** a step number splits the window into steps.

**Related records:** when other models point to this one (orders → customer), each record gets a page with its fields and a grid of each related model, showing only its rows.

**The code:** `app/Http/Controllers/OrderGridController.php` describes the columns once (`$columns`), with the rules, the row as the grid shows it, the exports and the import. The page is `resources/views/orders/grid.blade.php`, the routes are one block in `routes/web.php`, and the tests are `tests/Feature/OrderGridTest.php`. Every grid shares `app/Support/JrGrid` and `public/vendor/jrgrid`. They are written once and never replaced, so you can change them.

## Connect to an API

**Tools → Laravel Tools → Connect to an API (Client, Pages, Models)...** (or type `connect to an external api`). A wizard in four steps writes the code that calls an API, sends it data and saves what it gives. It needs no AI.

**1. The API**
- **Name and base URL:** for example `Billing` and `https://api.example.com/v1`, or `http://10.0.0.5:8080/api` for a server on your network.
- **Where it is:** on your network or on the internet. **Accept certificates that are not public** is for servers with a self-signed or company certificate. You can also give a proxy.
- **Sign-in:** none, Bearer token, user and password (Basic), an API key in a header or in the query, or OAuth2 client credentials (the token is kept in the cache until shortly before it ends). Secrets go into `.env` only.
- **Timeout and retries.** A retry happens only when the API can't be reached; an error answer is not sent again.
- **Other headers** sent with every call, such as `Accept-Language: es`.
- **Import a cURL command:** paste a `curl` command from the API's documentation, Postman or a browser's *Copy as cURL*. The URL, method, headers, sign-in and JSON body fill the API and a new endpoint. The Windows `^` form works too.

**2. Endpoints**
- **What each one has:** its method, path (with parameters in braces, `/invoices/{id}`), a sample query (`status=open&page=1`), sample JSON of the request (POST, PUT, PATCH) and of the answer, and where the records are in the answer (`data`, `items` ... found from the sample).
- **Names:** made from the method and path (`listInvoices`, `getInvoice`, `createInvoice`), and you can change them.
- **Try it:** calls the endpoint from the IDE with the API's sign-in, and the real answer becomes the sample. The call goes straight from your computer to the API.

**3. Models (optional)**
- **Link a model** to an endpoint, to **send a record** of the model or to **save what the endpoint gives** into it (or both).
- **Matching:** API fields and model columns with the same name are matched (`customer.name` → `customer_name`, `id` → `external_id`), and every match can be changed. The model's own `id` is never filled by a guess.
- **Key:** the API field and the column that find a saved row again (`id` = `external_id`), so saving updates rows instead of adding them twice.

**4. What it writes** (you choose the pages, the commands and the tests)
- **Settings:** a `'billing'` entry in `config/services.php` read from `BILLING_API_*` lines. `.env` gets the values you typed, and `.env.example` gets the lines without secrets.
- **`app/Services/BillingApi/BillingClient.php`:** one method per endpoint, built on Laravel's Http client. `BillingApiException` carries the status, the API's message and its field errors.
- **`app/Services/BillingApi/Data/`:** typed classes made from the samples, with `fromArray()` and `toArray()` using the API's own field names. Nested objects get classes of their own, and lists of objects become arrays of them. A linked model adds `fromOrder(Order $order)` (to send) or `toOrderAttributes()` (to save). Dates are formatted like the samples.
- **`BillingSync` and the commands:** save what comes back with `updateOrCreate`, in a transaction. Run them as `php artisan billing:save-list-invoices-to-orders --query=status=open`, by hand or on a schedule.
- **Pages at `/billing-api`:** a controller, routes (with your middleware, `auth` by default when the project has a login), form requests with rules from the request sample, and Blade pages in the project's layout and CSS:
  - **GET endpoints:** a form for the parameters, then the answer as a table (a list) or the record's fields, with **Save to ...** buttons for linked models.
  - **POST, PUT and PATCH endpoints:** a form with the request's fields. Objects show as fieldsets, lists as rows with **Add a row**, booleans as check boxes and dates as date fields. The API's own validation errors show at the fields.
  - **Sending a model record:** `POST /billing-api/create-invoice/order/{id}` sends one record. Use it from a button of a list or grid (see **Add an Action Button to a Data Grid**); it answers JSON to ajax calls.
- **Tests:** `tests/Feature/BillingApiTest.php` with `Http::fake` (PHPUnit or Pest). They check each method, what it sends, and that an error answer becomes the exception, without calling the real API.

**Changing it later:** the description is kept in `.jrpilot/api/billing.json` with no secrets. Open it again with **Open:** in step 1 to add endpoints or change anything. The code is made again, only the files that change show in the review, and each file keeps its line endings.

## Quick connect and API functions

**Tools → Laravel Tools → Quick Connect to an API (Call It, Then Make the Code)...** (or type `quick connect to the api`). One screen; it needs no AI.

1. **Call the API.** Type the method and the whole URL, the sign-in, and any headers, query parameters or JSON body. **Connect** shows the real answer: status, time, headers, the JSON and the fields it found. Numbers in the path become parameters (`/customers/7/invoices` → `/customers/{customer}/invoices`). A secret typed as a header (`Authorization`, `X-API-Key`) becomes the sign-in, so it goes to `.env` and not into the code.
2. **Choose what to make:**
   - **API name and function name** (suggested from the host and the path, such as `Billing` and `listInvoices`).
   - **Put it in** a new controller (`BillingApiController`, or `Api/BillingController` in a folder) or **an existing controller** from the list. Its other code is not touched.
   - **Route:** `routes/web.php`, `routes/api.php` or none, with its URL and middleware.
   - **Save the answer in:** nothing, **a new model** (migration and model made from the answer; objects and lists become JSON columns; the API's `id` is kept as `api_id`, unique), or **an existing model** (fields matched to columns by name).
3. **Make the code.** The changes show for review: the client and data classes, the controller function (and the save function), the routes, the migration and model, the settings and the tests. After applying, run `php artisan migrate` when a new model was made.

The function looks like this:

```php
/**
 * GET /customers/{customer}/invoices on the Billing API: answers its JSON.
 *
 * @jrpilot-api Billing.listInvoices
 */
public function listInvoices(Request $request, BillingClient $client, $customer)
{
    $query = array_filter($request->only(['status']), fn ($value) => $value !== null && $value !== '');

    try {
        $result = $client->listInvoices($customer, $query);
    } catch (BillingApiException $e) {
        return response()->json(['message' => $e->getMessage(), 'errors' => $e->errors()],
            $e->status && $e->status >= 400 ? $e->status : 502);
    }

    return response()->json(array_map(fn ($row) => $row->toArray(), $result));
}
```

**Privacy:** the answer's real values are not kept. The sample in `.jrpilot/api/` and in the tests has the same fields, types, date formats and nulls, with harmless values, unless you tick **Keep the real values**.

**Again later:** run Quick connect for the same endpoint to change it; only its function and its route line are replaced (found by the `@jrpilot-api` mark). **Open in the full wizard** moves everything to Connect to an API to add more endpoints or pages.

**Tools → Laravel Tools → API Functions (List, Edit, Call)...** (or type `show the api functions`) lists every function of `app/` that calls an API, made by JR Pilot or written by hand (Http facade, Guzzle, cURL, `file_get_contents`, the API clients and the code that uses them), with what it calls, its routes and its file and line.
- **Edit code...** (or double-click) opens just that function in the IDE's PHP editor. **Check (php -l)** finds syntax errors; **Update code** writes it back into the file, and only that function changes (Undo is in the Laravel Tools window). If the file changed meanwhile, it asks you to open the function again instead of overwriting.
- **Call the API** runs a function JR Pilot made, with the sign-in from `.env`, and shows the answer.
- **Add an API function...** opens Quick connect.

## Visual Builder (drag and drop)

**Tools → Laravel Tools → Visual Builder (Drag and Drop Pages)...** opens a page builder in your browser, for the Laravel project of the file in the editor. Only this computer can use it: it runs on 127.0.0.1, and its address has a random key.

- **Drag parts onto the page**:
  - fields: text, email, password, number, phone, web address, date, time, date and time, text area, notes, file upload, color, hidden;
  - choices: dropdown (options typed or taken from a model), multi-select, radio buttons, checkboxes, checkbox, switch;
  - layout: form, card or section, 2 or 3 columns, tabs, divider;
  - content: heading, paragraph, message box, table (rows from a model, with pages), submit button, button or link;
  - smart fields: rating stars, slider, money, tags, masked input, searchable dropdown and multi-select, password with a strength meter, image upload with drop zone, Markdown editor, signature pad;
  - layout: accordion, steps (a wizard), collapsible section;
  - data and display: stat card, progress bar, image, data table with search and sorting, calendar, file manager;
  - charts and gauges: bar, line, area, pie, donut, funnel, polar (radar), bullet, sparkline, tree map, sankey, circular gauge, bar gauge, linear gauge;
  - data access: data source, navigator, data form (bound), data grid, bound text, bound image, lookup.

  The smart fields and the data and display parts are described in [Visual Builder components](#visual-builder-components).
- **Change a part**: click it, then use the **Part** tab (label, name, required, placeholder, help, default value, options, more Laravel rules). Double-click a label to rename it on the page.
- **Shortcuts**: Undo and Redo, Del removes, Ctrl+D copies, Alt+Up/Down moves.
- **Code tab**: shows the Blade view and the controller as you build.
- **Start from a table**: **From a table...** lays out a form from the columns of a database table, or of your migrations.
- **Describe it**: type "a livewire module for suppliers with name, email and a json api", "a products api with name, price decimal", "an invoices module with number, issued date, status (draft, paid), lines (product, quantity integer, price decimal)", "a modal to add a supplier with name, email", "a customer form with name, email, phone, birth date, notes", or a change such as "add city; make email required; two columns". Rules do this without AI. Copilot (when it is on) is asked only for what the rules can't do, such as tabs or sections described in words. Its answer is a design you check on the page, and Undo puts the page back.
- **Build page** makes these files and sends them to the window's review, where you look at each change before Apply:
  - the Blade view, inside your layout and with your CSS (Tailwind, Bootstrap 5 or none);
  - a controller that shows the page and validates each form;
  - the routes;
  - the design, as `resources/builder/<name>.json`.

  The form can save with an existing model, or in a new table (a migration and a model are made). It can also only validate, leaving the saving code to you.
- **Live**: writes the Blade view on every change, so you can refresh the page in your running app. When you turn it off, the window offers Undo.
- **Three kinds** (Page tab → Kind):
  - **Page**: one page with forms.
  - **Module**: a list page with search, filters, sorting and paging, plus pages to add, show and change a record, and Delete. It uses one resource controller and `Route::resource`. Choose the list's columns, search fields and filters in the Page tab.
  - **Modal**: a Blade component with a dialog and its form. Put `<x-name />` in any page; it reopens by itself when the form has errors.
- **Made with** (Page tab): **Blade and a controller**, or **Livewire** (pages, modules and modals that update without page reloads). The Livewire output follows the project's version, 3 or 2.
  - A Livewire module is one component with live search, filters, sortable columns, paging, and add and change in a dialog, plus delete.
  - A Livewire page or module gets a page that shows it (`Route::view`). A Livewire modal is used with `<livewire:name />`.
- **A JSON API** (Kind), or **Also a JSON API** for a module: an API controller, JSON resource, form requests, `Route::apiResource` in routes/api.php and a feature test, plus an OpenAPI 3 description in `docs/openapi/<name>.yaml` for Swagger UI or Postman.
- **Line items** (layout part): rows people add and remove, each row with simple fields (master-detail, such as an invoice and its lines). The lines can be saved as a list in one column, or in a table of their own: give them a line model (for example `InvoiceLine`) and the builder makes its table, its model and the `hasMany` relation.
- **Blade code** part: Blade written as it is, for anything the parts don't cover.
- **Open a Blade view...**: reads a page of the project, including pages written by hand. Its forms, fields, labels, headings, cards and columns become parts. Anything else (tables, loops, components, `@if` blocks) stays as Blade code parts, word for word.
  - The page's layout, title, other sections and pushes, its CSS framework, its record values (`old('name', $customer->name)`) and its own variables (`@foreach ($categories as ...)`) are all kept.
  - **Build page** writes only that view, back to the same file, after you review the diff.

- **Laravel Aire forms**: pages written with `{{ Aire::open()... }}`, `{{ Aire::input(...) }}` and `<x-aire::input ... />` open as parts.
  - Their route, `bind`, ids, classes and the modifiers the builder doesn't change (`groupClass`, `variant` ...) are kept.
  - New parts can be written as Aire or as plain HTML: choose this for the page in the Page tab, and per part in the Part tab.
- **Tabs and includes in existing pages**: Bootstrap tabs are read as one tabs part, also when their header (`data-bs-toggle="tab"` or `"pill"` links) is in another place than the panes, such as the card's header.
  - Each tab keeps its pane id, link id, icon and classes, and the Duplicate a Tab BEGIN / END comments stay with their tab.
  - `@include('view', [...])` lines become include parts that show the included file's parts on the page (its Aire forms too).
    - Double-click an include (or **Edit it here**) to edit that file inside the page, without closing it; **Edit all included files here** in the Page tab opens them all.
    - Build page and Live write every changed file: the page and each included file, each with its own design.
    - **Open it alone** opens just the included file.
  - The JavaScript of buttons inside included files is found where it is, often in the main page's scripts, including delegated `$(document).on('click', '#id', ...)` handlers. **Open** goes to that line of the real file.
  - An included file opened alone also finds the scripts of the pages that include it.
  - Wrappers with their own classes (cards, card headers, flex rows ...) are kept as written.
  - Blade code parts are drawn as the HTML they hold.
- **App (live)**: next to Design, shows the page from your running app with its real CSS, JavaScript and data. The address comes from APP_URL and can be changed. With Live on, the app reloads after each change; for a page written by hand, Live asks first, and Undo is in NetBeans.
- **JavaScript**: each button, form and field shows the scripts connected to it (⚡ on the page; details in the Part tab), with Open to see the handler in NetBeans. The builder finds:
  - inline `onclick`, `onsubmit` and `onchange`, Alpine `@click` and Livewire `wire:click`;
  - listeners attached by id, class, name or form, through `getElementById`, `querySelector`, jQuery or delegated events;
  - in the page's own scripts, the files it loads, and resources/js and public/js.

  **Code** (next to each handler in the Part tab) opens a window with that JavaScript where it is: the listener (also a `function () { ... }` written inline), and the function it calls.
  - The code shows with its file's line numbers, between a few lines before and after.
  - Change it there and press **Update code**, which stays off until something changes. **Cancel** closes without writing.
  - The code is written back into its own file. When that file is open in NetBeans, the change goes into the editor (Ctrl+Z undoes it); otherwise the Laravel Tools window offers Undo.
  - Nothing is written when the file changed since the window opened.
  - **All the JavaScript of this part** shows every handler at once.

  **Make a function for an event**: a button, form or field shows this box in the Part tab under JavaScript. It is open when nothing is connected yet, and titled **Another event** when something is.
  - Choose the **Event**. Each kind of part lists its own: click, dblclick, mouseenter and more for buttons; submit, reset, input and change for forms; input, change, keyup, keydown, focus and blur for fields. The usual one is chosen first.
  - Choose **Put it in**: the page's script, or one of the local .js files the page loads.
  - **Make the function** writes a function named after the part's id and the event (`saveButtonClick`, `cityInput`). It also writes the line that ties it to the part by its id when the page loads. Radio buttons and check boxes are tied by their name.
  - The body starts with what the event usually needs (the value, the checked boxes, the form's data, the Enter key), with the cursor on its first line.
  - A button or form with no id gets one from its text (`check-button`), and the window says so.
  - The function opens in the code window first. **Update code** adds it, and **Cancel** leaves everything as it was.
  - Code for the page goes at the end of the page's last script, the one in `@push('scripts')` included, keeping its indent. If the page has no script, a new one goes at the end of the page. Undo takes it back, and Build page or Live writes it.
  - Code for a .js file is added at its end at once (Ctrl+Z in NetBeans, or Undo in the Laravel Tools window).
  - The handler shows in the Part tab right away. Until the page is built it is marked **not built yet**, and **Code** opens the script that holds it.
  - Line-items fields repeat on every row, so they are left out.

  **Edit code** opens the code of any part in the same window. It is the **</>** button of the part on the page, and the button at the top of the Part tab. Double-clicking a **Blade code** part opens it too.
  **Add an action button to this grid...** appears in the Part tab for a part that holds a DataTables grid: NetBeans opens the **Add an Action Button to a Data Grid** tool for that grid (the button, its click handler, its route and its controller method, shown for review). Build the page first when it is new.
  - The code shows at its line in the view the page makes, between the lines around it.
  - **Update code** (off until something changes) reads the code back into the page, and Undo takes it back. **Cancel** leaves it as it was.
  - What the code does not show is kept: a field's extra rules, a select's model, the included files opened here. A field must still be a field, and a form, tabs or line items must stay what they are. Otherwise the window says why and stays open.
  - A block, heading or other part can become several parts. Code the builder cannot model becomes a Blade code part, kept word for word.
  - A column or a tab shows what is inside it. Tab headers and panes are read together, so they stay linked.
  - An include shows its Blade line and its own file. **Update code** writes that file at once (Ctrl+Z in NetBeans, or Undo in the Laravel Tools window). An include opened here shows its parts as the builder writes them.
  - Build page or Live writes the page's file.

  **Runs when clicked / sent / changed** links a part to one of the page's functions. The part's id, classes and other HTML attributes can be changed in the Part tab, and they are kept when the page is built again.

The builder never replaces a view or controller it did not make. Open a design again with **Open...**, or by running the builder while its JSON is open in the editor.

## Object Inspector, server events and data access

The right side of the builder is an **Object Inspector**.

| Events of a part (server PHP and browser JavaScript) | Data sources, navigators and bound fields |
| --- | --- |
| ![The Events tab of the Object Inspector](docs/screenshots/object-inspector-events.png) | ![Data sources with a navigator and master-detail on the canvas](docs/screenshots/canvas-data-access.png) |

- **The component list** at its top lists every part of the page by name and kind. Choosing one selects it on the page.
- **Properties** shows the part's properties in a grid: the name on the left, the value on the right. The strip at the bottom says what the property in focus does. Headings, paragraphs and message boxes have an id too, so code can reach them by name.
- **Events** lists the part's events in two groups:
  - **Server (PHP)**: **OnClick** for buttons, **OnChange** for fields. Double-click the event (or press **...**) to make its handler, a method of the page's controller named after the part and the event (`raiseClick`, `fruitChange`), and its code opens.
  - **Browser (JavaScript)**: **jsOnClick**, **jsOnChange**, **jsOnBlur** and the rest. Double-click to make a JavaScript function, or to see the one connected.

**Server events** run on the server through Ajax, without reloading the page. The browser sends the values of the page's fields, and the method changes the page through its parts, by their names:

```php
$page->total->value = $page->quantity->value * $page->price->value;   // a field's value
$page->status->text = 'Checked';         // the text of a part
$page->details->visible = false;         // hide a part (a field with its label)
$page->save->enabled = false;            // disable a button, a field or a section
$page->city->options = ['sj' => 'San Juan', 'pr' => 'Ponce'];   // a dropdown's choices
$page->message('Done.', 'success');      // a message at the corner of the page
$page->focus('quantity');                // put the cursor in a field
$page->refresh('customers');             // load a data source's record again
```

- **Where the code lives:** in the page's controller, inside a `@jrpilot-keep` block, so building the page again keeps it.
- **Editing it:** in the builder's code window, which writes it into the controller (or keeps it in the design until the page is built), or in NetBeans.
- **What it can use:** models, validation and anything else Laravel can do.
- **Taking an event away:** the review notes warn when building removes its code.
- **Security:** each call carries the page's CSRF token. Without a login in the app, anyone who opens the page can run its events, and the review notes say so.

**Data access** (palette group):

- **Data source**: a model's records, one at a time, in an order you choose. It isn't shown on the page.
  - **The query:** it's in the page's controller, in a keep block, so you can add a `where` or a scope and it stays when the page is built again.
- **Bound fields**: a field's **DataSource** and **DataField** properties (the model's column; empty means the field's name). A form's DataSource binds all its fields; choose **None** to keep one out. Passwords and file uploads are never bound.
- **Navigator**: buttons for **first, prior, next, last, new, save, delete and refresh**, and "3 of 25".
  - **Saving:** Save checks the fields in the browser first, then saves through Ajax with the fields' Laravel rules. A refused field shows its message under it.
  - **Changes:** a changed record is marked, and moving away asks first. Delete asks too, and refresh puts back the saved record.
  - **Opening a record:** `?record=ID` in the page's address opens that record.
- **Data form (bound)**: a form already bound to a data source, with a navigator and a Save button. A page without a data source gets one.
- **Add fields for its columns...** (a data source's properties): tick columns of the model's table to get a bound field for each, in the data source's form. The table comes from the database, or from the migrations before the database is read. A foreign key becomes a dropdown of its model.
- **Data grid**: the data source's records in a table.
  - **Paging, search and sorting:** done by the server, so large tables are fine. Only the grid's own columns are searched and sorted.
  - **Following the data source:** clicking a row opens that record in the bound fields and the navigator, and the current record's row is highlighted. Saving, adding and deleting refresh the grid.
  - **Columns:** set in the Inspector, or **Columns from the model**. `relation.column` shows a related record's column, such as `country.name`.
  - **Inline editing** (optional): double-click a cell to change it. Only the columns of fields bound to the same data source can change, checked with those fields' Laravel rules.
- **Bound text**: one column of the current record, as text, number, money or a date, with an optional caption, prefix and suffix.
- **Bound image**: the picture in a column of the current record: a path on the public disk, or a full address.
  - **Change picture:** uploads to the public disk (`uploads`) and saves the path in the column. The record must be saved first.
  - **First time:** run `php artisan storage:link` once; the review notes remind you.
- **Lookup (another model)**: a searchable dropdown of another model's records (the name shown, the key saved). It can be bound like any field.
- **Master-detail**: a data source's **Master** property makes it follow another, such as states that follow a country.
  - **What it shows:** only the master record's rows, and its navigator, fields and grids follow the master as it moves.
  - **New records:** a new detail record gets the master's key by itself. The key column is the master model's name plus `_id` (`country_id`) unless you set another.
- **Where they work:** server events, data sources and bound fields work on a page made with Blade and its own controller (not Livewire, a module, a modal or only the view).

## Charts and gauges

![Charts drawn on the builder's canvas](docs/screenshots/canvas-charts.png)

The **Charts and gauges** group adds one **Chart** part, whose **Kind** is one of: bar, line, area, pie, donut, funnel, polar (radar), bullet, sparkline, tree map, sankey, circular gauge, bar gauge or linear gauge. The plugin's library draws them as SVG, with no outside chart library, and the builder draws them on the page as you design.

- **Numbers typed here**: one `label = value` a line, `from > to = value` for a sankey, or one value for a gauge or bullet chart.
- **Numbers from a model** (worked out by the page's controller with `App\Support\JrBuilder\JrChart`):
  - **What it measures:** how many records, or the sum, average, smallest or largest of a column.
  - **Grouped by:** a column (for example status, the largest groups first), or the month or day of a date column over the last months or days. Empty months show as 0.
  - **Gauges and bullet charts:** one number, with a minimum, a maximum and a target mark.
  - **Sankey:** flows from one column's values to another's.
- **Details:** a title, a height, tooltips on every bar and slice, a legend with percentages for pies and bar gauges, and a hidden table of the numbers for screen readers.
- **Where they work:** typed charts work on any page. Charts from a model need the page's controller (not a modal, or a page read as only its view).

The builder is also more compact: smaller palette icons (three to a row), and smaller labels, fields and options in the top bar and the Inspector.

## Maps

![A store map from a model: a list beside the map, a popup, and a delivery route](docs/screenshots/page-maps.png)

The **Maps** group adds a **Map** part and a **Location picker** field. The plugin's own library draws the maps, with no outside map library. The map pictures (tiles) come from [OpenStreetMap](https://www.openstreetmap.org/copyright), and every map shows its credit.

- **Map**: places as pins, with a popup for each (title, more text and an **Open** link).
  - **Places typed here:** one a line, `latitude, longitude | title | more text | link | color`.
  - **Places from a model:** pick the model and its latitude, longitude, title, text and color columns. The page's controller reads the records, and the popup's link can open a route with the record (for example `stores.show`).
  - **Moving around:** drag, mouse wheel, double click, pinch on phones, the + and - buttons, arrow keys, **Show all** and full screen.
  - **Options:** places close together grouped in a circle with how many, a line through the places in their order (a route), a list of the places beside the map (under it on phones), a search box, the center and zoom, and the height.
  - **Changes are saved:** with a model, dragging a pin saves its new latitude and longitude through the page's own route. Only those two columns can change, and only with numbers in range.
![The map on the builder's canvas, with its settings in the Inspector](docs/screenshots/canvas-maps.png)

- **Location picker**: a field whose place is picked on a map (in **Properties**, **Shows as > Location on a map**).
  - **Picking the place:** click the map or drag the pin. **My location** uses the device's location; **Address search** is optional and asks OpenStreetMap's search only when the user presses **Find**.
  - **One column or two:** a text field holds `latitude, longitude`. To keep two columns, set **Longitude goes to the field** to the other field's name: this field then holds the latitude.
  - **Checked by the controller:** a valid `latitude, longitude`, or a latitude between -90 and 90.
  - **Works with data sources:** the pin follows the navigator from record to record.
![A form with a location picker: address search, My location, and the pin](docs/screenshots/page-location.png)

- **Other map tiles:** OpenStreetMap's tiles are free for light use. For a busy site, choose **Other tiles** and give your own tile server's address (with `{z}`, `{x}` and `{y}`) and its credit, or pick **OpenTopoMap** for hills and heights.

## Page themes

![The Page tab with the Theme settings, and the canvas in the Dark theme](docs/screenshots/page-themes-dark.png)

New pages start with the **Modern** theme. Change it in **Page > Theme**; the canvas shows it as you design:

- **The themes:**
  - **Modern:** white cards and indigo.
  - **Soft:** rounded, violet, with a light gradient.
  - **Corporate:** navy, square and crisp.
  - **Dark.**
  - **Minimal:** no cards, black buttons.
  - **None:** the app's own look.
- **Settings:** an **accent color** (a picker and swatches), **corners** (square to very rounded), **spacing** (comfortable or compact) and **forms and sections as cards**.
- **What gets styled:** the form, labels and the required mark, fields with focus rings, selects, check boxes and radios on one line with their labels, help and error text, buttons, cards, tables and alerts. The builder's components (jrui) take the same accent.
- **How it is written:** the page gets `<div class="jr-theme jr-theme-modern">` and `public/vendor/jrpilot/jrtheme.css`, linked before the content so it never shows unstyled. It works over Bootstrap, Tailwind or no CSS framework, and before the app's CSS is built. The rest of the app keeps its look.
- **Your own colors:** change the variables (`--jr-accent`, `--jr-radius`, `--jr-bg`, `--jr-surface`, `--jr-text`...). For a theme of the whole app, use the Style expert.

## Placing parts in 12 columns

Every part has a **Layout (12 columns)** section in its Properties, so a form can be laid out where each field goes:

![The Object Inspector with a field's properties and its Layout section](docs/screenshots/inspector-layout.png)

- **Width**: 1 to 12 columns (12 = the whole row). Parts narrower than the row sit side by side; on phones each takes the whole row. You can also **drag a part's right edge** on the canvas: it snaps to the columns and shows `6 / 12` as you drag.
- **Empty columns before it**: moves a part to the right, for example a Zip field two columns in.
- **Space below**: 0 to 5, as Bootstrap's `mb-0` to `mb-5` (Tailwind: `mb-0` to `mb-8`), or as the part has it.

How it is written:

- **Bootstrap:** a `row` with `col-md-N offset-md-N mb-N`.
- **Tailwind:** a `grid-cols-12` grid with `md:col-span-N`. A small style block written once a page makes it work before `npm run build`, and with no CSS framework.
- **Reading it back:** Edit code and Open a Blade view read the widths back.
- **Buttons:** buttons next to each other share the first one's cell.

## Widgets: data management, scheduling, chat, popups, navigation

![The scheduler and the Gantt chart on the builder's canvas](docs/screenshots/canvas-widgets.png)

Six more palette groups add 28 widgets, drawn by the plugin's own library (jrui 1.4.0, no outside library) on the page and on the builder's canvas. Each widget's **Properties** come from one list, so they work the same way:

- **Rows typed here** (one a line, as the Properties say), or **rows from a model**: the page's controller reads them with `App\Support\JrBuilder\JrWidget`. The column boxes list the model's columns.
- **Changes are saved** (scheduler, Gantt chart, tree list, list, chat): with a model, the widget saves through its own route on the page. Only the columns it shows can change, and dates are checked as dates. The controller method has a keep block, so you can add a `where`, a policy check or more rules.

The groups:

- **Data management:**
  - **Tree list:** rows with a parent column; open or close, search, sort, and edit a cell or add and delete rows.
  - **Card view:** a title, subtitle, picture and more columns; search, sort, pages and links.
  - **Pivot grid:** rows by one column, columns by another, and a count, sum, average, smallest or largest. The **field chooser** lets the user move the fields; there are totals.
  - **Filter builder:** a data grid option. Conditions joined with and / or, in groups; the server allows only the grid's own columns.

    ![The filter builder of a data grid](docs/screenshots/page-filter-builder.png)

- **Scheduling and chat:**
  - **Scheduler:** day, week, month and agenda views. Drag to move, drag the bottom edge to change the end, double-click an empty time to add, double-click one to rename or delete.
  - **Gantt chart:** tasks with a parent, % done and a today line. Drag a bar to move it or its edge to change the end.
  - **Chat:** messages of a model. New ones come by themselves; a sent message gets the user's name (or Guest), and the user id if you name a column for it.
- **Buttons and loading:** button group (links, or a choice sent with the form), drop-down button, floating button with actions, load indicator, and a load panel shown while the page works or a form is sent.
- **Popups:** popup and drawer (they hold other parts), popover, tooltip, action sheet, context menu (on the part above it, the page, or a CSS selector), and a validation summary (the server's errors, and the browser's checks before sending).
- **Navigation:** menu with submenus, toolbar, multi view (swipe, dots, tabs or arrows), list (search, drag to change the order, saved in a number column), tree view (check boxes sent with the form), tile view and gallery.
- **More layout:** splitter (drag the bar between panes), scroll view and resizable box.

New field editors, under a field's **Shown as**:

- **HTML editor:** bold, lists, links. The value is HTML: clean it before you show it.
- **Date range:** sends `from - to`.
- **Range slider:** two values, sent as `low,high`.
- **Autocomplete:** suggestions you type in the Properties.
- **Speech to text:** a microphone button, in browsers that can listen.
- **Drop-down box:** search and check boxes.

**Bound parts and models:** the column boxes (DataField, a bound text's column, a chart's columns, a data source's order) list the model's columns.

- **Where the columns come from:** the database, the migrations, or, the first time, a read of the database the builder does by itself. When none of these works, they come from the model's `$fillable`.
- **Models:** a model in a folder under `app/Models` is found, with its `$table`, and the code uses its real class.
- **New models:** a model made while the builder is open shows when you come back to it.

## Visual Builder components

The palette's **Smart fields**, **Layout** and **Data and display** groups add components drawn by the plugin's own small library, `jrui.js` and `jrui.css`. When a page uses one, **Build page** copies both files into the app's `public/vendor/jrpilot/`, so there is no CDN and they work offline. They look right with Tailwind, Bootstrap 5 (they take its main color) or no CSS framework.

- **Smart fields** stay ordinary fields. A rating is still a number field, a signature is still a text area, a searchable dropdown is still a select. The form sends the same value, the controller checks it with the same rules, and the table gets the same column. Without JavaScript the plain field shows.
  - **Rating stars** (a number, 1 to 10 stars), **Slider** (a number with its value shown, and an optional sign after it such as %), **Money** (a decimal number with a currency sign, shown with 2 decimals).
  - **Tags** (a text field: type a word and press Enter; saved as `red, blue`), **Masked input** (a text or phone field typed into a pattern such as `(999) 999-9999`, where 9 = a digit, A = a letter, * = either; the controller checks the pattern too).
  - **Searchable dropdown** and **Searchable multi-select** (a select with a search box and chips; works with options typed or taken from a model).
  - **Password with strength meter** (and a Show button), **Image upload** (a drop zone with previews of the chosen pictures).
  - **Markdown editor** (a toolbar and a Preview; the show page turns it into formatted text and shows any HTML typed in it as text), **Signature pad** (drawn with a mouse, pen or finger; saved in the record as a PNG, in a long text column, and drawn on the show page).
  - Any field of a fitting type can use one: **Shown as** in the Part tab.
- **Layout**:
  - **Accordion**: sections with titles, one open at a time.
  - **Steps (a wizard)**: one step at a time with Next and Back. Next checks the step's fields first, the form's save button shows on the last step, and after a failed save the step with the error opens.
  - **Collapsible section**: a card that opens and closes (open or closed at first).
  - Accordion and Steps are looks of the Tabs part (Part tab → Look). Livewire pages show them as tabs.
- **Data and display**:
  - **Stat card**: a label and a number, either the count, sum, average, smallest or largest of a model's column (worked out by the controller), or a fixed text. It can have an icon and a link.
  - **Progress bar** and **Image** (a path in `public/` or a full address, with an optional caption).
  - **Data table (search, sort)**: the Table part with **Search, sort and CSV in the browser**. It adds a search box, sorting by any column, pages and a CSV download. A cell that starts like a spreadsheet formula is written as text.
  - **Calendar**: a month view of a model's records by a date column, with one column shown and an optional link to each record (a route such as `visits.show`). The controller sends the months around today (12 before and after by default), and the calendar moves month to month.
  - **File manager**: lists, uploads, downloads and deletes the files of one folder.
    - **Where files go:** `storage/app/jrfiles/<folder>`, which is not public. Files are sent only through the page's controller.
    - **Limits:** the kinds of file allowed, the largest size, and whether people can upload or delete. Names are cleaned, a name already there gets `-2`, a script's name gets `.txt` added, and a name cannot reach another folder.
    - **Where it works:** on a page made with Blade and its own controller (not Livewire, a module or a modal).
    - **Logins:** without a login in the app, anyone who opens the page can use it, and the review notes say so.
- **Livewire**: smart fields work in Livewire forms too. Each one is wrapped in `wire:ignore`, so Livewire keeps it drawn while its error message still updates.
- **Open a Blade view...** and **Edit code** read these components back. Settings that the code does not show, such as a stat card's model, are kept from the design.

## Copilot on or off

**Tools → Options → Miscellaneous → Copilot App → Use Copilot** (on by default). While it is off:
- the Copilot menus and editor actions are hidden;
- nothing is sent to Copilot;
- the window becomes the Laravel tools' window, and what you type goes to the Laravel experts.

This plugin uses only the Copilot app. For other AI providers (Ollama, Claude, OpenAI, Gemini, local models, jrbtbrain), use [JR NetBeans AI Brain](https://github.com/jorodriguezpr/JRNetbeansAIBrain).

## Privacy filter: only code goes out

On by default for the Copilot app (Options → Privacy filter: `on` or `off`). The label in the Copilot Agent window shows whether it's on.

- **Data files are left out**, even when the AI asks for them: `.env`, CSV/Excel, SQL dumps (migrations still go), logs, SQLite, PDFs, X12/HL7 files, keys and certificates, and everything under `storage/`, `logs/`, `backups/`, `dumps/`.
- **Private values become placeholders** such as `__EMAIL_1__` or `__PHI_3__`: e-mail addresses, phone numbers, SSNs, card numbers, Medicare ids, public IP addresses, API keys, tokens, private keys, passwords, and the values of personal/health fields (`date_of_birth`, `mrn`, `patient_id`, `member_id`, `subscriber_id`, `npi`, `diagnosis`, `first_name`, `last_name`, FHIR `given`/`family`, `address`, `city`, `phone`...). Validation rules, labels and column definitions stay as they are.
- **Your private words**: patient, client or company names, in Options (one per line) and per project in `.jrpilot/private-words.txt`.
- **The real values come back on this PC.** The placeholders in the answer are replaced before you review it, so the files written keep the real values. The real values are never sent.
- **When something is found:** `redact` sends it with placeholders and adds a note to the chat saying what was replaced (counts, never the values); `ask` asks you first; `block` doesn't send it. Window → Output → Copilot App shows exactly what was sent.

The filter works by patterns: it lowers the risk but is not a guarantee. A name in free text is only caught when it is in your private words, so keep real patient data out of code and use made-up data in tests and seeders.

## Settings

**Tools → Options → Miscellaneous → Copilot App**

| Setting | Default |
|---|---|
| Use Copilot | on (off = only the Laravel tools, no AI) |
| Laravel names in the editor (completion, Ctrl+click) | on |
| Laravel templates first in Agent mode | on |
| Privacy filter | `on` or `off` |
| When private data is found | `redact`, `ask` or `block` |
| Private words | (empty; per project also `.jrpilot/private-words.txt`) |
| Path to `copilotapp.exe` | `C:\Program Files (x86)\Microsoft\Copilot\Application\copilotapp.exe` |
| Answer timeout | 180 s |
| Instruction added to code questions | "Answer with the complete code in a single fenced code block." |
| Insert mode | `auto` (at the cursor / replace the selection) or `clipboard` |
| Several code blocks | `pick`, `all` or `first` |
| Copilot closed or not readable | `ask`, `always` or `never` restart it |
| Send the selected code | on |
| New Copilot chat for every question | off |
| Copilot Agent: project files per question | 18,000 characters |
| Copilot Agent: related files found and ticked | 8 |
| Copilot Agent: project file list | 1,500 characters |
| Copilot Agent: when Copilot asks for files | `ask` (a Send button), `always` or `never` |
| Copilot Agent: most file-request rounds per question | 3 |
| Copilot Agent: PHP executable (checks, artisan) | `php` (from PATH) |
| Copilot Agent: check the written files after applying | on |
| Copilot Agent: when the check finds problems | `ask` (a Fix button), `always` or `never` |
| Copilot Agent: most fix rounds after one apply | 2 |
| Copilot Agent: git checkpoint before applying | on |
| Copilot Agent: Laravel table columns / `.env` names / routes | on / on / off |
| Copilot Agent: save chats | on |

## How it works

The Copilot app has no API. The plugin runs a PowerShell script (`copilot-bridge.ps1`, shipped inside the plugin) that uses Windows UI Automation:

- It pastes your question into Copilot's chat box and presses Enter. It types only after confirming that the keyboard focus really is in that chat box.
- It waits until the answer is finished and its code blocks are loaded. HTML answers shown as a live preview are switched to the code view first.
- It reads the code blocks with their language, hands the keyboard back to NetBeans, and restores your clipboard.

## Troubleshooting

| Message | What to do |
|---|---|
| `LAUNCH_TIMEOUT` | Open Copilot yourself and check that it's signed in and shows a chat box. |
| `NOT_ACCESSIBLE` | Use **Tools → Copilot App → Restart Copilot with Accessibility**. |
| `FOCUS_FAILED` | Something took the keyboard while the question was being pasted. Nothing was sent; ask again. |
| `COPILOT_ERROR` | Copilot shows "Unable to load the content". Wait a few minutes; Copilot may be limiting requests. |
| `TIMEOUT` | Raise the timeout in the settings, or check what Copilot shows. |

Details of every run are in **Window → Output → Copilot App**.

## Build

Needs JDK 17+ and Maven 3.9+:

```
powershell -ExecutionPolicy Bypass -File build.ps1
```

The plugin is written to `dist\jrnetbeanspilot-<version>.nbm`. `mvn test -Djrpilot.live=true` checks the connection to the Copilot app; `-Djrpilot.ask=true` also sends it one test question.

## License

Apache License 2.0. See [LICENSE](LICENSE) and [NOTICE](NOTICE).

Developer: **Jose Rodriguez Arroyo**, <https://microrepair.net>, [github.com/jorodriguezpr](https://github.com/jorodriguezpr)

Microsoft and Copilot are trademarks of Microsoft Corporation. This project is not affiliated with or endorsed by Microsoft, and NetBeans is a trademark of the Apache Software Foundation.
