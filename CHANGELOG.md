<!--
  JR NetBeans Pilot (jrnetbeanspilot) - Copyright 2026 Jose Rodriguez Arroyo
  Developer: Jose Rodriguez Arroyo <jrpcone@gmail.com> - https://microrepair.net
  Licensed under the Apache License, Version 2.0. SPDX-License-Identifier: Apache-2.0
-->

# Changelog

## 0.29.0 - 2026-12-31

- **Maps** (jrui 1.5.0, the plugin's own map: no outside map library), in a new **Maps** group of the palette:
  - **Map part:** places as pins with popups, typed or read from a model (latitude, longitude, title, text and color columns, and a route for the popup's link). Drag, wheel, double click, pinch, keys, + and -, Show all and full screen. Places close together are grouped in a circle, and there are options for a line through the places (a route), a list beside the map, a search box, the center, zoom and height.
  - **Dragging a pin saves it** (with a model and Changes are saved on): only the latitude and longitude columns, checked as numbers in range (`JrWidget` 1.4.0, option `numbers`).
  - **Location picker field** (**Shows as > Location on a map**): click or drag the pin; **My location**; optional address search (sent only when the user presses Find). It holds `latitude, longitude`, or the latitude with the longitude in a second field. The controller checks the value, and the pin follows a data source's navigator.
  - **Map tiles:** OpenStreetMap (with its credit on every map), OpenTopoMap, or your own tile server's address and credit.
  - **On the canvas:** maps and location fields are drawn as you design (the builder page now allows https images, for the tiles).
- **Fixed:** when the browser stopped a form because a field shown as a jrui component was empty, the focus went to the hidden input; it now goes to the component.
- **Fixed:** the components drawn on the builder's canvas acted as on a live page (the builder page's security rules blocked the line that tells them they are a preview). They are now still previews there: a click selects the part.
- **README:** pictures of a store map, the map on the canvas, and a location picker.
- **Tested:**
  - **Unit tests:** 3 new tests, 276 in all.
  - **End to end:** 58 checks on a Laravel 12 app (and all earlier suites again: 51, 45, 94, 32, 19, 18, 12, 12). OpenStreetMap tiles load; all the stores show; list, popup, zoom by button, wheel and keys, panning, search; a dragged pin is saved, and the route refuses a latitude out of range or another column. On the location form: click and drag set the value, the second field gets the longitude, required and wrong values are refused, and the navigator moves the pin.

## 0.28.0 - 2026-12-31

- **Page themes** (`jrtheme.css` 1.0.0): **Modern** (the default for new pages), **Soft**, **Corporate**, **Dark**, **Minimal**, or **None** (the app's own look), in **Page > Theme**.
  - **Settings:** an accent color (picker and swatches), corners, spacing (comfortable or compact) and "forms and sections as cards".
  - **What gets styled:** labels and the required mark, fields with focus rings, selects, check boxes and radios beside their labels, help and error text, buttons, cards, tables, alerts and spacing.
  - **jrui components** take the same accent.
  - **On the canvas:** shown as you design. The builder's own tools keep their look.
  - **How it is written:** a `jr-theme` wrapper around the page, and the stylesheet linked before the content, so the page never shows unstyled. It works over Bootstrap, Tailwind or no framework, and before the app's CSS is built. Module pages (list, add, edit, show), Livewire and hand-written pages read back keep it.
- **Tested:**
  - **Unit tests:** 4 new tests, 273 in all.
  - **End to end:** 19 checks. A real form is built in all five themes on a Laravel 12 app with its Tailwind CSS not built. The Save button wears each theme's accent, fields are full width, padded and rounded, and a page's own accent and corners apply. The canvas uses the theme too.
  - **Earlier tests:** all earlier suites pass again.

## 0.27.0 - 2026-12-31

- **Parts placed in 12 columns:** every part has **Width** (1-12), **Empty columns before it** and **Space below** (0-5, as `mb-0`..`mb-5`) in a new **Layout** section of its Properties.
  - **Side by side:** parts narrower than the row sit next to each other on the canvas and on the page; on phones each takes the whole row.
  - **Resizing on the canvas:** drag a part's right edge; it snaps to the columns and shows the width as you drag.
  - **Bootstrap:** `row` with `col-md-N offset-md-N mb-N`.
  - **Tailwind and pages with no framework:** a 12-column grid, with a small style block written once a page, so it works before the app's CSS is built.
  - **Reading it back:** Edit code and Open a Blade view read the widths back. Buttons next to each other share one cell.
- **Tested:**
  - **Unit tests:** 4 new tests, 269 in all.
  - **End to end:** 12 checks. Dragging a field's edge to half width, setting widths and an offset in the Inspector, and on the built page first and last name side by side, City a third wide two columns in, one under the other on a phone.
  - **Earlier tests:** all earlier end-to-end suites pass again.

## 0.26.0 - 2026-12-31

- **Fixed: data sources could not save models with underscores in their names** (`Order_item`, `tbl_customer`):
  - **The class name:** the builder changed the model's name to StudlyCase (`OrderItem`), a class that does not exist. Model names are now kept as written; only a name typed with spaces or dashes becomes StudlyCase.
  - **The lookup check:** a lookup's `exists` rule guessed the table from the model's name (`tbl_customers`). It now names the model's class (`exists:App\Models\tbl_customer,id`), so Laravel uses the model's own `$table`.
  - **Keys:** `order_item_id` finds `Order_item` or `order_item`, whichever exists.
  - **File names:** a model's file must match its name's case exactly, as on a Linux server (Windows ignores the case).
  - **Tested:** 2 new tests, and 12 end-to-end checks that save and add records of `Order_item` with a `tbl_customer` lookup.
- **Editors and buttons:**
  - **Field editors** under **Shown as**: an HTML editor, a date range, a range slider (two values), autocomplete, speech to text and a drop-down box with search and check boxes.
  - **Buttons:** button group (links, or a choice sent with the form), drop-down button and floating button with actions.
  - **Loading:** a load indicator and a load panel that shows while server events, grids and saves run, or a form is sent.
- **Popups:** popup and drawer (they hold other parts), popover, tooltip, action sheet, context menu and validation summary (the server's errors and the browser's checks).
- **Navigation:** menu with submenus, toolbar, multi view, list (drag to change the order, saved in a number column), tree view (check boxes sent with the form), tile view and gallery.
- **Layout:** splitter, scroll view and resizable box.
- **jrui 1.4.0.**

## 0.25.0 - 2026-12-31

- **Scheduler:** day, week, month and agenda.
  - **From a model:** drag to move, drag the end, double-click to add, rename or delete.
  - **Saving:** through the page's own route, only the scheduler's columns, with the dates checked.
- **Gantt chart:** tasks with a parent, % done and a today line; drag a bar to move it or change its end.
- **Chat:** the messages of a model. New messages arrive by themselves, with no duplicates. A sent message gets the user's name (or Guest) and, optionally, the user id.

## 0.24.0 - 2026-12-31

- **Widgets:** one list describes each widget: its palette item, its Properties, the checks of its values, its Blade, and reading it back with Edit code or Open a Blade view.
  - **Rows:** typed in the builder, or from a model, read by the new `JrWidget` helper.
  - **Saving:** a widget that saves changes gets its own route and a controller method with a keep block. Only the columns it shows can change.
- **Tree list, card view and pivot grid** (with a field chooser and totals).
- **Filter builder** for the data grid: conditions with and / or, in groups. `JrData` 1.2.0 allows only the grid's own columns, and the values are bound.
- **Fixed: bound parts could not reach some models or their columns:**
  - **Tables only in the database:** with no migration and Read database not pressed yet, "Add fields for its columns" and "Columns from the model" failed.
  - **Models in a folder:** a model under `app/Models/<Folder>/` got the wrong table and the wrong class in the code.
  - **The fix:** the builder now finds the model's real file, class and `$table`. It reads the database by itself the first time, and as a last resort uses the model's `$fillable`. Foreign keys without a constraint (`customer_id`) still become a list of that model.
  - **Column lists:** DataField and the other column boxes list the model's columns. The model list is refreshed when you come back to the builder.
- **Tested:**
  - **Unit tests:** 7 new tests, 264 in all.
  - **The library:** 70 checks in Chrome.
  - **End to end:** 32 checks on a Laravel 12 app: a drag in the scheduler and the Gantt chart saves, chat sends and receives, a tree list edit saves, the filter builder filters on the server, and forged columns are ignored.
  - **Earlier tests:** the 0.23.0 (18), 0.22.0 (45), 0.21.0 (51), 0.20.0 (94) and library (59) checks pass again.

## 0.23.0 - 2026-12-30

- **Charts and gauges**: a **Chart** part with 14 kinds: bar, line, area, pie, donut, funnel, polar (radar), bullet, sparkline, tree map, sankey, circular gauge, bar gauge and linear gauge.
  - **Drawing:** SVG by jrui 1.3.0, with no outside chart library, and drawn on the builder's canvas as you design.
  - **Numbers typed in the Inspector,** or **from a model:** the page's controller works them out with the new `JrChart` helper (count, sum, average, smallest or largest of a column, by a column or by month or day of a date column; one value for gauges; flows for a sankey).
  - **Details:** tooltips, legends with percentages, target marks, and a hidden table of the numbers for screen readers. Charts from a model fall back to their typed values where the page has no controller.
- **A more compact builder**: smaller palette icons (three to a row), and smaller labels, fields and options in the top bar, the Inspector and the canvas.
- **Tested**:
  - **Unit tests:** 3 new tests.
  - **The library:** all 14 kinds drawn in Chrome.
  - **End to end:** 18 checks on a Laravel 12 app. The builder draws a dropped chart and redraws it when its kind changes. On the page, the bar, pie, line and gauge numbers match the database.
  - **Earlier tests:** the 0.22.0 (45), 0.21.0 (51), 0.20.0 (94) and library (59) checks pass again.

## 0.22.0 - 2026-12-30

- **Data grid** bound to a data source.
  - **Paging, search and sorting:** done by the server, only by the grid's columns.
  - **Following the data source:** clicking a row opens that record in the bound fields and the navigator, the current row is highlighted, and saving, adding and deleting refresh it.
  - **Columns:** from the Inspector, or **Columns from the model**. `relation.column` shows a related record's column.
  - **Inline editing:** a double-click changes a cell. Only bound fields' columns change, checked with their rules.
- **Bound text** (a column of the current record as text, number, money or a date) and **bound image**.
  - **The image:** shows a path on the public disk or an address. **Change picture** uploads to the public disk and saves the path; only the image's columns are allowed.
- **Lookup (another model)**: a palette item for a searchable dropdown of another model, which can be bound.
- **Master-detail**: a data source can follow another.
  - **What it shows:** only the master record's rows, with its navigator, fields and grids following the master.
  - **New records:** a new detail record gets the master's key. With no master record, nothing is shown or saved.
- **Add fields for its columns...**: tick a model's columns to add a bound field for each. Foreign keys become lookups.
- **jrui 1.2.0** and **jrbuilder 1.1.0** (the `JrData` helper): list, cell, image and master.
- **Fixed**:
  - **Data source names:** a data source added from the palette now gets its name at once, and its name follows its model, so forms, grids and navigators find it.
  - **Bound text spacing:** a bound text's prefix keeps its space.
  - **Sorting:** a grid ignores an older answer when sorting is clicked quickly twice.
- **Tested**:
  - **Unit tests:** 4 new tests.
  - **End to end:** 45 checks on a Laravel 12 app.
    - **In the builder:** the new palette items, adding fields for a model's columns (a foreign key as a lookup), columns from the model, and the master setting.
    - **Master-detail:** countries with their states, where the grid, navigator and bound text follow the country.
    - **The grid:** server paging, opening a record from a row, search, descending sort, and inline editing saved or refused by the rules.
    - **Detail records and images:** a new state saved with its country's key then deleted, and a picture uploaded into its column.
    - **The server's limits:** a bad sort or search, a column the grid can't change, a picture for a column that isn't an image, and a detail without its master were all refused or harmless.
  - **Earlier tests:** the 0.21.0 (51), 0.20.0 (94) and library (59) checks pass again.

## 0.21.0 - 2026-12-30

- **Object Inspector**: the builder's Part tab is now an inspector.
  - **Component list:** every part of the page by name and kind; choosing one selects it.
  - **Properties:** a grid of name and value, with a help strip for the property in focus.
  - **Events:** the part's server and browser events. Headings, paragraphs and message boxes now have an id and keep their HTML attributes, so code can reach them.
- **Server events**: **OnClick** (buttons) and **OnChange** (fields) run a PHP method of the page's controller through Ajax, without reloading the page.
  - **Making one:** double-click the event in the Events tab. The method is named after the part and the event, and its code opens in the code window.
  - **Changing the page:** the method reads the page's fields and changes the parts by name (`$page->total->value`, `->text`, `->visible`, `->enabled`, `->checked`, `->options`), shows messages, moves the focus and refreshes data sources. The helper class is `App\Support\JrBuilder\JrPage`.
  - **Your code is kept:** it's in a `@jrpilot-keep` block of the controller, which building the page again keeps. The review notes warn when an event taken away would remove code.
  - **Browser events:** **jsOnClick**, **jsOnChange** and the rest make or open JavaScript functions as before.
- **Data access**: a **Data source** (a model's records one at a time; its query is in a keep block), fields bound to it (**DataSource** and **DataField**, or the form's data source), and a **Navigator**.
  - **The navigator:** first, prior, next, last, new, save, delete and refresh, with "3 of 25".
  - **Saving:** the browser checks the fields first, then the server saves with the fields' Laravel rules, showing refused fields under them.
  - **Changes:** a changed record is marked and moving away asks first.
  - **Also:** a **Data form (bound)** palette item, and `?record=ID` opens a record. The helper class is `App\Support\JrBuilder\JrData`.
- **Where they work:** server events and data sources work on a page made with Blade and its own controller. Each call carries the CSRF token, and the review notes warn when the app has no login.
- **jrui 1.1.0**: server events, data sources, navigators, corner messages and field errors.
  - **Events while busy:** a change made while an event is running runs again with the newest values.
- **Fixed**:
  - **Shared helpers:** a second page using events or data sources was refused because the shared helper files "were not made for this page".
  - **Paragraph and message box attributes:** their HTML attributes (such as an id) were dropped.
- **Tested**:
  - **Unit tests:** 7 new tests.
  - **End to end:** 51 checks on a Laravel 12 app.
    - **In the builder:** the Inspector's component list, the Properties help strip, the Events tab, and double-clicking OnClick to make a handler and write its PHP.
    - **Code and rebuilds:** event code written through the builder into the controller, and kept after building again.
    - **The navigator:** moving through records, a refused empty name, then new, save and delete in the database.
    - **Server events:** PHP changed a field, a text, a dropdown's choices and a field's visibility, and showed a message.
    - **Security:** events and deletes without the CSRF token were refused.
  - **Earlier tests:** the 0.20.0 end-to-end test (94 checks) and the library test (59 checks) pass again.

## 0.20.0 - 2026-12-30

- **Visual Builder components**: new palette groups, drawn by the plugin's own small library (`jrui.js` and `jrui.css`, version 1.0.0). **Build page** copies the library into the app's `public/vendor/jrpilot/` when a page uses it, so there is no CDN and it works offline. It looks right with Tailwind, Bootstrap 5 (it takes the main color) or no CSS framework.
  - **Smart fields**: rating stars, slider, money, tags, masked input, searchable dropdown and multi-select, password with strength meter, image upload with drop zone, Markdown editor, signature pad.
    - **Ordinary fields underneath:** each is a field of its usual type, with **Shown as** in the Part tab. The form sends the same value, so saving, rules, columns and pages without JavaScript work as before.
    - **Their own rules:** the controller checks a masked field's pattern, and a signature must be a PNG. A signature gets a long text column.
    - **Show pages:** they draw stars, money, Markdown (any HTML typed in it is shown as text) and the signature picture.
  - **Layout**: accordion, steps (a wizard: Next checks the step's fields first, the save button shows on the last step, and the step with a server error opens), collapsible section.
  - **Data and display**:
    - **Stat card:** the count, sum, average, smallest or largest of a model's column, worked out by the controller, or a fixed text.
    - **Progress bar and image.**
    - **Data table:** search, sorting, pages and CSV in the browser. A cell that starts like a spreadsheet formula is written as text.
    - **Calendar:** a model's records by a date column, month by month, with links.
    - **File manager:** list, upload, download and delete in `storage/app/jrfiles/<folder>`, which is not public. The page's controller fixes the folders, the kinds of file and the size. Names are cleaned, scripts are renamed, and no name reaches another folder. It works on Blade pages with a controller, and the review notes warn when the app has no login.
  - **Livewire**: smart fields are wrapped in `wire:ignore`, so Livewire keeps them drawn while their error messages still update.
  - **Reading pages back**: **Open a Blade view...** and **Edit code** read the components back, and the library's own tags are not kept as code.
- **Tested**:
  - **The library:** 59 browser checks of every component, including what the form sends, keyboard use, escaped text and unsafe links.
  - **The builder and a real app:** 94 checks on a Laravel 12 app. They cover the palette and Part tab in the builder, then building a page with every component. On that page, saving went through all the smart fields to the database. The stat cards, table, calendar, accordion and steps showed the data. The file manager uploaded, downloaded, refused a script and deleted. The server refused a bad phone number, a fake signature, a name outside the folder and a delete without the CSRF token.

## 0.19.0 - 2026-12-30

- **No migrations mode (SQL scripts instead of migrations)** (Tools → Laravel Tools → No Migrations Mode). For projects whose database is changed by hand with SQL. It adds `DB_NO_MIGRATIONS=true` to the project's `.env`, after you review it.
  - **What changes:** every tool that makes a migration writes a SQL script in `database/sql/` instead, with the same name. That covers the Table Designer, CRUD, data grids, access, the audit trail, API models, the Visual Builder, form pages, add a field, error fixes and Copilot's answers. The scripts are made when you review the changes; the notes then say to run the script instead of `php artisan migrate`.
  - **How the SQL is made:** it is the exact SQL of the project's connection. The plugin reads it with Laravel's pretend mode, which runs nothing, and makes or reads no `migrations` table. Names in the migration's own `$connection` are honoured.
  - **Existence checks:** each statement that adds something checks first that it does not exist. On SQL Server that is `IF OBJECT_ID(...) IS NULL`, `IF COL_LENGTH(...) IS NULL` or a `sys.indexes` check, with one check per added column; scripts start with `SET QUOTED_IDENTIFIER ON` for sqlcmd. PostgreSQL and SQLite use `IF NOT EXISTS`. Statements a database cannot check get a `-- jrpilot:skip-if` line that the Run button honours.
  - **Destructive statements:** drops, renames, column type changes, the SQL Server statement that removes a column's default, and SQLite's table rebuilds are written as comments (`-- DESTRUCTIVE, NOT RUN`). They never run unless you uncomment them.
  - **When a migration cannot be turned into SQL:** it stays in the review unticked, with the reason.
- **Run a SQL Script on the Database...** (menu, the editor's right-click menu, and a button after applying scripts).
  - **Before it runs:** it shows the connection, driver, database and statement count, and asks.
  - **How it runs:** each script in one transaction, rolled back on the first error. MySQL's table changes cannot be rolled back, and the dialog says so.
  - **After a hand edit:** uncommented destructive statements ask a second time.
- **Protect My Database (Block Migrate and Wipe Commands)...** adds a marked block to `AppServiceProvider::boot()`. The same tool removes it.
  - **Always blocked:** `migrate:fresh`, `migrate:refresh`, `migrate:reset`, `migrate:rollback` and `db:wipe`, plus `DB::prohibitDestructiveCommands()` on Laravel 11 and later.
  - **Blocked in no migrations mode:** `migrate` and `migrate:install`.
- **Tested** against a real Laravel 12 app on SQL Server and SQLite:
  - **Existing tables are safe:** the scripts ran twice; the new tables and columns were made, while the columns the migration renamed or dropped and their data were left untouched, and no `migrations` table was made.
  - **Failures roll back:** a failing script left nothing behind.
  - **Hand runs:** the SQL Server script also ran twice with plain `sqlcmd`.
  - **The protection held:** the blocked commands stopped with the protection's message and the tables were unchanged.

## 0.18.0 - 2026-12-28

- **Dashboard Builder...** (Tools → Laravel Tools, or type `make a dashboard`). It needs no AI. The first time, it suggests widgets from the app's models; add, change, order or remove them. Each widget is one of:
  - **a number:** a count, sum, average, minimum or maximum of a model, for all time or a period (today, this week, month or year, the last 7, 30 or 90 days), with the change from the period before. It can be filtered (`status = paid`) and can link to a page.
  - **a chart:** bars, a line, a pie or a doughnut, by month, by day or by a column. A foreign key shows the related record's name, not its number.
  - **the latest records** of a model, with the columns chosen.
  - **a saved query** (Query Builder), as a table or a chart.

  The widgets are kept in `config/jrdashboard.php`, and the dialog reads them back. The page (`/dashboard`, or another URL when the app already has one) draws the charts with Chart.js. Every chart can also be shown as a table, and without Chart.js (offline) the charts are simple bars. Each widget reads through its model, so record ownership applies: each user sees the numbers of their own records. A widget can be limited to some roles. The page goes first in the menu when the app has one.
- **Query Builder...** (or type `build a query`). It needs no AI. Choose the table, the joins (or "Add the joins of the foreign keys"), the columns with sums and counts, filters with fixed values or **parameters**, the order and a limit. **Preview** runs the query on the app's database, inside a transaction that is rolled back: it shows the SQL and the first rows. It writes:
  - `app/Queries/{Name}.php` with `query($params)` (the builder, to add `->paginate()` or more) and `get($params)`. It starts from the model, so its scopes (such as record ownership) apply. A parameter left out is not applied, and LIKE's own characters are taken literally.
  - optionally a page, `/queries/{name}`, that answers JSON, or CSV with `?format=csv`. The page is for the super role (Routes & Access), and opens only on a local machine without it.
  - a feature test. The builder opens a saved query again to change it.
- **Languages (Translate the App)...** (or type `make the app multi-language`). It needs no AI.
  - **The views' texts:** the visible words of the views chosen (text, placeholder, title, alt, aria-label) are put in `{{ __('...') }}`. Expressions, directives, scripts, styles and comments are left alone.
  - **The translations:** a table with one column per language, saved in `lang/{code}.json`. "Fill the empty cells from the plugin's word list" fills the words of the plugin's own pages in Spanish, French, Portuguese and German.
  - **The switcher:** a language switcher in the menu's bar (or at the top of the layout). A middleware sets the language of every page: the one chosen, else the user's `locale` column when the users have one, else the browser's on a first visit.
  - Data grids, the dashboard, the menu, Users & roles and the Audit trail already pass their words through `__()`. A grid's buttons, its column titles and DataTables' own words ("Showing 1 to 10 of 50 rows") are translated too.
- **Files that can be made again safely:**
  - **Stamp and keep blocks:** the files the generators make again carry a stamp, a fingerprint of what the plugin wrote, and `@jrpilot-keep` blocks. Code written inside a keep block stays when the file is made again.
  - **Changes outside the keep blocks:** a file changed outside its keep blocks is kept as it is, with a note, unless you choose "Make it again even when ...".
  - **The data grid's hooks class:** each data grid gets `app/Hooks/{Model}GridHooks.php`, written once and never made again. Use it to change the rows the grid shows, the validation rules, the values about to be saved, what happens after a save, a refusal to delete (with its message) and the values of a row. Bulk delete reports the rows it refused.
  - **The App Map** lists the generated files and warns about the ones changed outside their keep blocks.

## 0.17.0 - 2026-12-28

- **App Map (Pages, Routes, Models, Views)...** (Tools → Laravel Tools, or type `show the app map`). It needs no AI. A window shows:
  - **every route**, grouped by the first part of its URL: its controller method, the views it shows, the models it uses, its middleware and, with Routes & Access, **who may open it**. Double-click a line to open its file at the method; Copy gives the whole map as Markdown.
  - **warnings:** a route that changes data (POST, PUT, PATCH, DELETE) that guests can send, a controller that is not in `app/`, a method that is not in its controller.
  - **the models:** their table, whether they are audited, kept per user or soft-deleted, and which controllers use them.
  - **the views no route, controller or view opens**, and, with the menu, the pages that are not in it and the links whose route is gone.
- **Routes & Access (Roles x Pages)...** (or type `who can open each page`). It needs no AI. Name the roles, then tick, page by page, which roles open it. A page is a group of routes (`orders.*`), one route or a URL (`/reports/*`). `guest` means not logged in, and the super role opens every page. A page without a rule follows your choice: everyone, logged-in users, or the super role only. It writes:
  - `config/jraccess.php` with the rules; the dialog reads it back, so you can change it with the plugin or by hand.
  - **the check of every web page:** a middleware the service provider adds to the web group. A page the role may not open answers 403, and a guest goes to the login page when the app has one. Login, logout, register and password pages are always open.
  - **the users' role column** (a migration), or the roles of spatie/laravel-permission or a `jrRoles()` method when the app has them.
  - **a Users & roles page** (`/access/users`, for the super role only): find users, give each one a role. It keeps at least one user with the super role.
  - `php artisan jraccess:role someone@example.com admin`, to give yourself the first role.
  - `@jrcan('orders.index') ... @endjrcan` in Blade, and a `jr-page` gate.
  - feature tests. The feature tests of grids made before get a line that lifts the page rules, so they keep testing the grid and pass.
- **Menu Editor...** (or type `edit the menu`). It needs no AI. The app's pages are listed to arrange: label, page (route name) or a URL, and a group, so links of the same group open as one menu of the bar. It writes `config/jrmenu.php` and one partial, and puts the menu at the top of the layout. It can take the place of the layout's own navigation. The menu:
  - leaves out the pages the user may not open (Routes & Access) and routes that are gone.
  - marks the open page, shows the user's name with Log out, and folds behind a menu button on a phone.
- **Audit Trail & Record Ownership...** (or type `add an audit trail`). It needs no AI. Per model, choose:
  - **Audit its changes:** every add, change, delete and restore is kept in `audit_logs`, with who did it, the old and new values (hidden fields such as passwords left out), the page and the IP address. A failed audit write is logged and never stops the save.
  - **Each user sees only their own:** a new record gets the logged-in user as its owner, and others' records are not found (lists, searches and opening one by its URL answer 404). An owner sent in a form is not taken. The super role and the "see all" roles see every record. A missing owner column gets its migration.
  - **The Audit trail page** (`/audit`): filters by record, number, change and dates, and one record's history. It opens for the super role with Routes & Access, otherwise only on a local machine.
- New migrations are named after the app's newest migration, so a change of a table never runs before the migration that creates the table.
- The model lists (data grid, table designer, audit) no longer show traits or abstract classes of `app/Models`.

## 0.16.0 - 2026-12-27

- **Table Designer (New or Change a Table: Migration, Model)...** (Tools → Laravel Tools, the editor's right-click → Laravel Tools, or type `design a new table for products`). It needs no AI.
  - **A new table:** name the model (the table name follows), then its columns, each with a type, size, decimals, nullable, default, unique, index, enum choices, and for a foreign key the table it points to and what happens on delete (cascade, restrict, set null). Add created_at / updated_at and soft delete. It writes the migration and the model, with its relations and hasMany in the parent models, plus optionally **CRUD pages** or a **data grid**.
  - **Change a table that is there:** its columns show as they are, read from the database or from the migrations (with `nullable`, `unique`, `index`, defaults, enum choices and foreign keys). Change a column, rename it by typing the new name, tick Remove, or add columns.
    - **One migration does it all, in a safe order:** foreign keys and indexes are dropped first, then renames, then changes, drops and additions, then the new indexes and foreign keys. Its `down()` undoes it, so `php artisan migrate:rollback` brings the table back.
    - **The model follows:** `$fillable` and `$casts` change with the renamed or removed columns.
    - **New columns** can also go to the forms, validation, lists and factory.
    - **Removed or renamed columns:** the review lists every place in the code that still uses them (in the files that work with this model).
    - Removing a column asks first, because its data is deleted.
- **Smarter fields in the data grids** (the add / edit window and inline edit):
  - **search selects for foreign keys:** typing searches the related table by its name column (name, title, code ...), 20 at a time, for tables of any size.
  - **linked choices:** a field whose table points to another field of the form shows only the choices of that field's value. For example, the states of the country chosen, found when `states.country_id` matches the form's `country_id`.
  - **auto-fill:** choosing a related record fills the form's fields its table also has. For example, choosing a product fills `price`.
  - **uploads:** columns named like photo, image, logo, file, attachment or document get a drop zone with a preview. Images show as thumbnails in the grid, and files as links. They are kept on the public disk under a readable name. Editing without a new file keeps the one there.
  - **shown by a condition:** "Show when" (`status=shipped`) shows a field only for those values. The server ignores the field while it is hidden.
  - **steps:** give fields a step number, and the window gets numbered steps with Next and Back. Validation errors take you back to their step.
- **A page for each record with its related records:** the grid of a model that other models point to (customers, with its orders and deliveries) gets a page for each record. The page shows the record's fields, then a grid of each related model with only that record's rows, where Add fills in the record. A related model with no grid yet gets one.
- Grids made with 0.15.0 keep working. Their shared files are updated to this version when they were not changed by hand; a changed one is kept, with a note.

## 0.15.0 - 2026-12-27

- **Data Grid for a Model (Inline Edit, Export, Import)...** (Tools → Laravel Tools, the editor's right-click → Laravel Tools, or type `make a data grid for orders`). It needs no AI. Choose a model, then for each column whether it **shows**, is **searched**, **sorted**, **edited in the grid**, is **in the add / edit window** or has a **total** in the footer, and its **format**. The columns come from the database when its structure is read, else from the migrations: types, sizes, `nullable`, `unique`, defaults, enum choices and foreign keys. The page it makes has:
  - **a server-side DataTables grid:** paging, the search box, column filters, sorting, and footer totals over all the filtered rows (not only the page). Values are formatted: money, numbers, dates, Yes/No badges, enum badges, and foreign keys by the related record's name.
  - **add / edit / view in a window:** a field for each column (number, date, check box, select of the related records, enum choices), with Laravel's validation errors at the fields.
  - **inline edit:** double-click a cell, type, then Enter (Esc cancels). Only the columns you allow can change, each one with its own validation rule.
  - **delete** with "Are you sure?", and **bulk delete** with check boxes.
  - **export** of the rows the search, filters and sorting left: **Excel** (a real .xlsx, made with PHP's zip extension, no package needed), **CSV** (UTF-8 with BOM, so Excel opens it right), **PDF** (with barryvdh/laravel-dompdf, or the print page the browser saves as PDF) and **print**.
  - **import** from **CSV** (comma, semicolon or tab), **Excel .xlsx** or **JSON**: the file's headings are matched to the columns by name, and you can change any match. Choose to add new rows, update the rows found by a key column, or both. Every row is checked with the grid's rules: the import reports each bad line and its problem, and **all or nothing** saves no row when one has an error. Excel dates, yes/no/sí and decimal commas are read right.
- **What it writes:**
  - per grid: a controller (the columns are described once, in `$columns`), a view in the project's layout and CSS, one route block in `routes/web.php` (marked `@jrpilot-grid`, replaced when the grid is made again) and feature tests.
  - shared by every grid, written once and never overwritten: `app/Support/JrGrid` (the query, the Excel writer, the file reader, the importer), `public/vendor/jrgrid` (script and styles) and the print view. jQuery and DataTables are loaded from the CDN only when the page does not have them already.

## 0.14.0 - 2026-12-27

- **Quick Connect to an API (Call It, Then Make the Code)...** (Tools → Laravel Tools, the editor's right-click → Laravel Tools, a **Quick connect** button in the Connect to an API wizard, or type `quick connect to the api`). One screen, no AI:
  - **Call the API:** the method and the whole URL, as it is in the API's documentation (`https://api.example.com/v1/invoices?status=open`). Its base URL, path and query are found by themselves, and numbers or ids in the path become parameters (`/invoices/42` → `/invoices/{id}`). Then the sign-in (none, Bearer token, user and password, an API key in a header or the query, OAuth2 client credentials), headers, query parameters, a JSON body for POST, PUT and PATCH, certificates that are not public, a proxy and the timeout. An `Authorization` or API key header typed in the headers becomes the sign-in, so its secret goes to `.env` and never into the code.
  - **Connect:** calls the API now and shows its answer: the status, the time, the size, the answer's headers (cookies and tokens masked), the JSON, the fields it found with their types, and where the records are. You can also paste a sample answer when the API cannot be reached from the IDE.
  - **Make the code from the answer:**
    - the API client and its typed data classes (as Connect to an API makes them), with the settings in `config/services.php`, `.env` and `.env.example`;
    - **a function in a new controller or in an existing one**, chosen from a list. An existing controller keeps all its code: the function is added before the class's end, missing `use` lines are added, and a short name that would clash is written in full. The function calls the API with the route's parameters, the query and (POST, PUT, PATCH) the validated request, and answers the API's JSON. An API error comes back as JSON with the API's status and message;
    - **its route** in `routes/web.php` or `routes/api.php` (or none), with the URL and middleware you choose;
    - optionally a **new model** made from the answer: a migration with a column of the right type for each field (whole number, decimal, true/false, date, date-time, text), JSON columns for objects and lists, the API's `id` kept as `api_id` with a unique index, and the model with its `$fillable` and casts. Or link an **existing model** (fields matched to its columns by name). Either way a second function and route save the answer as rows, and saving again updates them instead of adding them twice;
    - feature tests with `Http::fake`.
  - **Only the answer's shape is kept:** the sample saved in `.jrpilot/api/` and used by the tests has every field, type, date format and null of the real answer, but harmless values (`user@example.com`, `123`, `2026-01-31`). Tick **Keep the real values** to keep them.
  - **Open in the full wizard** takes everything to the Connect to an API wizard, secrets included, to add more endpoints or pages.
  - Each function carries `@jrpilot-api Name.endpoint` in its doc comment, and each route line ends with the same mark. Making it again replaces only that function and that route line; a function of the same name that JR Pilot did not make is never replaced.
- **Grid buttons from the Visual Builder:** a part that holds a DataTables grid (an imported table, a Blade code part with a grid, or an @include) has **Add an action button to this grid...** in its Part tab, and the page has **Add an action button to a grid of this page...** when nothing is selected. NetBeans comes to the front with the **Add an Action Button to a Data Grid** dialog for that page and that grid; the changes show for review as usual. A part inside an open @include uses the include's file.
- **API Functions (List, Edit, Call)...** (Tools → Laravel Tools, or type `show the api functions`): a window, beside the editor, with every function of `app/` that calls an API: the ones JR Pilot made, the methods of the API clients, code that uses those clients, and hand-written calls with the Http facade, Guzzle, cURL or `file_get_contents`. For each one: its kind, what it calls (`GET https://crm.test/api/contacts`, with URLs put together from strings and constants), the routes that reach it, and its file and line. Filter by any text.
  - **Edit code...** (or double-click) opens the function in the **API code editor**: the IDE's PHP editor with colors, only that function. **Check (php -l)** finds syntax errors with the function's own line numbers. **Update code** puts it back into the file; nothing else in the file changes, the file's line endings are kept, an open editor tab is updated, and the change has Undo in the Laravel Tools window. It refuses to write when the function was changed in the file meanwhile, when the text is not one complete function, or when a new name is taken.
  - **Call the API** runs a function JR Pilot made against the API now, with the sign-in from `.env`, and shows the answer.
  - **Add an API function...** opens Quick connect.

## 0.13.0 - 2026-12-27

- **Connect to an API (Client, Pages, Models)...** (Tools → Laravel Tools, the editor's right-click → Laravel Tools, or type `connect to an external api`): a wizard writes all the code a Laravel application needs to call an API, whether it is on your network or on the internet. It needs no AI.
  - **1. The API:** its name, base URL, whether it is on your network or on the internet, certificates that are not public (self-signed or a company CA), a proxy, the timeout and the retries. Sign-in can be none, a Bearer token, user and password (Basic), an API key in a header or in the query, or OAuth2 client credentials. **Import a cURL command** fills all of this in from an API's documentation, Postman or a browser.
  - **2. Endpoints:** one or many, each with its method, path (`/invoices/{id}`), sample query, and sample JSON of the request and of the answer. It finds where the records are in the answer (`data`, `items` ...). **Try it** calls the API from the IDE, and its real answer becomes the sample.
  - **3. Models:** link one or more models to an endpoint, to **send a record** of the model or to **save what the endpoint gives** into it. API fields and model columns are matched by name (`customer.name` → `customer_name`, `id` → `external_id`), and you can change any match. A key (API field = column) updates the rows that are already there instead of adding them again.
  - **4. What it writes:**
    - **settings:** `config/services.php`, plus `.env` and `.env.example` (secrets only in `.env`)
    - **a client class** with one method per endpoint. It uses Laravel's Http client with the base URL, the sign-in, the timeout, retries only when the API can't be reached, certificate and proxy settings, logging, and its own exception that carries the status and the API's message.
    - **typed data classes** made from the samples, with nested objects and lists of objects, plus `fromModel()` and `toModelAttributes()` for the linked models
    - **saving into models:** a class that saves results with `updateOrCreate` in a transaction, and an artisan command for each link (by hand or on a schedule)
    - **pages:** a controller, form requests with rules from the samples, routes, and Blade forms in the project's layout and CSS. GET pages have a form for their parameters, and show the answer as a table or as the record's fields with **Save to ...** buttons. Pages that send data have fields from the request sample (objects as fieldsets, lists as rows with **Add a row**), with the API's errors at the fields. A route sends one record of a model, for a button of a list or grid.
    - **feature tests** with `Http::fake` (PHPUnit or Pest), so the real API is never called
  - The API's description is kept in `.jrpilot/api/NAME.json` without secrets. Open it again in the wizard to add or change endpoints: the code is made again and only what changed shows in the review. Each file keeps its line endings.
- **Restart message after an update:** when NetBeans installs an update while it is running, it can keep part of the old version loaded, and a tool used to stop with no message. Now a message box and a note in the window say to close NetBeans and open it again to finish the update.

## 0.12.0 - 2026-12-27

Three new RAD tools in **Tools → Laravel Tools** (also right-click in the editor → **Laravel Tools**, and Tools → Copilot App). They need no AI and work with Copilot on or off.

- **Trace This Button, Link or Form (Page to Controller)**: put the cursor on a button, link, input or form, in a Blade view or in the HTML a controller builds (a DataTables action column, for example). The trace shows the whole path, and each step opens its file at the right line:
  - the element, and the JavaScript that listens to it. It looks in the page, the views that include it, the scripts they load, and any view or script that names its id or class. It finds inline handlers, jQuery, delegated listeners, Alpine and Livewire.
  - each request that code sends: `$.ajax`, `$.get`/`$.post`, `fetch`, `axios`, a change of location, a form's action, or a helper function the URL is given to. URLs built from `{{ url() }}`, `{{ route() }}`, variables and `+` are put together.
  - the route each URL reaches, with its name and middleware, read from every route file. That includes groups, prefixes, resources and route files loaded inside a group.
  - the controller method: what it reads from the request, its role and permission checks, the tables it reads, writes or deletes on each connection (also in the methods it calls), the views it renders and what it answers.
  - **gaps** are marked: no JavaScript for the element, a URL that reaches no route (with the closest routes), a verb that no route takes (Laravel answers 405), or a controller or method that does not exist.
- **Add an Action Button to a Data Grid...**: open a page with a DataTables grid, or its controller. In one step it adds a new button with everything it needs, in the style of the code that is there:
  - the button in the grid's action column, copied from a button that is there (its classes, tooltip, icon and the value it carries, such as `data-id`). It does not copy what that button does, such as opening its modal. Buttons built in a loop, or in `if`/`else` blocks, work too.
  - its click handler, next to the handler of the button it copies, written the same way (delegation, quotes, indentation, how it reads the value, SweetAlert/Swal/toastr/alert, CSRF, how the grid is refreshed).
  - the route, next to the grid's data route and in the same style (URL, action syntax, naming).
  - the controller method, after the grid's data method. It can **set a column to a value**, **delete the record**, or find the record and leave what it does to you. Its JSON answers use the controller's own form.
  - two other kinds: **download a file** named by a column (`Storage::download`), or **open an existing page** (no route or method needed).
  - **Only for the roles:** the role check is added to both the button and the method, in the way the controller already checks roles.
  - every name is suggested and can be changed. All changes go through the review, and Undo takes them back.
- **Check Queries Against the Database...**: the tables and columns the PHP code uses (this file, all controllers, or the whole `app/` folder), checked against the real structure of the database of the connection each query runs on. That includes `DB::connection()` and a model's `$connection`.
  - It reads the query builder, Eloquent model calls and raw SQL (`DB::select`, `DB::update`, `DB::statement`, joins and aliases).
  - It reports tables and columns that do not exist, with the closest real names. Names built at run time are counted, not guessed.
  - It lists the **values the code writes and looks for** in each column (a status column's values and where each is set), and warns about values that differ only in case or look like a misspelling of a value the code writes.
- The database structure reader now also reads **views** and their columns.
- Typed requests open the tools: `trace this button`, `add an action button to the grid`, `check the queries against the database` (and the same in Spanish).

## 0.11.0 - 2026-12-24

- **Style expert** (Tools → Laravel Tools → **Style a Page, Form or Module...**): a new Laravel expert that gives a page, form, modal or whole module one modern, consistent look.
  - Open any Blade file of it. It finds the module's pages (index, create, edit, show) and every file they include, 4 levels deep: tabs, `_form`, modals and partials. Files other pages also include are not changed.
  - **A six-step wizard:** what to style; a look to start from (10 looks, 2 of them dark) or your own words, read by rules (Copilot only on request, when it is on); colors; font and size; shape (corners, spacing, shadows, inputs, buttons, tables, tabs, modals); a final check. A drawing shows the theme as you choose, and **Preview in the browser** shows it on a full sample page.
  - **One stylesheet,** `public/css/jrtheme-NAME.css`, scoped to the class `jrt-NAME`, so the rest of the app keeps its look. The same font, colors, corners and spacing reach every input, button, table (DataTables and Laravel pagination too), tab, modal, alert and badge. It works with Bootstrap 5, Tailwind or plain CSS.
  - **Readable text:** button, link and text colors keep a contrast of at least 4.5:1 whatever colors you pick.
  - **Blade files** get whole lines between marked comments: a wrapper around each page's content, the stylesheet link (`@push` to the layout's styles stack, or `@once`), and the theme's class on each modal. Modals shown outside the page get their own wrapper.
  - Every change goes through the review, and Undo takes it back. Running the wizard again reopens your settings and replaces the theme. **Remove the theme** gives the files back as they were.
  - Typing a request such as `style this module with a modern blue look` opens the wizard with those words.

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
