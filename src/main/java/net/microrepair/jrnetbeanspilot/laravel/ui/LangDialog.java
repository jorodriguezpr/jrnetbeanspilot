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
package net.microrepair.jrnetbeanspilot.laravel.ui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.table.AbstractTableModel;
import net.microrepair.jrnetbeanspilot.laravel.expert.LangGenerator;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/** 0.18.0: Languages: the app's languages, the views whose texts are put in __(), and a table of the translations. */
final class LangDialog {

    private LangDialog() {
    }

    /** A language of the dialog. */
    private static final class Lang {
        String code;
        String name;

        Lang(String code, String name) {
            this.code = code;
            this.name = name;
        }
    }

    /** A view of the dialog. */
    private static final class View {
        final String path;
        final int count;
        boolean wrap;

        View(String path, int count) {
            this.path = path;
            this.count = count;
        }
    }

    /**
     * Shows the dialog (EDT). {@code views}: view -&gt; texts not translated yet; {@code texts}: every text to translate
     * when these views are wrapped.
     */
    static LangGenerator.Spec show(LangGenerator.Spec current, Map<String, Integer> views, Function<List<String>, Set<String>> texts) {
        List<Lang> langs = new ArrayList<>();
        current.locales.forEach((k, v) -> langs.add(new Lang(k, v)));
        Map<String, Map<String, String>> tr = new LinkedHashMap<>();
        current.translations.forEach((k, v) -> tr.put(k, new LinkedHashMap<>(v)));
        List<View> vs = new ArrayList<>();
        views.forEach((k, v) -> vs.add(new View(k, v)));

        // languages
        EditTable.Rows<Lang> lm = new EditTable.Rows<>(langs)
                .col("Code", l -> l.code, (l, v) -> {
                    l.code = (String) v;
                    if (l.name.isBlank() || LangGenerator.NAMES.containsValue(l.name)) {
                        l.name = LangGenerator.NAMES.getOrDefault(l.code, l.name);
                    }
                })
                .col("Name (as the switcher shows it)", l -> l.name, (l, v) -> l.name = (String) v)
                .col("", l -> langs.indexOf(l) == 0 ? "the app's own language (of the texts in the views)" : "", null);
        JTable lt = EditTable.table(lm, 90, 220, 320);
        EditTable.combo(lt, 0, true, () -> new ArrayList<>(LangGenerator.NAMES.keySet()));
        JButton[] lb = EditTable.buttons(lt, lm, () -> new Lang("", ""), "Add a language");

        // views
        EditTable.Rows<View> vm = new EditTable.Rows<>(vs)
                .col("Put its texts in __()", Boolean.class, v -> v.wrap, (v, x) -> v.wrap = Boolean.TRUE.equals(x))
                .col("View", v -> v.path, null)
                .col("Texts not translated", Integer.class, v -> v.count, null);
        JTable vt = EditTable.table(vm, 150, 480, 140);
        JButton all = new JButton("Choose every view with texts");
        all.addActionListener(e -> {
            vs.forEach(v -> v.wrap = v.count > 0);
            vm.fireTableDataChanged();
        });

        // translations
        List<String> keys = new ArrayList<>();
        JCheckBox missing = new JCheckBox("Only texts without a translation");
        AbstractTableModel tm = new AbstractTableModel() {
            List<String> others() {
                List<String> o = new ArrayList<>();
                for (int i = 1; i < langs.size(); i++) {
                    if (!langs.get(i).code.isBlank()) {
                        o.add(langs.get(i).code);
                    }
                }
                return o;
            }

            @Override
            public int getRowCount() {
                return keys.size();
            }

            @Override
            public int getColumnCount() {
                return 1 + others().size();
            }

            @Override
            public String getColumnName(int c) {
                if (c == 0) {
                    return "Text" + (langs.isEmpty() ? "" : " (" + langs.get(0).code + ")");
                }
                String code = others().get(c - 1);
                return langs.stream().filter(l -> l.code.equals(code)).map(l -> l.name + " (" + code + ")").findFirst().orElse(code);
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                return c > 0;
            }

            @Override
            public Object getValueAt(int r, int c) {
                return c == 0 ? keys.get(r) : tr.computeIfAbsent(others().get(c - 1), k -> new LinkedHashMap<>()).getOrDefault(keys.get(r), "");
            }

            @Override
            public void setValueAt(Object v, int r, int c) {
                tr.computeIfAbsent(others().get(c - 1), k -> new LinkedHashMap<>()).put(keys.get(r), String.valueOf(v == null ? "" : v));
                fireTableCellUpdated(r, c);
            }
        };
        JTable tt = new JTable(tm);
        tt.setRowHeight(tt.getFontMetrics(tt.getFont()).getHeight() + 6);
        tt.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        JLabel count = new JLabel();
        Runnable rebuild = () -> {
            EditTable.stop(tt);
            List<String> wrap = new ArrayList<>();
            vs.forEach(v -> {
                if (v.wrap) {
                    wrap.add(v.path);
                }
            });
            keys.clear();
            for (String k : texts.apply(wrap)) {
                boolean done = true;
                for (int i = 1; i < langs.size(); i++) {
                    done &= !tr.getOrDefault(langs.get(i).code, Map.of()).getOrDefault(k, "").isBlank();
                }
                if (!missing.isSelected() || !done) {
                    keys.add(k);
                }
            }
            keys.sort(String.CASE_INSENSITIVE_ORDER);
            tm.fireTableStructureChanged();
            if (tt.getColumnCount() > 0) {
                tt.getColumnModel().getColumn(0).setPreferredWidth(320);
            }
            count.setText(keys.size() + " texts" + (langs.size() < 2 ? ": add a language to translate them" : ""));
        };
        missing.addActionListener(e -> rebuild.run());
        JButton fill = new JButton("Fill the empty cells from the plugin's word list");
        fill.addActionListener(e -> {
            EditTable.stop(tt);
            int n = 0;
            for (int i = 1; i < langs.size(); i++) {
                Map<String, String> m = tr.computeIfAbsent(langs.get(i).code, k -> new LinkedHashMap<>());
                for (String k : keys) {
                    String s = LangGenerator.suggest(langs.get(i).code, k);
                    if (s != null && m.getOrDefault(k, "").isBlank()) {
                        m.put(k, s);
                        n++;
                    }
                }
            }
            tm.fireTableDataChanged();
            count.setText(keys.size() + " texts; " + n + " filled from the word list (Spanish, French, Portuguese, German)");
        });
        JButton refresh = new JButton("Find the texts again");
        refresh.addActionListener(e -> rebuild.run());

        JTabbedPane tabs = new JTabbedPane();
        JPanel trTab = new JPanel(new BorderLayout(0, 4));
        trTab.add(new JScrollPane(tt), BorderLayout.CENTER);
        trTab.add(EditTable.flow(fill, missing, refresh, count), BorderLayout.SOUTH);
        tabs.addTab("Translations", trTab);
        JPanel vTab = new JPanel(new BorderLayout(0, 4));
        vTab.add(new JScrollPane(vt), BorderLayout.CENTER);
        vTab.add(EditTable.flow(all, new JLabel("Views made by the plugin translate their texts already (0).")), BorderLayout.SOUTH);
        tabs.addTab("Views to translate", vTab);
        tabs.addChangeListener(e -> {
            if (tabs.getSelectedIndex() == 0) {
                rebuild.run();
            }
        });
        lm.changed = rebuild;

        JPanel langPanel = new JPanel(new BorderLayout(0, 4));
        JScrollPane ls = new JScrollPane(lt);
        ls.setPreferredSize(new Dimension(640, 120));
        langPanel.add(ls, BorderLayout.CENTER);
        JCheckBox switcher = new JCheckBox("Language switcher (in the menu's bar, else at the top of the layout)", current.switcher);
        JCheckBox detect = new JCheckBox("A first visit gets the browser's language", current.detect);
        JCheckBox tests = new JCheckBox("Feature tests", current.tests);
        JPanel south = new JPanel(new BorderLayout());
        south.add(EditTable.flow(lb[0], lb[1], lb[2], lb[3]), BorderLayout.NORTH);
        south.add(EditTable.flow(switcher, detect, tests), BorderLayout.SOUTH);
        langPanel.add(south, BorderLayout.SOUTH);
        langPanel.setBorder(BorderFactory.createTitledBorder("Languages"));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, langPanel, tabs);
        split.setResizeWeight(0.25);
        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.add(split, BorderLayout.CENTER);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(1000, 660));
        rebuild.run();

        while (true) {
            DialogDescriptor dd = new DialogDescriptor(root, "Languages");
            if (DialogDisplayer.getDefault().notify(dd) != DialogDescriptor.OK_OPTION) {
                return null;
            }
            EditTable.stop(lt);
            EditTable.stop(tt);
            LangGenerator.Spec s = new LangGenerator.Spec();
            String problem = "";
            for (Lang l : langs) {
                if (l.code.isBlank()) {
                    continue;
                }
                if (s.locales.containsKey(l.code)) {
                    problem = l.code + " is twice in the list.";
                }
                s.locales.put(l.code, l.name.isBlank() ? LangGenerator.NAMES.getOrDefault(l.code, l.code) : l.name);
            }
            vs.forEach(v -> {
                if (v.wrap) {
                    s.wrap.add(v.path);
                }
            });
            for (String code : s.locales.keySet()) {
                s.translations.put(code, tr.getOrDefault(code, new LinkedHashMap<>()));
            }
            s.switcher = switcher.isSelected();
            s.detect = detect.isSelected();
            s.tests = tests.isSelected();
            if (problem.isEmpty() && s.locales.isEmpty()) {
                problem = "Add at least one language.";
            }
            if (problem.isEmpty()) {
                return s;
            }
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(problem, NotifyDescriptor.WARNING_MESSAGE));
        }
    }
}
