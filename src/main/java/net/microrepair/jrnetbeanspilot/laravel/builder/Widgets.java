// JR NetBeans Pilot (jrnetbeanspilot)
// Copyright 2026 Jose Rodriguez Arroyo
// Developer: Jose Rodriguez Arroyo - https://microrepair.net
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
package net.microrepair.jrnetbeanspilot.laravel.builder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.microrepair.jrnetbeanspilot.laravel.Json;
import net.microrepair.jrnetbeanspilot.laravel.expert.Inflector;

/**
 * 0.24.0-0.26.0: the jrui widgets described once. Each widget is a part of the design whose properties are listed here;
 * from this list the builder makes its palette item and its Properties, Design checks the values, BladeWriter writes
 * {@code <div data-jrui="type" data-jrui-prop="...">} with its rows in a JSON script, and BladeImporter reads it back.
 * A widget's rows are typed in the builder (one a line) or come from a model (the page's controller reads them; a widget
 * that changes records saves through its own route, only in the columns it shows).
 */
final class Widgets {

    /** One property of a widget. Kinds: text, num, bool, choice, lines, model, column, columns, route. */
    static final class Prop {
        final String key;
        final String kind;
        final String title;
        final Object def;
        final List<String[]> choices;
        final String note;
        int min = 0;
        int max = 100000;
        /** Only shown (and kept) when the rows come from a model, or only when they are typed. */
        String when = "";

        Prop(String key, String kind, String title, Object def, List<String[]> choices, String note) {
            this.key = key;
            this.kind = kind;
            this.title = title;
            this.def = def;
            this.choices = choices;
            this.note = note;
        }

        Prop range(int lo, int hi) {
            min = lo;
            max = hi;
            return this;
        }

        Prop model() {
            when = "model";
            return this;
        }

        Prop typed() {
            when = "fixed";
            return this;
        }
    }

    /** A widget: its part type, palette group, name, icon and properties. */
    static final class Spec {
        final String type;
        final String group;
        final String title;
        final String icon;
        /** Holds other parts (each child is a pane, a view or the popup's content). */
        boolean container;
        /** Its rows: typed lines only, or typed lines or a model. */
        boolean rows;
        boolean model;
        /** With a model it can change records (through its own route): which props name the columns it changes. */
        boolean edit;
        String linesTitle = "Rows (one a line)";
        String linesNote = "";
        String help = "";
        String release;
        final List<Prop> props = new ArrayList<>();
        /** The part a new palette item makes (with sample rows). */
        final Map<String, Object> make = new LinkedHashMap<>();

        Spec(String type, String group, String title, String icon, String release) {
            this.type = type;
            this.group = group;
            this.title = title;
            this.icon = icon;
            this.release = release;
        }

        Prop prop(String key) {
            for (Prop p : props) {
                if (p.key.equals(key)) {
                    return p;
                }
            }
            return null;
        }
    }

    static final Map<String, Spec> ALL;
    /** Widget types that hold parts. */
    static final Set<String> CONTAINERS;

    private Widgets() {
    }

    // ---------------------------------------------------------------- the list

    private static List<String[]> ch(String... pairs) {
        List<String[]> out = new ArrayList<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            out.add(new String[] {pairs[i], pairs[i + 1]});
        }
        return out;
    }

    private static Prop text(String key, String title, String def) {
        return new Prop(key, "text", title, def, null, "");
    }

    private static Prop text(String key, String title, String def, String note) {
        return new Prop(key, "text", title, def, null, note);
    }

    private static Prop num(String key, String title, int def, int lo, int hi) {
        return new Prop(key, "num", title, def, null, "").range(lo, hi);
    }

    private static Prop bool(String key, String title, boolean def) {
        return new Prop(key, "bool", title, def, null, "");
    }

    private static Prop bool(String key, String title, boolean def, String note) {
        return new Prop(key, "bool", title, def, null, note);
    }

    private static Prop choice(String key, String title, List<String[]> choices) {
        return new Prop(key, "choice", title, choices.get(0)[0], choices, "");
    }

    private static Prop column(String key, String title, String def) {
        return new Prop(key, "column", title, def, null, "").model();
    }

    private static Prop column(String key, String title, String def, String note) {
        return new Prop(key, "column", title, def, null, note).model();
    }

    private static Prop columns(String key, String title, String def, String note) {
        return new Prop(key, "columns", title, def, null, note).model();
    }

    private static Prop route(String key, String title, String note) {
        return new Prop(key, "route", title, "", null, note);
    }

    private static Spec add(Map<String, Spec> m, Spec s, Prop... props) {
        if (s.rows) {
            s.props.add(choice("data", "Rows", s.model ? ch("fixed", "Typed here", "model", "From a model (the controller reads them)")
                    : ch("fixed", "Typed here")));
            if (s.model) {
                s.props.add(new Prop("model", "model", "Model", "", null, "").model());
            }
        }
        Collections.addAll(s.props, props);
        if (s.rows && s.model) {
            s.props.add(column("order", "Order by (column)", "", "Empty: the key (id)."));
            s.props.add(num("limit", "Most records", 500, 1, 5000).model());
        }
        if (s.edit) {
            s.props.add(bool("edit", "Changes are saved", false, "With a model: the changes go to the database through the "
                    + "page's route (only the columns above). Typed rows change only in the page.").model());
        }
        m.put(s.type, s);
        return s;
    }

    static {
        Map<String, Spec> m = new LinkedHashMap<>();
        // ------------------------------------------------ 0.24.0 data management
        Spec tl = new Spec("treelist", "manage", "Tree list", "\u229f\u2261", "0.24.0");
        tl.rows = true;
        tl.model = true;
        tl.edit = true;
        tl.linesTitle = "Rows (two spaces in front = a child of the row above; columns split by |)";
        add(m, tl, text("title", "Title", ""), text("labels", "Column titles (split by commas)", "Name, Size"),
                column("parent", "Parent column", "parent_id", "The column with the key of the row's parent (empty = top)."),
                columns("columns", "Columns shown (split by commas)", "name", "The first one holds the tree."),
                bool("search", "Search box", true), bool("expand", "Opens all the rows", false),
                num("height", "Height (px, 0 = as it needs)", 0, 0, 2000));
        tl.make.putAll(Json.obj("lines", "Documents | 3 files\n  Reports | 2 files\n    Sales 2026.pdf | 1.2 MB\n    Costs.xlsx | 80 KB\n"
                + "  Notes.txt | 4 KB\nPictures | 2 files\n  Beach.jpg | 2.4 MB\n  Team.png | 950 KB"));
        Spec cv = new Spec("cardview", "manage", "Card view", "\u25a4\u25a4", "0.24.0");
        cv.rows = true;
        cv.model = true;
        cv.linesTitle = "Cards (one a line: title | subtitle | picture address | more text)";
        add(m, cv, text("title", "Title", ""), column("ctitle", "Title column", "name"), column("csub", "Subtitle column", ""),
                column("cimage", "Picture column", "", "A picture's path (public disk) or address."),
                columns("columns", "More columns shown", "", "Each shows as \"Label: value\" on the card."),
                bool("search", "Search box", true), bool("sort", "Sort list", true), num("page", "Cards a page", 12, 1, 200),
                route("link", "Clicking opens (route name)", "Gets the record, for example customers.show. Empty: no link.")
                        .model());
        cv.make.putAll(Json.obj("lines", "Ana Rivera | Sales | | San Juan\nBen Ortiz | Support | | Ponce\nCarla Diaz | Finance | | "
                + "Caguas\nDavid Cruz | Sales | | Bayamon"));
        Spec pv = new Spec("pivot", "manage", "Pivot grid", "\u25a6\u03a3", "0.24.0");
        pv.rows = true;
        pv.model = true;
        pv.linesTitle = "Records (comma separated; the first line has the column names)";
        add(m, pv, text("title", "Title", ""), text("rows_by", "Rows by (column)", "region"), text("cols_by", "Columns by (column)",
                "product"), text("value", "Value (column)", "amount"), choice("measure", "Measure", ch("sum", "Sum", "count",
                "How many", "avg", "Average", "min", "Smallest", "max", "Largest")), bool("chooser", "Field chooser (the user "
                + "moves the fields)", true), columns("columns", "Fields read (split by commas)", "", "Empty: the three above. "
                + "Add more for the field chooser."), bool("totals", "Totals", true));
        pv.make.putAll(Json.obj("lines", "region,product,quarter,amount\nNorth,Coffee,Q1,120\nNorth,Tea,Q1,80\nSouth,Coffee,Q1,95\n"
                + "South,Tea,Q2,60\nNorth,Coffee,Q2,140\nEast,Tea,Q2,75\nEast,Coffee,Q1,50\nSouth,Coffee,Q2,110"));
        // ------------------------------------------------ 0.25.0 scheduling and chat
        Spec sc = new Spec("scheduler", "schedule", "Scheduler", "\u25a6\u23f0", "0.25.0");
        sc.rows = true;
        sc.model = true;
        sc.edit = true;
        sc.linesTitle = "Appointments (one a line: start | end | title); a date, or +days from today: +1 09:00";
        add(m, sc, text("title", "Title", ""), column("ctitle", "Title column", "title"), column("start", "Start column",
                "starts_at"), column("end", "End column", "ends_at"), column("color", "Color column (optional)", ""),
                choice("view", "Shows first", ch("week", "Week", "day", "Day", "month", "Month", "agenda", "Agenda")),
                num("from_hour", "Day starts at (hour)", 7, 0, 23), num("to_hour", "Day ends at (hour)", 20, 1, 24),
                num("height", "Height (px)", 520, 200, 2000));
        sc.make.putAll(Json.obj("lines", "+0 09:00 | +0 10:00 | Team meeting\n+0 13:30 | +0 15:00 | Customer visit\n"
                + "+1 11:00 | +1 12:00 | Review\n+2 08:30 | +2 09:30 | Planning\n+3 16:00 | +3 17:30 | Training"));
        Spec gt = new Spec("gantt", "schedule", "Gantt chart", "\u2263\u25ac", "0.25.0");
        gt.rows = true;
        gt.model = true;
        gt.edit = true;
        gt.linesTitle = "Tasks (one a line: task | start | end | % done); two spaces in front = a task of the one above";
        add(m, gt, text("title", "Title", ""), column("ctitle", "Task column", "name"), column("start", "Start column",
                "starts_on"), column("end", "End column", "ends_on"), column("progress", "% done column (optional)", ""),
                column("parent", "Parent column (optional)", ""), choice("scale", "Scale", ch("day", "Days", "week", "Weeks",
                "month", "Months")));
        gt.make.putAll(Json.obj("lines", "Website | +0 | +20 | 40\n  Design | +0 | +5 | 100\n  Build | +5 | +15 | 30\n  Test | "
                + "+14 | +20 | 0\nLaunch | +20 | +21 | 0"));
        Spec chat = new Spec("chat", "schedule", "Chat", "\ud83d\udcac", "0.25.0");
        chat.rows = true;
        chat.model = true;
        chat.linesTitle = "Messages (one a line: who: text); the user's own are \"me: text\"";
        add(m, chat, text("title", "Title", "Chat"), column("text", "Text column", "body"), column("author", "Author column",
                "author", "Gets the user's name (or Guest) when a message is sent."), column("user", "User column (optional)",
                "", "Gets the user's id, for example user_id."), num("poll", "Asks for new messages every (seconds)", 5, 2,
                600).model(), num("height", "Height (px)", 380, 160, 2000));
        chat.make.putAll(Json.obj("lines", "Ana: Good morning! Is the report ready?\nme: Almost, I send it at noon.\nAna: Great, "
                + "thanks."));
        // ------------------------------------------------ 0.26.0 buttons
        Spec bg = new Spec("buttongroup", "buttons", "Button group", "\u25ad\u25ad", "0.26.0");
        bg.linesTitle = "Buttons (one a line: label = link); a link is an address, #id, or route:name";
        add(m, bg, choice("mode", "Works as", ch("links", "Links", "choice", "A choice (sends a value with the form)")),
                text("name", "Field name (a choice)", "", "The value sent is the label (or what is after =)."),
                choice("look", "Look", ch("outline", "Outline", "solid", "Solid")));
        bg.make.putAll(Json.obj("lines", "Day\nWeek\nMonth", "mode", "choice", "name", "period"));
        Spec db = new Spec("dropbutton", "buttons", "Drop-down button", "\u25ad\u25be", "0.26.0");
        db.linesTitle = "Items (one a line: label = link); a line with - is a separator";
        add(m, db, text("text", "Button text", "Actions"), choice("look", "Look", ch("solid", "Solid", "outline", "Outline")));
        db.make.putAll(Json.obj("lines", "Edit = #\nCopy = #\n-\nDelete = #"));
        Spec fab = new Spec("fab", "buttons", "Floating button", "\u2295", "0.26.0");
        fab.linesTitle = "Actions shown when it opens (one a line: label = link); empty: the button is the link";
        add(m, fab, text("icon", "Icon", "+"), text("text", "Tip", "New"), text("href", "Link (no actions)", ""),
                choice("place", "Corner", ch("br", "Bottom right", "bl", "Bottom left", "tr", "Top right", "tl", "Top left")));
        fab.make.putAll(Json.obj("lines", "New customer = #\nNew order = #"));
        Spec li = new Spec("loading", "buttons", "Load indicator", "\u25cc", "0.26.0");
        add(m, li, text("text", "Text", "Loading..."), choice("look", "Look", ch("spinner", "Spinner", "dots", "Dots", "bar",
                "Bar")), choice("size", "Size", ch("medium", "Medium", "small", "Small", "large", "Large")),
                bool("busy", "Only while the page works (server events, grids, saving)", false));
        Spec lp = new Spec("loadpanel", "buttons", "Load panel", "\u25a3\u25cc", "0.26.0");
        add(m, lp, text("text", "Text", "Please wait..."), bool("submit", "Also while a form is sent", true));
        // ------------------------------------------------ 0.26.0 popups
        Spec pp = new Spec("popup", "popups", "Popup", "\u25a2\u2197", "0.26.0");
        pp.container = true;
        pp.help = "Drop parts inside: they show in the popup.";
        add(m, pp, text("trigger", "Button that opens it", "Open"), text("title", "Title", "Details"),
                num("width", "Width (px)", 520, 200, 1600), bool("open", "Open when the page loads", false),
                bool("closeout", "A click outside closes it", true));
        Spec po = new Spec("popover", "popups", "Popover", "\u25a2\u25b4", "0.26.0");
        po.container = true;
        po.help = "Drop parts inside: they show next to the button.";
        add(m, po, text("trigger", "Button", "More"), choice("place", "Shows", ch("bottom", "Below", "top", "Above", "right",
                "To the right", "left", "To the left")), num("width", "Width (px)", 280, 120, 900));
        Spec tt = new Spec("tooltip", "popups", "Tooltip", "\u24d8", "0.26.0");
        add(m, tt, text("text", "Text", "What is this?"), text("tip", "Tip", "A short help text."), choice("place", "Tip shows",
                ch("top", "Above", "bottom", "Below", "right", "To the right", "left", "To the left")), bool("icon", "An "
                + "\u24d8 after the text", true));
        Spec as = new Spec("actionsheet", "popups", "Action sheet", "\u2630\u2191", "0.26.0");
        as.linesTitle = "Actions (one a line: label = link)";
        add(m, as, text("trigger", "Button", "Share"), text("title", "Title", "Choose"), bool("cancel", "A Cancel button", true));
        as.make.putAll(Json.obj("lines", "Email = mailto:\nCopy link = #\nPrint = javascript:print()"));
        Spec cm = new Spec("contextmenu", "popups", "Context menu", "\u2630\u21b3", "0.26.0");
        cm.linesTitle = "Items (one a line: label = link); - is a separator";
        add(m, cm, choice("target", "Right-click on", ch("prev", "The part above it", "page", "The whole page", "selector",
                "Parts that match a CSS selector")), text("selector", "CSS selector", "", "For example .card or #orders."));
        cm.make.putAll(Json.obj("lines", "Open = #\nRename = #\n-\nDelete = #"));
        Spec vs = new Spec("validation", "popups", "Validation summary", "\u26a0\u2261", "0.26.0");
        add(m, vs, text("title", "Title", "Please check these fields:"), bool("client", "Also before sending (the browser's "
                + "checks)", true));
        // ------------------------------------------------ 0.26.0 navigation
        Spec mn = new Spec("menu", "nav", "Menu", "\u2261\u25be", "0.26.0");
        mn.linesTitle = "Items (one a line: label = link); two spaces in front = an item of the one above";
        add(m, mn, choice("orient", "Shows", ch("horizontal", "In a row", "vertical", "In a column")));
        mn.make.putAll(Json.obj("lines", "Home = /\nSales\n  Orders = #\n  Customers = #\nReports = #"));
        Spec tb = new Spec("toolbar", "nav", "Toolbar", "\u25ad\u2261", "0.26.0");
        tb.linesTitle = "Buttons (one a line: label = link); | is a separator, >> puts the next ones on the right";
        add(m, tb, text("title", "Title", ""));
        tb.make.putAll(Json.obj("lines", "\u2190 Back = javascript:history.back()\n|\nNew = #\nSave = #\n>>\nHelp = #"));
        Spec dr = new Spec("drawer", "nav", "Drawer", "\u25e7", "0.26.0");
        dr.container = true;
        dr.help = "Drop parts inside: they show in the panel that slides in.";
        add(m, dr, text("trigger", "Button that opens it", "\u2630 Menu"), text("title", "Title", "Menu"),
                choice("side", "Side", ch("left", "Left", "right", "Right")), num("width", "Width (px)", 300, 160, 900));
        Spec mv = new Spec("multiview", "nav", "Multi view", "\u25a3\u25a3", "0.26.0");
        mv.container = true;
        mv.help = "Each part inside is a view (put several parts in a section).";
        add(m, mv, choice("nav", "Moves with", ch("dots", "Dots", "tabs", "Tabs (the sections' titles)", "arrows", "Arrows")),
                bool("loop", "After the last, the first", false), num("height", "Height (px, 0 = as it needs)", 0, 0, 2000));
        Spec ls = new Spec("list", "nav", "List", "\u2630", "0.26.0");
        ls.rows = true;
        ls.model = true;
        ls.edit = true;
        ls.linesTitle = "Items (one a line: title | subtitle | link)";
        add(m, ls, text("title", "Title", ""), column("ctitle", "Title column", "name"), column("csub", "Subtitle column", ""),
                bool("search", "Search box", true), bool("sortable", "Drag to change the order", false),
                column("position", "Order column (saved after a drag)", "", "A number column, for example position."),
                route("link", "Clicking opens (route name)", "Gets the record. Empty: no link.").model(),
                num("height", "Height (px, 0 = as it needs)", 0, 0, 2000));
        ls.make.putAll(Json.obj("lines", "Inbox | 12 new | #\nSent | | #\nDrafts | 2 | #\nTrash | | #"));
        Spec tv = new Spec("treeview", "nav", "Tree view", "\u229e", "0.26.0");
        tv.rows = true;
        tv.model = true;
        tv.linesTitle = "Items (one a line: label = link); two spaces in front = an item of the one above";
        add(m, tv, text("title", "Title", ""), column("ctitle", "Label column", "name"), column("parent", "Parent column",
                "parent_id"), bool("checks", "Check boxes", false), text("name", "Field name (the checked items)", "",
                "In a form: the checked items' keys (or labels) are sent."), bool("search", "Search box", false),
                route("link", "Clicking opens (route name)", "Empty: no link.").model());
        tv.make.putAll(Json.obj("lines", "Company\n  Sales\n    North\n    South\n  Support\nPartners"));
        Spec ti = new Spec("tileview", "nav", "Tile view", "\u25a6\u25a6", "0.26.0");
        ti.rows = true;
        ti.model = true;
        ti.linesTitle = "Tiles (one a line: title | picture address | link)";
        add(m, ti, column("ctitle", "Title column", "name"), column("cimage", "Picture column", "photo"),
                route("link", "Clicking opens (route name)", "Empty: no link.").model(), num("size", "Tile size (px)", 160, 60,
                600));
        ti.make.putAll(Json.obj("lines", "Coffee | | #\nTea | | #\nJuice | | #\nWater | | #"));
        Spec ga = new Spec("gallery", "nav", "Gallery", "\u25a3\u2194", "0.26.0");
        ga.rows = true;
        ga.model = true;
        ga.linesTitle = "Pictures (one a line: picture address | caption)";
        add(m, ga, column("cimage", "Picture column", "photo"), column("ctitle", "Caption column", ""),
                num("height", "Height (px)", 320, 80, 1600), num("auto", "Moves every (seconds, 0 = by hand)", 0, 0, 120));
        ga.make.putAll(Json.obj("lines", " | First picture\n | Second picture\n | Third picture"));
        // ------------------------------------------------ 0.26.0 layout
        Spec sp = new Spec("splitter", "layout2", "Splitter", "\u25eb", "0.26.0");
        sp.container = true;
        sp.help = "Each part inside is a pane (drag the bar between them).";
        add(m, sp, choice("orient", "Panes", ch("horizontal", "Side by side", "vertical", "One above the other")),
                text("sizes", "Sizes (% split by commas)", "50,50"), num("height", "Height (px)", 320, 80, 2000));
        Spec sv = new Spec("scrollview", "layout2", "Scroll view", "\u21f3", "0.26.0");
        sv.container = true;
        sv.help = "The parts inside scroll in a box of this height.";
        add(m, sv, num("height", "Height (px)", 240, 40, 3000), bool("shadow", "Shadows at the edges", true));
        Spec rz = new Spec("resizable", "layout2", "Resizable box", "\u2921", "0.26.0");
        rz.container = true;
        rz.help = "The user drags its corner to change its size.";
        add(m, rz, num("width", "Width (px, 0 = full)", 0, 0, 3000), num("height", "Height (px)", 200, 40, 3000),
                choice("handles", "Changes", ch("both", "Width and height", "vertical", "Height", "horizontal", "Width")));
        // ------------------------------------------------ 0.29.0 maps
        Spec mp = new Spec("map", "maps", "Map", "\ud83d\uddfa", "0.29.0");
        mp.rows = true;
        mp.model = true;
        mp.edit = true;
        mp.linesTitle = "Places (one a line: latitude, longitude | title | more text | link | color)";
        mp.help = "Map tiles from OpenStreetMap (free for light use; a busy site uses its own tile server: choose Other tiles).";
        add(m, mp, text("title", "Title", ""), column("lat", "Latitude column", "latitude"), column("lng", "Longitude column",
                "longitude"), column("ctitle", "Title column", "name"), column("csub", "More text column (optional)", ""),
                column("color", "Color column (optional)", "", "A color such as #e11d48 or red; empty: the theme's color."),
                route("link", "The popup opens (route name)", "Gets the record, for example stores.show. Empty: no link.").model(),
                text("center", "Center (latitude, longitude)", "", "For example 18.4655, -66.1057. Used when there are no places "
                        + "or Fit is off."), num("zoom", "Zoom (1 = the world, 18 = a street)", 12, 1, 19),
                bool("fit", "Shows all the places when it opens", true), num("height", "Height (px)", 420, 160, 2000),
                bool("cluster", "Groups places close together (a circle with how many)", true),
                bool("line", "A line through the places, in their order (a route)", false),
                bool("list", "A list of the places beside the map", false), bool("search", "Search box", false),
                bool("wheel", "The mouse wheel zooms", true), choice("tiles", "Map tiles", ch("osm", "OpenStreetMap", "topo",
                "OpenTopoMap (hills and heights)", "custom", "Other tiles (an address)")),
                text("tile_url", "Tiles address (Other tiles)", "", "With {z}, {x} and {y}, for example "
                        + "https://tiles.example.com/{z}/{x}/{y}.png"), text("attribution", "Credit shown (Other tiles)", "",
                        "The map data's credit the tile provider asks for."));
        mp.make.putAll(Json.obj("lines", "18.4655, -66.1057 | Old San Juan | The old city and its forts\n18.2011, -67.1397 | "
                + "Mayaguez | West coast\n18.0111, -66.6141 | Ponce | South coast\n18.3358, -65.6536 | El Yunque | Rain forest",
                "list", true));
        ALL = Collections.unmodifiableMap(m);
        Set<String> c = new LinkedHashSet<>();
        m.values().stream().filter(s -> s.container).forEach(s -> c.add(s.type));
        CONTAINERS = Collections.unmodifiableSet(c);
    }

    static boolean is(String type) {
        return ALL.containsKey(type);
    }

    static Spec of(Map<String, Object> n) {
        return ALL.get(Design.type(n));
    }

    // ---------------------------------------------------------------- checks

    /** Checks a widget's values (Design.normalize): known choices, numbers in range, safe column and route names. */
    static void normalize(Map<String, Object> n, Spec s) {
        for (Prop p : s.props) {
            Object v = n.get(p.key);
            switch (p.kind) {
                case "num": {
                    int x = v == null || String.valueOf(v).isBlank() ? (Integer) p.def : Json.num(n, p.key, (Integer) p.def);
                    n.put(p.key, Math.max(p.min, Math.min(p.max, x)));
                    break;
                }
                case "bool":
                    n.put(p.key, v == null ? (Boolean) p.def : Json.bool(n, p.key, (Boolean) p.def));
                    break;
                case "choice": {
                    String x = v == null ? (String) p.def : String.valueOf(v);
                    boolean ok = p.choices.stream().anyMatch(c -> c[0].equals(x));
                    n.put(p.key, ok ? x : p.def);
                    break;
                }
                case "model":
                    n.put(p.key, Design.modelName(String.valueOf(v == null ? "" : v)));
                    break;
                case "column":
                    n.put(p.key, v == null ? String.valueOf(p.def) : Design.slug(String.valueOf(v), "_"));
                    break;
                case "columns": {
                    List<String> cols = new ArrayList<>();
                    for (String c : String.valueOf(v == null ? p.def : v).split(",")) {
                        String x = Design.slug(c.strip(), "_");
                        if (!x.isEmpty() && !cols.contains(x)) {
                            cols.add(x);
                        }
                    }
                    n.put(p.key, String.join(",", cols));
                    break;
                }
                case "route":
                    n.put(p.key, String.valueOf(v == null ? "" : v).replaceAll("[^\\w.\\-]", ""));
                    break;
                default: // text
                    String t = String.valueOf(v == null ? p.def : v).replace("\r", "");
                    n.put(p.key, t.length() > 500 ? t.substring(0, 500) : t.strip());
            }
        }
        if (s.rows || n.get("lines") != null) {
            String lines = Json.str(n, "lines", "").replace("\r", "").replace("\t", "  ");
            n.put("lines", lines.length() > 20000 ? lines.substring(0, 20000) : lines.stripTrailing());
        }
        if (s.rows && (!s.model || Json.str(n, "model", "").isEmpty())) {
            n.put("data", "fixed");
        }
        if (s.type.equals("map")) {
            n.put("center", center(Json.str(n, "center", "")));
            n.put("tile_url", tileUrl(Json.str(n, "tile_url", "")));
            if (Json.str(n, "tiles", "").equals("custom") && Json.str(n, "tile_url", "").isEmpty()) {
                n.put("tiles", "osm");
            }
            n.put("attribution", Json.str(n, "attribution", "").replaceAll("[<>{}@]", ""));
        }
    }

    /** "18.46, -66.10" with both numbers in range (as written, rounded to 6 places), or "". */
    static String center(String raw) {
        java.util.regex.Matcher mt = java.util.regex.Pattern.compile("\\s*(-?\\d+(?:\\.\\d+)?)\\s*[,;\\s]\\s*(-?\\d+(?:\\.\\d+)?)\\s*")
                .matcher(raw == null ? "" : raw);
        if (!mt.matches()) {
            return "";
        }
        double lat = Double.parseDouble(mt.group(1));
        double lng = Double.parseDouble(mt.group(2));
        if (Math.abs(lat) > 90 || Math.abs(lng) > 180) {
            return "";
        }
        return round6(lat) + ", " + round6(lng);
    }

    private static String round6(double v) {
        String s = java.math.BigDecimal.valueOf(Math.round(v * 1e6) / 1e6).stripTrailingZeros().toPlainString();
        return s.equals("-0") ? "0" : s;
    }

    /** A tiles address: https (or a path on the site) with {z}, {x} and {y}; anything else is "". */
    static String tileUrl(String raw) {
        String u = raw == null ? "" : raw.strip();
        return (u.matches("(https?:)?//[^\\s\"'<>]+") || u.matches("/[^\\s\"'<>]*")) && u.contains("{z}") && u.contains("{x}")
                && u.contains("{y}") ? u : "";
    }

    /** True when the rows come from a model (read by the page's controller). */
    static boolean fromModel(Map<String, Object> n) {
        Spec s = of(n);
        return s != null && s.model && Json.str(n, "data", "").equals("model") && !Json.str(n, "model", "").isEmpty();
    }

    /** True when the widget's changes are saved through its route. */
    static boolean saves(Map<String, Object> n) {
        Spec s = of(n);
        return s != null && (s.edit && Json.bool(n, "edit", false) || s.type.equals("chat")) && fromModel(n);
    }

    /** The columns a widget reads from its model (its column props, in order, without repeats). */
    static List<String> columnsOf(Map<String, Object> n) {
        Spec s = of(n);
        List<String> out = new ArrayList<>();
        if (s == null) {
            return out;
        }
        for (Prop p : s.props) {
            if (p.key.equals("order")) {
                continue;
            }
            if (p.kind.equals("column")) {
                String c = Json.str(n, p.key, "");
                if (!c.isEmpty() && !out.contains(c)) {
                    out.add(c);
                }
            } else if (p.kind.equals("columns")) {
                for (String c : Json.str(n, p.key, "").split(",")) {
                    if (!c.isBlank() && !out.contains(c.strip())) {
                        out.add(c.strip());
                    }
                }
            }
        }
        if (s.type.equals("chat") && !out.contains("created_at")) {
            out.add("created_at");
        }
        if (s.type.equals("pivot")) {
            for (String k : new String[] {"rows_by", "cols_by", "value"}) {
                String c = Design.slug(Json.str(n, k, ""), "_");
                if (!c.isEmpty() && !out.contains(c)) {
                    out.add(c);
                }
            }
        }
        return out;
    }

    /** The columns a saving widget may change (never the key). */
    static List<String> changes(Map<String, Object> n) {
        List<String> out = new ArrayList<>();
        String t = Design.type(n);
        for (String k : t.equals("scheduler") ? new String[] {"ctitle", "start", "end"} : t.equals("gantt")
                ? new String[] {"ctitle", "start", "end", "progress"} : t.equals("list") ? new String[] {"ctitle", "csub",
                "position"} : t.equals("chat") ? new String[] {"text", "author", "user"} : t.equals("map")
                ? new String[] {"lat", "lng"} : new String[0]) {
            String c = Json.str(n, k, "");
            if (!c.isEmpty()) {
                out.add(c);
            }
        }
        if (t.equals("treelist")) {
            out.addAll(columnsOf(n));
            out.remove(Json.str(n, "parent", ""));
        }
        out.remove("id");
        return out;
    }

    /** The columns that hold dates (checked as dates when saved). */
    static List<String> dates(Map<String, Object> n) {
        String t = Design.type(n);
        List<String> out = new ArrayList<>();
        if (t.equals("scheduler") || t.equals("gantt")) {
            out.add(Json.str(n, "start", ""));
            out.add(Json.str(n, "end", ""));
        }
        return out;
    }

    // ---------------------------------------------------------------- for the builder

    /** The list the builder makes its palette and Properties from (served as /widgets.js). */
    static String script() {
        List<Object> list = new ArrayList<>();
        for (Spec s : ALL.values()) {
            List<Object> props = new ArrayList<>();
            for (Prop p : s.props) {
                Map<String, Object> o = Json.obj("key", p.key, "kind", p.kind, "title", p.title, "def", p.def);
                if (p.choices != null) {
                    List<Object> c = new ArrayList<>();
                    p.choices.forEach(x -> c.add(List.of(x[0], x[1])));
                    o.put("choices", c);
                }
                if (!p.note.isEmpty()) {
                    o.put("note", p.note);
                }
                if (!p.when.isEmpty()) {
                    o.put("when", p.when);
                }
                if (p.kind.equals("num")) {
                    o.put("min", p.min);
                    o.put("max", p.max);
                }
                props.add(o);
            }
            list.add(Json.obj("type", s.type, "group", s.group, "title", s.title, "icon", s.icon, "container", s.container,
                    "rows", s.rows, "model", s.model, "edit", s.edit, "linesTitle", s.linesTitle, "help", s.help,
                    "props", props, "make", s.make));
        }
        return "window.JR_WIDGETS = " + Json.write(list).replace("</", "<\\/") + ";\n";
    }
}
