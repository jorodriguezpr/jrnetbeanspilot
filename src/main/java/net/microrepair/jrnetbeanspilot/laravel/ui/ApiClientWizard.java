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
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultCellEditor;
import javax.swing.DefaultComboBoxModel;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiDtoWriter;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiSpec;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiTry;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.CurlImport;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.JsonShape;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/**
 * 0.13.0: "Connect to an API": a wizard in four steps. 1. The API: name, base URL, network or internet, certificates,
 * proxy, sign-in, timeout and retries (or "Import a cURL command"). 2. Endpoints: method, path, query, sample request
 * and answer JSON, where the records are in the answer, and "Try it" to call it now. 3. Models: link a model to an
 * endpoint to send its records or save what comes back, with the fields matched by name. 4. What to make.
 */
final class ApiClientWizard {

    private static final String[] AUTH = {"none", "bearer", "basic", "header", "query", "oauth2"};
    private static final String[] AUTH_LABELS = {"No sign-in", "Bearer token", "User and password (Basic)", "API key in a header",
        "API key in the query", "OAuth2 client credentials"};
    private static final String[] METHODS = {"GET", "POST", "PUT", "PATCH", "DELETE"};
    private static final String NOT_LIST = "(one record, not a list)";
    private static final String IS_LIST = "(the answer is the list)";
    private static final String[] DIRECTIONS = {"receive", "send", "both"};
    private static final String[] DIRECTION_LABELS = {"Save what it gives into the model", "Send a record of the model", "Both"};
    private static final String NONE = "(not linked)";

    private ApiClientWizard() {
    }

    /**
     * Shows the wizard (on the EDT). {@code saved}: specs of the project by name; {@code models}: model -> its columns;
     * {@code auth}: the project has a login (the pages get the auth middleware). Returns the spec, or null.
     */
    static ApiSpec show(Map<String, ApiSpec> saved, Map<String, List<String>> models, boolean auth) {
        return show(saved, models, auth, null);
    }

    /** 0.14.0: the button that leaves the wizard for "Quick connect to an API" (show() returns this spec). */
    static final ApiSpec QUICK = new ApiSpec();

    /** 0.14.0: the wizard opened with a spec already filled in (from Quick connect), secrets included. */
    static ApiSpec show(Map<String, ApiSpec> saved, Map<String, List<String>> models, boolean auth, ApiSpec start) {
        ApiSpec[] spec = {start != null ? start : newSpec(auth)};
        boolean[] quick = {false};
        boolean[] loading = {false};

        // ---------------------------------------------------------- 1. the API
        JComboBox<String> open = new JComboBox<>();
        open.addItem("(a new API)");
        saved.keySet().forEach(open::addItem);
        JTextField name = new JTextField(20);
        JTextField baseUrl = new JTextField(36);
        JRadioButton internal = new JRadioButton("On our network");
        JRadioButton internet = new JRadioButton("On the internet", true);
        ButtonGroup where = new ButtonGroup();
        where.add(internal);
        where.add(internet);
        JCheckBox selfSigned = new JCheckBox("Accept certificates that are not public (self-signed, company CA)");
        JTextField proxy = new JTextField(22);
        JComboBox<String> authType = new JComboBox<>(AUTH_LABELS);
        JPasswordField token = new JPasswordField(30);
        JTextField user = new JTextField(16);
        JPasswordField password = new JPasswordField(16);
        JTextField keyName = new JTextField(16);
        JTextField tokenUrl = new JTextField(30);
        JTextField clientId = new JTextField(20);
        JPasswordField clientSecret = new JPasswordField(20);
        JTextField scope = new JTextField(16);
        JSpinner timeout = new JSpinner(new SpinnerNumberModel(15, 1, 600, 1));
        JSpinner retries = new JSpinner(new SpinnerNumberModel(2, 0, 10, 1));
        JTextArea headers = new JTextArea(3, 36);
        JPanel authBox = new JPanel(new GridBagLayout());
        Runnable authShown = () -> {
            String t = AUTH[authType.getSelectedIndex()];
            authBox.removeAll();
            int y = 0;
            if (t.equals("bearer") || t.equals("header") || t.equals("query")) {
                if (!t.equals("bearer")) {
                    y = row(authBox, y, t.equals("header") ? "Header name:" : "Parameter name:", keyName);
                }
                y = row(authBox, y, t.equals("bearer") ? "Token:" : "Key:", token);
            } else if (t.equals("basic")) {
                y = row(authBox, y, "User:", user);
                y = row(authBox, y, "Password:", password);
            } else if (t.equals("oauth2")) {
                y = row(authBox, y, "Token URL:", tokenUrl);
                y = row(authBox, y, "Client id:", clientId);
                y = row(authBox, y, "Client secret:", clientSecret);
                y = row(authBox, y, "Scope:", scope);
            }
            if (!t.equals("none")) {
                row(authBox, y, "", note("Secrets go into .env only (never into the code or the saved description)."));
            }
            if (t.equals("header") && keyName.getText().isBlank()) {
                keyName.setText("X-API-Key");
            } else if (t.equals("query") && keyName.getText().isBlank()) {
                keyName.setText("api_key");
            }
            authBox.revalidate();
            authBox.repaint();
        };
        authType.addActionListener(e -> authShown.run());
        JButton curlApi = new JButton("Import a cURL command...");
        JPanel api = form();
        int y = 0;
        y = row(api, y, "Open:", flow(open, note("an API made before in this project, to add or change endpoints")));
        y = row(api, y, "Name:", flow(name, note("Billing, Payments, Inventory ...")));
        y = row(api, y, "Base URL:", flow(baseUrl, note("https://api.example.com/v1 or http://10.0.0.5:8080/api")));
        y = row(api, y, "Where it is:", flow(internal, internet));
        y = row(api, y, "", selfSigned);
        y = row(api, y, "Proxy:", flow(proxy, note("optional, e.g. http://proxy.local:3128")));
        y = row(api, y, "Sign-in:", authType);
        y = row(api, y, "", authBox);
        y = row(api, y, "Timeout (s):", flow(timeout, new JLabel("Retries when it cannot be reached:"), retries));
        y = row(api, y, "Other headers:", new JScrollPane(headers));
        y = row(api, y, "", note("One per line, \"Name: value\" (no secrets here: they are in the code)."));
        row(api, y, "", curlApi);

        // ---------------------------------------------------------- 2. endpoints
        DefaultListModel<String> epNames = new DefaultListModel<>();
        JList<String> epList = new JList<>(epNames);
        epList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        epList.setVisibleRowCount(12);
        JTextField epName = new JTextField(22);
        JComboBox<String> epMethod = new JComboBox<>(METHODS);
        JTextField epPath = new JTextField(30);
        JTextField epQuery = new JTextField(30);
        JComboBox<String> epList2 = new JComboBox<>(new String[] {NOT_LIST, IS_LIST, "data", "items", "results", "records"});
        epList2.setEditable(true);
        JTextArea epRequest = jsonArea();
        JTextArea epResponse = jsonArea();
        JLabel epCheck = new JLabel(" ");
        JButton add = new JButton("Add");
        JButton fromCurl = new JButton("From cURL...");
        JButton copy = new JButton("Copy");
        JButton remove = new JButton("Remove");
        JButton format = new JButton("Format the JSON");
        JButton tryIt = new JButton("Try it: call the API now");
        int[] current = {-1};
        boolean[] nameEdited = {false};
        Runnable refreshList = () -> {
            int sel = current[0];
            loading[0] = true;
            epNames.clear();
            for (ApiSpec.Endpoint e : spec[0].endpoints) {
                epNames.addElement(e.method + "  " + (e.path.isEmpty() ? "/" : e.path) + "   " + e.name);
            }
            if (sel >= 0 && sel < epNames.size()) {
                epList.setSelectedIndex(sel);
            }
            loading[0] = false;
        };
        Runnable checkJson = () -> {
            StringBuilder m = new StringBuilder();
            for (JTextArea a : new JTextArea[] {epRequest, epResponse}) {
                try {
                    JsonShape.of(a.getText());
                } catch (IllegalArgumentException ex) {
                    m.append(a == epRequest ? "Request: " : "Answer: ").append(ex.getMessage()).append("   ");
                }
            }
            epCheck.setText(m.length() == 0 ? " " : "<html><font color='#d32f2f'>" + RadResultsWindow.esc(m.toString()) + "</font></html>");
        };
        Runnable save = () -> {
            if (loading[0] || current[0] < 0 || current[0] >= spec[0].endpoints.size()) {
                return;
            }
            ApiSpec.Endpoint e = spec[0].endpoints.get(current[0]);
            e.method = String.valueOf(epMethod.getSelectedItem());
            e.path = epPath.getText().strip();
            if (!e.path.isEmpty() && !e.path.startsWith("/")) {
                e.path = "/" + e.path;
            }
            e.query = epQuery.getText().strip().replaceFirst("^\\?", "");
            if (!nameEdited[0]) {
                String suggested = unique(spec[0], ApiSpec.suggestName(e.method, e.path), e);
                loading[0] = true;
                epName.setText(suggested);
                loading[0] = false;
            }
            e.name = epName.getText().strip();
            e.requestSample = epRequest.getText();
            e.responseSample = epResponse.getText();
            Object lp = epList2.isEditable() ? epList2.getEditor().getItem() : epList2.getSelectedItem();
            String l = lp == null ? NOT_LIST : String.valueOf(lp).strip();
            e.listPath = l.equals(NOT_LIST) || l.isEmpty() ? null : l.equals(IS_LIST) ? "" : l;
            epRequest.setEnabled(e.hasBody());
            String label = e.method + "  " + (e.path.isEmpty() ? "/" : e.path) + "   " + e.name;
            if (current[0] < epNames.size() && !label.equals(epNames.get(current[0]))) {
                loading[0] = true;
                epNames.set(current[0], label);
                loading[0] = false;
            }
            checkJson.run();
        };
        Runnable load = () -> {
            loading[0] = true;
            boolean any = current[0] >= 0 && current[0] < spec[0].endpoints.size();
            for (JComponent c : new JComponent[] {epName, epMethod, epPath, epQuery, epList2, epRequest, epResponse, format, tryIt, copy, remove}) {
                c.setEnabled(any);
            }
            if (any) {
                ApiSpec.Endpoint e = spec[0].endpoints.get(current[0]);
                epName.setText(e.name);
                epMethod.setSelectedItem(e.method);
                epPath.setText(e.path);
                epQuery.setText(e.query);
                epList2.setSelectedItem(e.listPath == null ? NOT_LIST : e.listPath.isEmpty() ? IS_LIST : e.listPath);
                epRequest.setText(e.requestSample);
                epResponse.setText(e.responseSample);
                epRequest.setEnabled(e.hasBody());
                nameEdited[0] = !e.name.equals(unique(spec[0], ApiSpec.suggestName(e.method, e.path), e));
            } else {
                for (JTextField f : new JTextField[] {epName, epPath, epQuery}) {
                    f.setText("");
                }
                epRequest.setText("");
                epResponse.setText("");
            }
            loading[0] = false;
            checkJson.run();
        };
        epList.addListSelectionListener(ev -> {
            if (!ev.getValueIsAdjusting() && !loading[0]) {
                save.run();
                current[0] = epList.getSelectedIndex();
                load.run();
            }
        });
        Changed onChange = new Changed(save);
        for (JTextField f : new JTextField[] {epPath, epQuery}) {
            f.getDocument().addDocumentListener(onChange);
        }
        epRequest.getDocument().addDocumentListener(onChange);
        epResponse.getDocument().addDocumentListener(new Changed(() -> {
            save.run();
            if (loading[0] || current[0] < 0) {
                return;
            }
            // where the records are: found from the sample when it was not chosen
            ApiSpec.Endpoint e = spec[0].endpoints.get(current[0]);
            try {
                JsonShape.Node r = JsonShape.of(e.responseSample);
                String found = JsonShape.listPath(r);
                if (r != null && e.listPath == null && found != null) {
                    loading[0] = true;
                    epList2.setSelectedItem(found.isEmpty() ? IS_LIST : found);
                    loading[0] = false;
                    save.run();
                }
            } catch (IllegalArgumentException ex) {
                // shown by the check
            }
        }));
        epName.getDocument().addDocumentListener(new Changed(() -> {
            if (!loading[0]) {
                nameEdited[0] = true;
                save.run();
            }
        }));
        epMethod.addActionListener(e -> save.run());
        epList2.addActionListener(e -> save.run());
        add.addActionListener(ev -> {
            save.run();
            ApiSpec.Endpoint e = new ApiSpec.Endpoint();
            e.path = "/";
            e.name = unique(spec[0], ApiSpec.suggestName("GET", "/records"), e);
            spec[0].endpoints.add(e);
            current[0] = spec[0].endpoints.size() - 1;
            refreshList.run();
            load.run();
            epPath.requestFocusInWindow();
        });
        copy.addActionListener(ev -> {
            save.run();
            if (current[0] < 0) {
                return;
            }
            ApiSpec.Endpoint src = spec[0].endpoints.get(current[0]);
            ApiSpec.Endpoint e = ApiSpec.fromJson(wrap(src)).endpoints.get(0);
            e.name = unique(spec[0], src.name + "Copy", e);
            spec[0].endpoints.add(current[0] + 1, e);
            current[0]++;
            refreshList.run();
            load.run();
        });
        remove.addActionListener(ev -> {
            if (current[0] < 0) {
                return;
            }
            spec[0].endpoints.remove(current[0]);
            current[0] = Math.min(current[0], spec[0].endpoints.size() - 1);
            refreshList.run();
            load.run();
        });
        format.addActionListener(ev -> {
            for (JTextArea a : new JTextArea[] {epRequest, epResponse}) {
                try {
                    if (!a.getText().isBlank()) {
                        a.setText(JsonShape.pretty(a.getText()));
                    }
                } catch (IllegalArgumentException ex) {
                    // shown by the check
                }
            }
        });
        JPanel epEditor = form();
        y = 0;
        y = row(epEditor, y, "Method:", flow(epMethod, new JLabel("Path:"), epPath));
        y = row(epEditor, y, "", note("After the base URL; parameters in braces: /invoices/{id}"));
        y = row(epEditor, y, "Query:", flow(epQuery, note("a sample: status=open&page=1")));
        y = row(epEditor, y, "Name:", flow(epName, note("the method of the client (made from the method and path)")));
        y = row(epEditor, y, "Request JSON:", new JScrollPane(epRequest));
        y = row(epEditor, y, "Answer JSON:", new JScrollPane(epResponse));
        y = row(epEditor, y, "Records are at:", flow(epList2, note("for a list: where the records are in the answer")));
        y = row(epEditor, y, "", epCheck);
        row(epEditor, y, "", flow(format, tryIt));
        JPanel epLeft = new JPanel(new BorderLayout(0, 4));
        epLeft.add(new JScrollPane(epList), BorderLayout.CENTER);
        JPanel epButtons = new JPanel(new java.awt.GridLayout(0, 2, 4, 4));
        epButtons.add(add);
        epButtons.add(fromCurl);
        epButtons.add(copy);
        epButtons.add(remove);
        epLeft.add(epButtons, BorderLayout.SOUTH);
        epLeft.setPreferredSize(new Dimension(290, 300));
        JSplitPane endpoints = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, epLeft, new JScrollPane(epEditor));
        endpoints.setResizeWeight(0.25);

        // ---------------------------------------------------------- 3. models
        JComboBox<String> mapEndpoint = new JComboBox<>();
        DefaultListModel<String> mapNames = new DefaultListModel<>();
        JList<String> mapList = new JList<>(mapNames);
        mapList.setVisibleRowCount(4);
        JComboBox<String> mapModel = new JComboBox<>();
        mapModel.addItem(NONE);
        models.keySet().forEach(mapModel::addItem);
        JComboBox<String> mapDirection = new JComboBox<>(DIRECTION_LABELS);
        JComboBox<String> mapApiKey = new JComboBox<>();
        JComboBox<String> mapModelKey = new JComboBox<>();
        JButton mapAdd = new JButton("Link a model");
        JButton mapRemove = new JButton("Remove the link");
        JButton mapMatch = new JButton("Match by name");
        JLabel mapHelp = new JLabel(" ");
        List<String[]> rows = new ArrayList<>();
        AbstractTableModel tm = new AbstractTableModel() {
            @Override
            public int getRowCount() {
                return rows.size();
            }

            @Override
            public int getColumnCount() {
                return 2;
            }

            @Override
            public String getColumnName(int c) {
                return c == 0 ? "API field" : "Model column";
            }

            @Override
            public Object getValueAt(int r, int c) {
                return rows.get(r)[c];
            }

            @Override
            public boolean isCellEditable(int r, int c) {
                return c == 1;
            }

            @Override
            public void setValueAt(Object v, int r, int c) {
                rows.get(r)[c] = v == null ? "" : String.valueOf(v);
                fireTableCellUpdated(r, c);
            }
        };
        JTable mapTable = new JTable(tm);
        JComboBox<String> columnEditor = new JComboBox<>();
        mapTable.getColumnModel().getColumn(1).setCellEditor(new DefaultCellEditor(columnEditor));
        int[] mapAt = {-1};
        Supplier<ApiSpec.Endpoint> mapEp = () -> {
            int i = mapEndpoint.getSelectedIndex();
            return i < 0 || i >= spec[0].endpoints.size() ? null : spec[0].endpoints.get(i);
        };
        Runnable mapSave = () -> {
            ApiSpec.Endpoint e = mapEp.get();
            if (loading[0] || e == null || mapAt[0] < 0 || mapAt[0] >= e.mappings.size()) {
                return;
            }
            if (mapTable.isEditing()) {
                mapTable.getCellEditor().stopCellEditing();
            }
            ApiSpec.Mapping m = e.mappings.get(mapAt[0]);
            m.model = mapModel.getSelectedIndex() <= 0 ? "" : String.valueOf(mapModel.getSelectedItem());
            m.direction = DIRECTIONS[Math.max(0, mapDirection.getSelectedIndex())];
            m.apiKey = mapApiKey.getSelectedIndex() <= 0 ? "" : String.valueOf(mapApiKey.getSelectedItem());
            m.modelKey = mapModelKey.getSelectedIndex() <= 0 ? "" : String.valueOf(mapModelKey.getSelectedItem());
            m.fields.clear();
            for (String[] r : rows) {
                if (!r[1].isBlank() && !r[1].equals(NONE)) {
                    m.fields.put(r[0], r[1]);
                }
            }
            loading[0] = true;
            mapNames.set(mapAt[0], (m.model.isEmpty() ? NONE : m.model) + ": " + DIRECTION_LABELS[mapDirection.getSelectedIndex()].toLowerCase());
            loading[0] = false;
        };
        Runnable mapLoad = () -> {
            ApiSpec.Endpoint e = mapEp.get();
            loading[0] = true;
            rows.clear();
            boolean any = e != null && mapAt[0] >= 0 && mapAt[0] < e.mappings.size();
            for (JComponent c : new JComponent[] {mapModel, mapDirection, mapApiKey, mapModelKey, mapRemove, mapMatch, mapTable}) {
                c.setEnabled(any);
            }
            if (any) {
                ApiSpec.Mapping m = e.mappings.get(mapAt[0]);
                mapModel.setSelectedItem(m.model.isEmpty() ? NONE : m.model);
                mapDirection.setSelectedIndex(java.util.Arrays.asList(DIRECTIONS).indexOf(m.direction));
                List<String> fields = fieldsFor(e, m.direction);
                List<String> cols = models.getOrDefault(m.model, List.of());
                mapApiKey.setModel(new DefaultComboBoxModel<>(withNone(fields)));
                mapModelKey.setModel(new DefaultComboBoxModel<>(withNone(cols)));
                mapApiKey.setSelectedItem(m.apiKey.isEmpty() ? NONE : m.apiKey);
                mapModelKey.setSelectedItem(m.modelKey.isEmpty() ? NONE : m.modelKey);
                columnEditor.setModel(new DefaultComboBoxModel<>(withNone(cols)));
                for (String f : fields) {
                    rows.add(new String[] {f, m.fields.getOrDefault(f, "")});
                }
                boolean recv = m.receives();
                mapApiKey.setEnabled(recv);
                mapModelKey.setEnabled(recv);
                mapHelp.setText(fields.isEmpty() ? "<html><font color='#c07a00'>" + (m.sends() && !e.hasBody()
                        ? "This endpoint sends no data: link a model to save what it gives." : "Give the endpoint a sample JSON first "
                        + "(step 2): its fields are matched to the model's columns.") + "</font></html>" : recv
                        ? "<html>Key: the API field and the column that find a saved row again (the row is updated, not added twice)."
                        + "</html>" : "<html>The page and the client get " + "from" + (m.model.isEmpty() ? "Model" : m.model)
                        + "(): a record of the model becomes the data sent.</html>");
            }
            tm.fireTableDataChanged();
            loading[0] = false;
        };
        Runnable mapRefresh = () -> {
            ApiSpec.Endpoint e = mapEp.get();
            loading[0] = true;
            mapNames.clear();
            if (e != null) {
                for (ApiSpec.Mapping m : e.mappings) {
                    int d = Math.max(0, java.util.Arrays.asList(DIRECTIONS).indexOf(m.direction));
                    mapNames.addElement((m.model.isEmpty() ? NONE : m.model) + ": " + DIRECTION_LABELS[d].toLowerCase());
                }
            }
            mapAt[0] = mapNames.isEmpty() ? -1 : Math.min(Math.max(0, mapAt[0]), mapNames.size() - 1);
            if (mapAt[0] >= 0) {
                mapList.setSelectedIndex(mapAt[0]);
            }
            loading[0] = false;
            mapAdd.setEnabled(e != null);
            mapLoad.run();
        };
        mapEndpoint.addActionListener(ev -> {
            if (!loading[0]) {
                mapAt[0] = 0;
                mapRefresh.run();
            }
        });
        mapList.addListSelectionListener(ev -> {
            if (!ev.getValueIsAdjusting() && !loading[0]) {
                mapSave.run();
                mapAt[0] = mapList.getSelectedIndex();
                mapLoad.run();
            }
        });
        Runnable matchNames = () -> {
            ApiSpec.Endpoint e = mapEp.get();
            if (e == null || mapAt[0] < 0) {
                return;
            }
            String model = mapModel.getSelectedIndex() <= 0 ? "" : String.valueOf(mapModel.getSelectedItem());
            Map<String, String> auto = ApiSpec.autoMap(fieldsFor(e, DIRECTIONS[mapDirection.getSelectedIndex()]),
                    models.getOrDefault(model, List.of()));
            for (String[] r : rows) {
                if (r[1].isBlank() && auto.containsKey(r[0])) {
                    r[1] = auto.get(r[0]);
                }
            }
            tm.fireTableDataChanged();
        };
        mapModel.addActionListener(ev -> {
            if (loading[0]) {
                return;
            }
            String model = mapModel.getSelectedIndex() <= 0 ? "" : String.valueOf(mapModel.getSelectedItem());
            List<String> cols = models.getOrDefault(model, List.of());
            mapModelKey.setModel(new DefaultComboBoxModel<>(withNone(cols)));
            columnEditor.setModel(new DefaultComboBoxModel<>(withNone(cols)));
            for (String[] r : rows) {
                r[1] = "";
            }
            matchNames.run();
            for (String k : new String[] {"external_id", "api_id", "remote_id"}) {
                if (cols.contains(k)) {
                    mapModelKey.setSelectedItem(k);
                    mapApiKey.setSelectedItem("id");
                    break;
                }
            }
            mapSave.run();
        });
        mapDirection.addActionListener(ev -> {
            if (!loading[0]) {
                mapSave.run();
                mapLoad.run();
                matchNames.run();
                mapSave.run();
            }
        });
        mapApiKey.addActionListener(ev -> mapSave.run());
        mapModelKey.addActionListener(ev -> mapSave.run());
        tm.addTableModelListener(ev -> mapSave.run());
        mapMatch.addActionListener(ev -> {
            matchNames.run();
            mapSave.run();
        });
        mapAdd.addActionListener(ev -> {
            ApiSpec.Endpoint e = mapEp.get();
            if (e == null) {
                return;
            }
            mapSave.run();
            ApiSpec.Mapping m = new ApiSpec.Mapping();
            m.direction = e.hasBody() ? "send" : "receive";
            e.mappings.add(m);
            mapAt[0] = e.mappings.size() - 1;
            mapRefresh.run();
        });
        mapRemove.addActionListener(ev -> {
            ApiSpec.Endpoint e = mapEp.get();
            if (e == null || mapAt[0] < 0) {
                return;
            }
            e.mappings.remove(mapAt[0]);
            mapAt[0] = Math.max(0, mapAt[0] - 1);
            mapRefresh.run();
        });
        JPanel mapTop = form();
        y = 0;
        y = row(mapTop, y, "Endpoint:", mapEndpoint);
        y = row(mapTop, y, "Links:", flow(new JScrollPane(mapList), mapAdd, mapRemove));
        y = row(mapTop, y, "Model:", flow(mapModel, new JLabel("does:"), mapDirection));
        y = row(mapTop, y, "Key:", flow(mapApiKey, new JLabel("="), mapModelKey));
        row(mapTop, y, "", mapHelp);
        JPanel mapping = new JPanel(new BorderLayout(0, 6));
        mapping.add(mapTop, BorderLayout.NORTH);
        JScrollPane tableScroll = new JScrollPane(mapTable);
        tableScroll.setPreferredSize(new Dimension(500, 220));
        mapping.add(tableScroll, BorderLayout.CENTER);
        mapping.add(flow(mapMatch, note(models.isEmpty() ? "The project has no models in app/Models." : "Columns from the migrations "
                + "or the database structure; a field without a column is not used.")), BorderLayout.SOUTH);

        // ---------------------------------------------------------- 4. what to make
        JCheckBox pages = new JCheckBox("Pages: a controller, routes, form requests and Blade forms to send data and see the answers", true);
        JCheckBox sync = new JCheckBox("An artisan command for each \"save into a model\" (to run by hand or on a schedule)", true);
        JCheckBox tests = new JCheckBox("Feature tests with Http::fake (they never call the real API)", true);
        JCheckBox required = new JCheckBox("Fields in the request sample are required in the forms (unless null in the sample)", true);
        JTextField prefix = new JTextField(20);
        JTextField middleware = new JTextField(20);
        JTextArea summary = new JTextArea(10, 60);
        summary.setEditable(false);
        summary.setFont(new Font(Font.MONOSPACED, Font.PLAIN, summary.getFont().getSize()));
        JPanel make = form();
        y = 0;
        y = row(make, y, "", note("Always: the settings (config/services.php, .env, .env.example), the client, its exception and the data "
                + "classes."));
        y = row(make, y, "", pages);
        y = row(make, y, "Pages at:", flow(new JLabel("/"), prefix, new JLabel("middleware:"), middleware, note("comma separated; empty = none")));
        y = row(make, y, "", sync);
        y = row(make, y, "", tests);
        y = row(make, y, "", required);
        row(make, y, "", new JScrollPane(summary));

        // ---------------------------------------------------------- moving data between the fields and the spec
        Runnable toFields = () -> {
            ApiSpec s = spec[0];
            loading[0] = true;
            name.setText(s.name);
            baseUrl.setText(s.baseUrl);
            internal.setSelected(s.internal);
            internet.setSelected(!s.internal);
            selfSigned.setSelected(s.allowSelfSigned);
            proxy.setText(s.proxy);
            authType.setSelectedIndex(Math.max(0, java.util.Arrays.asList(AUTH).indexOf(s.auth.type)));
            keyName.setText(s.auth.keyName);
            tokenUrl.setText(s.auth.tokenUrl);
            scope.setText(s.auth.scope);
            timeout.setValue(s.timeout);
            retries.setValue(s.retries);
            StringBuilder h = new StringBuilder();
            s.headers.forEach((k, v) -> h.append(k).append(": ").append(v).append('\n'));
            headers.setText(h.toString());
            pages.setSelected(s.pages);
            sync.setSelected(s.sync);
            tests.setSelected(s.tests);
            required.setSelected(s.requiredFromSample);
            prefix.setText(s.slug());
            middleware.setText(s.middleware);
            loading[0] = false;
            authShown.run();
            current[0] = s.endpoints.isEmpty() ? -1 : 0;
            refreshList.run();
            load.run();
        };
        Runnable fromFields = () -> {
            save.run();
            mapSave.run();
            ApiSpec s = spec[0];
            s.name = ApiSpec.studly(name.getText());
            s.baseUrl = baseUrl.getText().strip().replaceAll("/+$", "");
            s.internal = internal.isSelected();
            s.allowSelfSigned = selfSigned.isSelected();
            s.proxy = proxy.getText().strip();
            s.auth.type = AUTH[authType.getSelectedIndex()];
            s.auth.keyName = keyName.getText().strip();
            s.auth.token = new String(token.getPassword()).strip();
            s.auth.user = user.getText().strip();
            s.auth.password = new String(password.getPassword());
            s.auth.tokenUrl = tokenUrl.getText().strip();
            s.auth.clientId = clientId.getText().strip();
            s.auth.clientSecret = new String(clientSecret.getPassword()).strip();
            s.auth.scope = scope.getText().strip();
            s.timeout = (Integer) timeout.getValue();
            s.retries = (Integer) retries.getValue();
            s.headers.clear();
            for (String line : headers.getText().split("\\r?\\n")) {
                int c = line.indexOf(':');
                if (c > 0 && !line.substring(0, c).isBlank()) {
                    s.headers.put(line.substring(0, c).strip(), line.substring(c + 1).strip());
                }
            }
            s.pages = pages.isSelected();
            s.sync = sync.isSelected();
            s.tests = tests.isSelected();
            s.requiredFromSample = required.isSelected();
            String pre = prefix.getText().strip().replaceAll("^/+|/+$", "");
            s.routePrefix = pre.equals(net.microrepair.jrnetbeanspilot.laravel.expert.Inflector.kebab(s.name) + "-api") ? "" : pre;
            s.middleware = middleware.getText().strip();
        };
        open.addActionListener(ev -> {
            int i = open.getSelectedIndex();
            ApiSpec s = i <= 0 ? newSpec(auth) : ApiSpec.fromJson(saved.get(String.valueOf(open.getSelectedItem())).toJson());
            if (s != null) {
                spec[0] = s;
                toFields.run();
            }
        });
        name.getDocument().addDocumentListener(new Changed(() -> {
            if (!loading[0] && open.getSelectedIndex() <= 0) {
                prefix.setText(net.microrepair.jrnetbeanspilot.laravel.expert.Inflector.kebab(ApiSpec.studly(name.getText())) + "-api");
            }
        }));
        java.util.function.Consumer<CurlImport.Result> useCurl = r -> {
            if (baseUrl.getText().isBlank() || !r.url.startsWith(baseUrl.getText().strip().replaceAll("/+$", ""))) {
                if (baseUrl.getText().isBlank()) {
                    baseUrl.setText(CurlImport.origin(r.url));
                }
            }
            if (!r.authType.equals("none")) {
                authType.setSelectedIndex(java.util.Arrays.asList(AUTH).indexOf(r.authType));
                token.setText(r.token);
                user.setText(r.user);
                password.setText(r.password);
                if (!r.authKeyName.isEmpty()) {
                    keyName.setText(r.authKeyName);
                }
            }
            StringBuilder h = new StringBuilder(headers.getText());
            for (Map.Entry<String, String> e : r.headers.entrySet()) {
                if (!h.toString().contains(e.getKey() + ":")) {
                    h.append(h.length() == 0 || h.toString().endsWith("\n") ? "" : "\n").append(e.getKey()).append(": ").append(e.getValue());
                }
            }
            headers.setText(h.toString());
            fromFields.run();
            ApiSpec.Endpoint e = new ApiSpec.Endpoint();
            e.method = r.method;
            e.path = CurlImport.pathAfter(r.url, spec[0].baseUrl);
            e.query = r.query;
            e.requestSample = r.body;
            e.name = unique(spec[0], ApiSpec.suggestName(e.method, e.path), e);
            spec[0].endpoints.add(e);
            current[0] = spec[0].endpoints.size() - 1;
            refreshList.run();
            load.run();
        };
        curlApi.addActionListener(ev -> {
            CurlImport.Result r = askCurl();
            if (r != null) {
                useCurl.accept(r);
            }
        });
        fromCurl.addActionListener(ev -> {
            save.run();
            CurlImport.Result r = askCurl();
            if (r != null) {
                useCurl.accept(r);
            }
        });
        tryIt.addActionListener(ev -> {
            fromFields.run();
            if (current[0] < 0) {
                return;
            }
            ApiSpec.Endpoint e = spec[0].endpoints.get(current[0]);
            Map<String, String> values = new LinkedHashMap<>();
            for (String pp : e.pathParams()) {
                NotifyDescriptor.InputLine in = new NotifyDescriptor.InputLine("Value of {" + pp + "}:", "Try it");
                if (DialogDisplayer.getDefault().notify(in) != NotifyDescriptor.OK_OPTION) {
                    return;
                }
                values.put(pp, in.getInputText().strip());
            }
            ApiSpec copyOf = spec[0];
            tryIt.setEnabled(false);
            epCheck.setText("Calling " + ApiTry.url(copyOf, e, values).replaceAll("([?&](?:api_key|key|token)=)[^&]*", "$1***") + " ...");
            new SwingWorker<ApiTry.Answer, Void>() {
                @Override
                protected ApiTry.Answer doInBackground() throws Exception {
                    return ApiTry.call(copyOf, e, values);
                }

                @Override
                protected void done() {
                    tryIt.setEnabled(true);
                    try {
                        ApiTry.Answer a = get();
                        String text = a.body;
                        if (a.json()) {
                            try {
                                text = JsonShape.pretty(a.body);
                            } catch (IllegalArgumentException ex) {
                                // kept as it came
                            }
                        }
                        epCheck.setText("<html>The API answered <b>" + a.status + "</b> in " + a.ms + " ms" + (a.status < 300 && a.json()
                                ? ": the answer is now the sample." : a.status < 300 ? " (not JSON)." : ".") + "</html>");
                        if (a.status < 300 && a.json() && !a.body.isBlank()) {
                            epResponse.setText(text);
                        } else if (a.status >= 300) {
                            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message("The API answered " + a.status + ":\n\n"
                                    + text.substring(0, Math.min(2000, text.length())), NotifyDescriptor.WARNING_MESSAGE));
                        }
                    } catch (Exception ex) {
                        Throwable c = ex.getCause() == null ? ex : ex.getCause();
                        epCheck.setText("<html><font color='#d32f2f'>The API could not be reached: " + RadResultsWindow.esc(String.valueOf(
                                c.getMessage() == null ? c.toString() : c.getMessage())) + "</font></html>");
                    }
                }
            }.execute();
        });

        // ---------------------------------------------------------- the steps
        CardLayout cards = new CardLayout();
        JPanel deck = new JPanel(cards);
        String[] titles = {"1. The API", "2. Endpoints", "3. Models", "4. What to make"};
        deck.add(step(titles[0], "Where the API is and how the application signs in. Paste a cURL command from its documentation to "
                + "fill this in.", new JScrollPane(api)), "0");
        deck.add(step(titles[1], "Each call: its method and path, and sample JSON of what is sent and what comes back (from the "
                + "documentation, or \"Try it\").", endpoints), "1");
        deck.add(step(titles[2], "Optional: send records of a model, or save what an endpoint gives into a model. Fields and columns "
                + "with the same name are matched.", mapping), "2");
        deck.add(step(titles[3], "Every file is shown as a change to accept; Undo takes all of it back.", new JScrollPane(make)), "3");
        int[] at = {0};
        JButton back = new JButton("< Back");
        JButton next = new JButton("Next >");
        JLabel stepOf = new JLabel();
        Runnable summarize = () -> summary.setText(summary(spec[0]));
        Runnable go = () -> {
            fromFields.run();
            if (at[0] == 2) {
                loading[0] = true;
                int keep = Math.max(0, mapEndpoint.getSelectedIndex());
                mapEndpoint.removeAllItems();
                for (ApiSpec.Endpoint e : spec[0].endpoints) {
                    mapEndpoint.addItem(e.method + " " + e.path + "  (" + e.name + ")");
                }
                if (keep < mapEndpoint.getItemCount()) {
                    mapEndpoint.setSelectedIndex(keep);
                }
                loading[0] = false;
                mapRefresh.run();
            }
            if (at[0] == 3) {
                summarize.run();
            }
            cards.show(deck, String.valueOf(at[0]));
            back.setEnabled(at[0] > 0);
            next.setEnabled(at[0] < titles.length - 1);
            stepOf.setText("Step " + (at[0] + 1) + " of " + titles.length);
        };
        back.addActionListener(e -> {
            at[0] = Math.max(0, at[0] - 1);
            go.run();
        });
        next.addActionListener(e -> {
            at[0] = Math.min(titles.length - 1, at[0] + 1);
            go.run();
        });
        JPanel nav = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        JButton quickBtn = new JButton("Quick connect: call it first...");
        quickBtn.setToolTipText("One screen: type the URL and the sign-in, Connect, and make the code from the real answer");
        nav.add(quickBtn);
        nav.add(stepOf);
        nav.add(back);
        nav.add(next);
        JPanel root = new JPanel(new BorderLayout());
        root.add(deck, BorderLayout.CENTER);
        root.add(nav, BorderLayout.SOUTH);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(1080, 680));
        toFields.run();
        go.run();

        JButton makeIt = new JButton("Make the code");
        JButton cancel = new JButton("Cancel");
        Object[] options = {makeIt, cancel};
        quickBtn.addActionListener(ev -> {
            quick[0] = true;
            java.awt.Window w = javax.swing.SwingUtilities.getWindowAncestor(root);
            if (w != null) {
                w.dispose();
            }
        });
        while (true) {
            DialogDescriptor dd = new DialogDescriptor(root, "Connect to an API", true, options, makeIt, DialogDescriptor.DEFAULT_ALIGN, null,
                    null);
            dd.setClosingOptions(options);
            if (DialogDisplayer.getDefault().notify(dd) != makeIt) {
                return quick[0] ? QUICK : null;
            }
            fromFields.run();
            String wrong = problem(spec[0], models);
            if (wrong.isEmpty()) {
                return spec[0];
            }
            DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(wrong, NotifyDescriptor.WARNING_MESSAGE));
        }
    }

    /** What is missing or wrong in the spec ("" when it can be made). */
    static String problem(ApiSpec s, Map<String, List<String>> models) {
        if (s.name.isBlank()) {
            return "Give the API a name (step 1).";
        }
        if (!s.baseUrl.matches("(?i)https?://[^\\s/]+.*")) {
            return "The base URL must start with http:// or https:// (step 1).";
        }
        if (s.auth.type.equals("oauth2") && !s.auth.tokenUrl.matches("(?i)https?://.+")) {
            return "OAuth2 needs the token URL (step 1).";
        }
        if (s.endpoints.isEmpty()) {
            return "Add at least one endpoint (step 2).";
        }
        List<String> names = new ArrayList<>();
        for (ApiSpec.Endpoint e : s.endpoints) {
            if (!e.name.matches("[a-z][A-Za-z0-9]*")) {
                return "The endpoint name \"" + e.name + "\" must be a camelCase PHP name such as listInvoices (step 2).";
            }
            if (names.contains(e.name.toLowerCase())) {
                return "Two endpoints are named " + e.name + " (step 2).";
            }
            names.add(e.name.toLowerCase());
            if (!e.path.matches("/[\\w\\-./{}?~%:@]*")) {
                return e.name + ": the path must start with / and hold no spaces (step 2).";
            }
            try {
                JsonShape.of(e.requestSample);
                JsonShape.of(e.responseSample);
            } catch (IllegalArgumentException ex) {
                return e.name + ": " + ex.getMessage() + " (step 2).";
            }
            if (e.listPath != null && e.record() == null) {
                return e.name + ": the answer has no list of records at \"" + (e.listPath.isEmpty() ? "the top" : e.listPath)
                        + "\"; choose where the records are, or " + NOT_LIST + " (step 2).";
            }
            for (ApiSpec.Mapping m : e.mappings) {
                if (m.model.isEmpty()) {
                    continue;
                }
                List<String> cols = models.getOrDefault(m.model, List.of());
                for (String c : m.fields.values()) {
                    if (!cols.isEmpty() && !cols.contains(c)) {
                        return e.name + ": " + m.model + " has no column " + c + " (step 3).";
                    }
                }
                if (m.fields.isEmpty()) {
                    return e.name + ": choose at least one column for " + m.model + ", or remove the link (step 3).";
                }
            }
        }
        return "";
    }

    /** The files and pages the spec makes, for step 4. */
    static String summary(ApiSpec s) {
        StringBuilder b = new StringBuilder();
        b.append(s.folder()).append("/").append(s.clientClass()).append(".php\n");
        for (ApiSpec.Endpoint e : s.endpoints) {
            b.append("    ").append(e.name).append("()   ").append(e.method).append(" ").append(e.path).append(e.returnsList() ? "  -> a list" : "")
                    .append("\n");
            for (ApiSpec.Mapping m : e.mappings) {
                if (!m.model.isEmpty()) {
                    b.append("        ").append(m.sends() ? "sends " + m.model + " records" : "").append(m.direction.equals("both") ? ", " : "")
                            .append(m.receives() ? "saves into " + m.model + (m.modelKey.isEmpty() ? "" : " (key " + m.apiKey + " = " + m.modelKey + ")") : "")
                            .append("\n");
                }
            }
        }
        b.append(s.folder()).append("/Data/   the data classes\n");
        b.append("config/services.php ('").append(s.configKey()).append("'), .env and .env.example (").append(s.envPrefix()).append("_*)\n");
        if (s.pages) {
            b.append("app/Http/Controllers/").append(s.controllerClass()).append(".php, routes/web.php, resources/views/").append(s.slug())
                    .append("/   pages at /").append(s.slug()).append(s.middleware.isBlank() ? "" : " (" + s.middleware + ")").append("\n");
        }
        if (s.tests) {
            b.append("tests/Feature/").append(s.name).append("ApiTest.php\n");
        }
        b.append(ApiSpec.file(s.name)).append("   to open this API again (no secrets)\n");
        return b.toString();
    }

    private static ApiSpec newSpec(boolean auth) {
        ApiSpec s = new ApiSpec();
        s.middleware = auth ? "auth" : "";
        return s;
    }

    /** The fields of an endpoint a model column can take: of the request (send) or of a record of the answer. */
    static List<String> fieldsFor(ApiSpec.Endpoint e, String direction) {
        try {
            JsonShape.Node n = direction.equals("send") ? e.request() : e.record();
            if (direction.equals("both") && n == null) {
                n = e.request();
            }
            return n == null || !n.isObject() ? List.of() : ApiDtoWriter.mappable(n);
        } catch (IllegalArgumentException ex) {
            return List.of();
        }
    }

    private static String[] withNone(List<String> l) {
        List<String> out = new ArrayList<>();
        out.add(NONE);
        out.addAll(l);
        return out.toArray(new String[0]);
    }

    /** An endpoint name not used by another endpoint. */
    static String unique(ApiSpec s, String base, ApiSpec.Endpoint self) {
        String n = base;
        for (int i = 2; ; i++) {
            String c = n;
            if (s.endpoints.stream().noneMatch(e -> e != self && e.name.equalsIgnoreCase(c))) {
                return n;
            }
            n = base + i;
        }
    }

    /** One endpoint as a spec text (for Copy). */
    private static String wrap(ApiSpec.Endpoint e) {
        ApiSpec s = new ApiSpec();
        s.name = "Copy";
        s.endpoints.add(e);
        return s.toJson();
    }

    private static CurlImport.Result askCurl() {
        JTextArea area = new JTextArea(10, 70);
        area.setLineWrap(true);
        JPanel p = new JPanel(new BorderLayout(0, 6));
        p.add(new JLabel("<html>Paste a curl command (from the API's documentation, Postman, or a browser's <i>Copy as cURL</i>).<br>"
                + "Its URL, method, headers, sign-in and JSON body fill the API and a new endpoint.</html>"), BorderLayout.NORTH);
        p.add(new JScrollPane(area), BorderLayout.CENTER);
        while (true) {
            if (DialogDisplayer.getDefault().notify(new DialogDescriptor(p, "Import a cURL command")) != DialogDescriptor.OK_OPTION) {
                return null;
            }
            try {
                return CurlImport.parse(area.getText());
            } catch (IllegalArgumentException ex) {
                DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(ex.getMessage(), NotifyDescriptor.WARNING_MESSAGE));
            }
        }
    }

    // ---------------------------------------------------------------- small helpers

    private static JPanel step(String title, String help, JComponent body) {
        JPanel p = new JPanel(new BorderLayout(0, 8));
        p.add(new JLabel("<html><b style='font-size: 1.1em'>" + title + "</b><br>" + help + "</html>"), BorderLayout.NORTH);
        p.add(body, BorderLayout.CENTER);
        return p;
    }

    private static JPanel form() {
        JPanel p = new JPanel(new GridBagLayout());
        p.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        return p;
    }

    private static int row(JPanel p, int y, String label, JComponent c) {
        GridBagConstraints g = new GridBagConstraints();
        g.insets = new Insets(3, 4, 3, 4);
        g.anchor = GridBagConstraints.NORTHWEST;
        g.gridy = y;
        g.gridx = 0;
        p.add(new JLabel(label), g);
        g.gridx = 1;
        g.weightx = 1;
        g.fill = c instanceof JScrollPane ? GridBagConstraints.BOTH : GridBagConstraints.HORIZONTAL;
        g.weighty = c instanceof JScrollPane ? 1 : 0;
        p.add(c, g);
        return y + 1;
    }

    private static JPanel flow(JComponent... parts) {
        JPanel r = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        for (JComponent c : parts) {
            r.add(c);
        }
        return r;
    }

    private static JLabel note(String text) {
        JLabel l = new JLabel("<html><small>" + RadResultsWindow.esc(text) + "</small></html>");
        return l;
    }

    private static JTextArea jsonArea() {
        JTextArea a = new JTextArea(9, 50);
        a.setFont(new Font(Font.MONOSPACED, Font.PLAIN, a.getFont().getSize()));
        a.setTabSize(2);
        return a;
    }

    /** A document listener that runs the same thing for every change. */
    static final class Changed implements DocumentListener {
        private final Runnable r;

        Changed(Runnable r) {
            this.r = r;
        }

        @Override
        public void insertUpdate(DocumentEvent e) {
            r.run();
        }

        @Override
        public void removeUpdate(DocumentEvent e) {
            r.run();
        }

        @Override
        public void changedUpdate(DocumentEvent e) {
            r.run();
        }
    }
}
