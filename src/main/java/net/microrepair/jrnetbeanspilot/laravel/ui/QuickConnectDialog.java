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
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JRadioButton;
import javax.swing.JScrollPane;
import javax.swing.JSpinner;
import javax.swing.JSplitPane;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingWorker;
import javax.swing.table.DefaultTableModel;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiDtoWriter;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiSpec;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.ApiTry;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.ControllerApiWriter;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.JsonShape;
import net.microrepair.jrnetbeanspilot.laravel.apiclient.QuickConnect;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.NotifyDescriptor;

/**
 * 0.14.0: "Quick connect to an API" in one screen: the URL, the sign-in, headers, query and body; Connect calls the
 * API now and shows its answer (status, time, headers, JSON, the fields it found); then the code is made from that
 * answer: the API client and its data classes, a function in a new or an existing controller with its route, and
 * optionally a NEW model (migration + class) or an existing model that saves the answer. Only the answer's shape is
 * kept (harmless values) unless "keep the real values" is ticked.
 */
final class QuickConnectDialog {

    /** What to make. */
    static final class Result {
        ApiSpec spec;
        String endpoint;
        final ControllerApiWriter.Target target = new ControllerApiWriter.Target();
        /** none, new, existing */
        String model = "none";
        String newModel = "";
        String newKey = "";
        /** Open the full wizard with this spec instead of making the code now. */
        boolean wizard;
    }

    private static final String[] AUTH = {"none", "bearer", "basic", "header", "query", "oauth2"};
    private static final String[] AUTH_LABELS = {"No sign-in", "Bearer token", "User and password (Basic)", "API key in a header",
        "API key in the query", "OAuth2 client credentials"};
    private static final String ONE = "(the answer is one record)";
    private static final String LIST = "(the answer is the list)";
    private static final String NO_ROUTE = "No route (only the function)";

    private QuickConnectDialog() {
    }

    /** Shows the dialog (EDT). Returns what to make, or null. */
    static Result show(Map<String, ApiSpec> saved, Map<String, List<String>> models, List<String> controllers, boolean apiRoutes,
            boolean auth) {
        // ---------------------------------------------------------- the request
        JComboBox<String> method = new JComboBox<>(new String[] {"GET", "POST", "PUT", "PATCH", "DELETE"});
        JTextField url = new JTextField(54);
        url.setToolTipText("The whole URL, as in the API's documentation: https://api.example.com/v1/invoices?status=open");
        JButton connect = new JButton("Connect");
        JComboBox<String> authType = new JComboBox<>(AUTH_LABELS);
        JPasswordField token = new JPasswordField(28);
        JTextField user = new JTextField(14);
        JPasswordField password = new JPasswordField(14);
        JTextField keyName = new JTextField(12);
        JTextField tokenUrl = new JTextField(28);
        JTextField clientId = new JTextField(16);
        JPasswordField clientSecret = new JPasswordField(16);
        JTextField scope = new JTextField(10);
        JPanel authBox = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        Runnable authShown = () -> {
            authBox.removeAll();
            switch (AUTH[authType.getSelectedIndex()]) {
                case "bearer":
                    authBox.add(new JLabel("Token:"));
                    authBox.add(token);
                    break;
                case "basic":
                    authBox.add(new JLabel("User:"));
                    authBox.add(user);
                    authBox.add(new JLabel("Password:"));
                    authBox.add(password);
                    break;
                case "header":
                case "query":
                    authBox.add(new JLabel(authType.getSelectedIndex() == 3 ? "Header:" : "Parameter:"));
                    if (keyName.getText().isBlank()) {
                        keyName.setText(authType.getSelectedIndex() == 3 ? "X-API-Key" : "api_key");
                    }
                    authBox.add(keyName);
                    authBox.add(new JLabel("Key:"));
                    authBox.add(token);
                    break;
                case "oauth2":
                    authBox.add(new JLabel("Token URL:"));
                    authBox.add(tokenUrl);
                    authBox.add(new JLabel("Client id:"));
                    authBox.add(clientId);
                    authBox.add(new JLabel("Secret:"));
                    authBox.add(clientSecret);
                    authBox.add(new JLabel("Scope:"));
                    authBox.add(scope);
                    break;
                default:
            }
            authBox.revalidate();
            authBox.repaint();
        };
        authType.addActionListener(ev -> authShown.run());
        DefaultTableModel headerRows = pairs();
        DefaultTableModel queryRows = pairs();
        JTable headerTable = table(headerRows);
        JTable queryTable = table(queryRows);
        JTextArea body = mono(5, 50);
        body.setToolTipText("The JSON the API receives (POST, PUT, PATCH)");
        JCheckBox selfSigned = new JCheckBox("Accept certificates that are not public (self-signed, company CA)");
        JTextField proxy = new JTextField(16);
        JSpinner timeout = new JSpinner(new SpinnerNumberModel(15, 1, 600, 1));
        Runnable bodyShown = () -> body.setEnabled(String.valueOf(method.getSelectedItem()).matches("POST|PUT|PATCH"));
        method.addActionListener(ev -> bodyShown.run());
        bodyShown.run();

        // ---------------------------------------------------------- the answer
        JLabel status = new JLabel("Type the URL and the sign-in, then Connect. (Or paste a sample answer below.)");
        JTextArea answer = mono(14, 60);
        JTextArea answerHeaders = mono(14, 60);
        answerHeaders.setEditable(false);
        DefaultTableModel fieldRows = new DefaultTableModel(new Object[] {"Field", "Type", "Can be null"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) {
                return false;
            }
        };
        JComboBox<String> listAt = new JComboBox<>();
        JTabbedPane answerTabs = new JTabbedPane();
        answerTabs.addTab("Body", new JScrollPane(answer));
        answerTabs.addTab("Headers", new JScrollPane(answerHeaders));
        answerTabs.addTab("Fields found", new JScrollPane(new JTable(fieldRows)));

        // ---------------------------------------------------------- what to make
        JTextField apiName = new JTextField(14);
        JTextField fnName = new JTextField(16);
        JRadioButton newCtl = new JRadioButton("A new controller:", true);
        JRadioButton oldCtl = new JRadioButton("An existing controller:");
        ButtonGroup ctlGroup = new ButtonGroup();
        ctlGroup.add(newCtl);
        ctlGroup.add(oldCtl);
        JTextField newCtlName = new JTextField(18);
        JComboBox<String> oldCtlName = new JComboBox<>(controllers.toArray(new String[0]));
        oldCtl.setEnabled(!controllers.isEmpty());
        oldCtlName.setEnabled(false);
        newCtl.addActionListener(ev -> {
            newCtlName.setEnabled(true);
            oldCtlName.setEnabled(false);
        });
        oldCtl.addActionListener(ev -> {
            newCtlName.setEnabled(false);
            oldCtlName.setEnabled(true);
        });
        JComboBox<String> routeFile = new JComboBox<>(new String[] {"routes/web.php", "routes/api.php", NO_ROUTE});
        if (apiRoutes) {
            routeFile.setSelectedIndex(1);
        }
        JTextField routeUrl = new JTextField(24);
        JTextField middleware = new JTextField(auth && !apiRoutes ? "auth" : "", 10);
        routeFile.addActionListener(ev -> {
            routeUrl.setEnabled(routeFile.getSelectedIndex() < 2);
            middleware.setEnabled(routeFile.getSelectedIndex() < 2);
            if (routeFile.getSelectedIndex() == 1 && middleware.getText().strip().equals("auth")) {
                middleware.setText("");
            }
        });
        JRadioButton noModel = new JRadioButton("Nothing (the function answers the JSON; data classes only)", true);
        JRadioButton newModel = new JRadioButton("A new model:");
        JRadioButton oldModel = new JRadioButton("An existing model:");
        ButtonGroup modelGroup = new ButtonGroup();
        modelGroup.add(noModel);
        modelGroup.add(newModel);
        modelGroup.add(oldModel);
        JTextField newModelName = new JTextField(14);
        JComboBox<String> newKey = new JComboBox<>();
        JComboBox<String> oldModelName = new JComboBox<>(models.keySet().toArray(new String[0]));
        oldModel.setEnabled(!models.isEmpty());
        JCheckBox keepReal = new JCheckBox("Keep the real values of the answer in the sample (off: only its shape, with harmless values)");
        JCheckBox tests = new JCheckBox("Feature tests (Http::fake, the API is not called)", true);
        JLabel hint = new JLabel(" ");

        // names follow the URL
        boolean[] typedName = {false, false, false, false};
        Runnable suggest = () -> {
            QuickConnect.Parts parts;
            try {
                parts = QuickConnect.split(url.getText());
            } catch (IllegalArgumentException ex) {
                return;
            }
            Map<String, String> vals = new LinkedHashMap<>();
            String path = QuickConnect.paramPath(parts.path, vals);
            String api = QuickConnect.apiName(parts.base);
            for (ApiSpec sp : saved.values()) {
                if (sp.baseUrl.replaceAll("/+$", "").equalsIgnoreCase(parts.base)) {
                    api = sp.name;
                }
            }
            if (!typedName[0]) {
                apiName.setText(api);
            }
            if (!typedName[1]) {
                fnName.setText(ApiSpec.suggestName(String.valueOf(method.getSelectedItem()), path));
            }
            if (!typedName[2]) {
                newCtlName.setText(ApiSpec.studly(apiName.getText()) + "ApiController");
            }
            if (!typedName[3]) {
                routeUrl.setText("/" + net.microrepair.jrnetbeanspilot.laravel.expert.Inflector.kebab(ApiSpec.studly(apiName.getText()))
                        + (path.equals("/") ? "" : path));
            }
        };
        url.getDocument().addDocumentListener(new ApiClientWizard.Changed(suggest));
        method.addActionListener(ev -> suggest.run());
        apiName.getDocument().addDocumentListener(new ApiClientWizard.Changed(() -> {
            if (apiName.hasFocus()) {
                typedName[0] = true;
            }
            if (!typedName[2]) {
                newCtlName.setText(ApiSpec.studly(apiName.getText()) + "ApiController");
            }
        }));
        fnName.getDocument().addDocumentListener(new ApiClientWizard.Changed(() -> typedName[1] |= fnName.hasFocus()));
        newCtlName.getDocument().addDocumentListener(new ApiClientWizard.Changed(() -> typedName[2] |= newCtlName.hasFocus()));
        routeUrl.getDocument().addDocumentListener(new ApiClientWizard.Changed(() -> typedName[3] |= routeUrl.hasFocus()));

        // the answer's shape: fields, where the records are, the key of a new model
        Runnable shape = () -> {
            fieldRows.setRowCount(0);
            String chosen = String.valueOf(listAt.getSelectedItem());
            listAt.removeAllItems();
            newKey.removeAllItems();
            JsonShape.Node n;
            try {
                n = JsonShape.of(answer.getText());
            } catch (IllegalArgumentException ex) {
                hint.setText("<html><font color='#C07A00'>The answer is not JSON: " + RadResultsWindow.esc(ex.getMessage()) + "</font></html>");
                return;
            }
            if (n == null) {
                return;
            }
            listAt.addItem(ONE);
            listAt.addItem(LIST);
            if (n.isObject()) {
                for (Map.Entry<String, JsonShape.Node> f : n.fields.entrySet()) {
                    if (f.getValue().isListOfObjects()) {
                        listAt.addItem(f.getKey());
                    }
                }
            }
            String found = JsonShape.listPath(n);
            listAt.setSelectedItem(found == null ? ONE : found.isEmpty() ? LIST : found);
            if (chosen != null && !chosen.equals("null") && ((javax.swing.DefaultComboBoxModel<String>) listAt.getModel()).getIndexOf(chosen) >= 0) {
                listAt.setSelectedItem(chosen);
            }
            for (JsonShape.Field f : JsonShape.leaves(n, 4)) {
                fieldRows.addRow(new Object[] {f.path, f.node.type + (f.node.format.isEmpty() ? "" : " (" + f.node.format + ")"),
                        f.node.nullable ? "yes" : ""});
            }
            hint.setText(" ");
        };
        Runnable keys = () -> {
            newKey.removeAllItems();
            JsonShape.Node rec = record(answer.getText(), String.valueOf(listAt.getSelectedItem()));
            newKey.addItem("(none)");
            if (rec != null && rec.isObject()) {
                for (Map.Entry<String, JsonShape.Node> f : rec.fields.entrySet()) {
                    if (f.getValue().isScalar()) {
                        newKey.addItem(f.getKey());
                    }
                }
                if (rec.fields.containsKey("id")) {
                    newKey.setSelectedItem("id");
                }
                if (newModelName.getText().isBlank()) {
                    Map<String, String> v = new LinkedHashMap<>();
                    try {
                        ApiSpec.Endpoint tmp = new ApiSpec.Endpoint();
                        tmp.path = QuickConnect.paramPath(QuickConnect.split(url.getText()).path, v);
                        newModelName.setText(tmp.resource());
                    } catch (IllegalArgumentException ex) {
                        newModelName.setText("Record");
                    }
                }
            }
        };
        answer.getDocument().addDocumentListener(new ApiClientWizard.Changed(() -> {
            shape.run();
            keys.run();
        }));
        listAt.addActionListener(ev -> keys.run());

        // ---------------------------------------------------------- Connect
        connect.addActionListener(ev -> {
            ApiSpec tmp;
            ApiSpec.Endpoint e;
            Map<String, String> vals = new LinkedHashMap<>();
            try {
                tmp = specOf(url, method, authType, token, user, password, keyName, tokenUrl, clientId, clientSecret, scope, headerRows,
                        queryRows, selfSigned, proxy, timeout, hint);
                e = endpointOf(url, method, queryRows, body, vals);
                e.requestSample = body.isEnabled() ? body.getText() : "";
            } catch (IllegalArgumentException ex) {
                status.setText("<html><font color='#D32F2F'>" + RadResultsWindow.esc(ex.getMessage()) + "</font></html>");
                return;
            }
            connect.setEnabled(false);
            status.setText("Calling " + ApiTry.url(tmp, e, vals).replaceAll("([?&](?:api_key|key|token|access_token)=)[^&]*", "$1***") + " ...");
            new SwingWorker<ApiTry.Answer, Void>() {
                @Override
                protected ApiTry.Answer doInBackground() throws Exception {
                    return ApiTry.call(tmp, e, vals);
                }

                @Override
                protected void done() {
                    connect.setEnabled(true);
                    try {
                        ApiTry.Answer a = get();
                        String size = a.body.length() < 2048 ? a.body.length() + " bytes" : (a.body.length() / 1024) + " KB";
                        String color = a.status < 300 ? "#2E7D32" : a.status < 500 ? "#C07A00" : "#D32F2F";
                        status.setText("<html><b><font color='" + color + "'>" + a.status + "</font></b> &nbsp; " + a.ms + " ms &nbsp; "
                                + size + (a.json() ? "" : " &nbsp; (not JSON: " + RadResultsWindow.esc(a.contentType) + ")")
                                + (a.status >= 300 ? " &nbsp; the API answered an error: check the URL and the sign-in" : "") + "</html>");
                        String text = a.json() ? safePretty(a.body) : a.body;
                        answer.setText(text.length() > 400_000 ? text.substring(0, 400_000) : text);
                        answer.setCaretPosition(0);
                        answerHeaders.setText(QuickConnect.headers(a.headers));
                        answerHeaders.setCaretPosition(0);
                        answerTabs.setSelectedIndex(a.json() ? 0 : 1);
                    } catch (java.util.concurrent.ExecutionException ex) {
                        Throwable c = ex.getCause() == null ? ex : ex.getCause();
                        status.setText("<html><font color='#D32F2F'>Could not reach the API: " + RadResultsWindow.esc(String.valueOf(
                                c.getMessage() == null ? c.getClass().getSimpleName() : c.getMessage())) + "</font></html>");
                    } catch (InterruptedException ex) {
                        Thread.currentThread().interrupt();
                    }
                }
            }.execute();
        });

        // ---------------------------------------------------------- layout
        JPanel req = new JPanel(new GridBagLayout());
        int y = 0;
        y = row(req, y, "Request:", flow(method, url, connect));
        y = row(req, y, "Sign-in:", flow(authType, authBox));
        JPanel tables = new JPanel(new java.awt.GridLayout(1, 3, 8, 0));
        tables.add(titled("Headers (no secrets: use Sign-in)", headerTable, headerRows));
        tables.add(titled("Query parameters", queryTable, queryRows));
        JScrollPane bodyScroll = new JScrollPane(body);
        bodyScroll.setBorder(BorderFactory.createTitledBorder("Body (JSON) for POST, PUT, PATCH"));
        tables.add(bodyScroll);
        tables.setPreferredSize(new Dimension(900, 120));
        y = row(req, y, "", tables);
        y = row(req, y, "", flow(selfSigned, new JLabel("Proxy:"), proxy, new JLabel("Timeout (s):"), timeout));

        JPanel ans = new JPanel(new BorderLayout(0, 4));
        JPanel ansTop = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        ansTop.add(status);
        ans.add(ansTop, BorderLayout.NORTH);
        ans.add(answerTabs, BorderLayout.CENTER);
        ans.add(flow(new JLabel("The records are in:"), listAt, hint), BorderLayout.SOUTH);
        ans.setBorder(BorderFactory.createTitledBorder("The answer"));

        JPanel make = new JPanel(new GridBagLayout());
        y = 0;
        y = row(make, y, "API name:", flow(apiName, new JLabel("Function:"), fnName, note("camelCase, the function of the controller")));
        y = row(make, y, "Put it in:", flow(newCtl, newCtlName, oldCtl, oldCtlName));
        y = row(make, y, "Route:", flow(routeFile, new JLabel("URL:"), routeUrl, new JLabel("Middleware:"), middleware));
        y = row(make, y, "Save the answer in:", flow(noModel));
        y = row(make, y, "", flow(newModel, newModelName, new JLabel("found again by the field:"), newKey, note("migration + model, JSON columns for objects and lists")));
        y = row(make, y, "", flow(oldModel, oldModelName, note("fields are matched to its columns by name")));
        y = row(make, y, "", flow(keepReal));
        row(make, y, "", flow(tests));
        make.setBorder(BorderFactory.createTitledBorder("Make the code from the answer"));

        JPanel top = new JPanel(new BorderLayout());
        top.add(req, BorderLayout.CENTER);
        top.setBorder(BorderFactory.createTitledBorder("Call the API"));
        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, ans, make);
        split.setResizeWeight(0.6);
        JPanel root = new JPanel(new BorderLayout(0, 6));
        root.add(top, BorderLayout.NORTH);
        root.add(split, BorderLayout.CENTER);
        root.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));
        root.setPreferredSize(new Dimension(1120, 820));
        authShown.run();

        JButton makeIt = new JButton("Make the code");
        JButton wizard = new JButton("Open in the full wizard");
        JButton cancel = new JButton("Cancel");
        Object[] options = {makeIt, wizard, cancel};
        while (true) {
            DialogDescriptor dd = new DialogDescriptor(root, "Quick connect to an API", true, options, makeIt, DialogDescriptor.DEFAULT_ALIGN,
                    null, null);
            dd.setClosingOptions(options);
            Object chosen = DialogDisplayer.getDefault().notify(dd);
            if (chosen != makeIt && chosen != wizard) {
                return null;
            }
            try {
                Result r = new Result();
                r.wizard = chosen == wizard;
                String name = ApiSpec.studly(apiName.getText());
                if (name.isEmpty()) {
                    throw new IllegalArgumentException("Give the API a name.");
                }
                ApiSpec s = saved.containsKey(name) ? ApiSpec.fromJson(saved.get(name).toJson()) : new ApiSpec();
                boolean fresh = !saved.containsKey(name);
                ApiSpec typed = specOf(url, method, authType, token, user, password, keyName, tokenUrl, clientId, clientSecret, scope,
                        headerRows, queryRows, selfSigned, proxy, timeout, hint);
                s.name = name;
                s.baseUrl = typed.baseUrl;
                s.allowSelfSigned = typed.allowSelfSigned;
                s.proxy = typed.proxy;
                s.timeout = typed.timeout;
                copyAuth(typed.auth, s.auth);
                s.headers.putAll(typed.headers);
                if (fresh) {
                    s.pages = false;
                    s.sync = false;
                    s.middleware = middleware.getText().strip();
                }
                s.tests = tests.isSelected();
                Map<String, String> vals = new LinkedHashMap<>();
                ApiSpec.Endpoint e = endpointOf(url, method, queryRows, body, vals);
                e.name = fnName.getText().strip();
                if (!e.name.matches("[a-z][A-Za-z0-9]*")) {
                    throw new IllegalArgumentException("The function name must be camelCase, such as listInvoices.");
                }
                String raw = answer.getText().strip();
                if (raw.isEmpty() && !r.wizard) {
                    throw new IllegalArgumentException("Connect first (or paste a sample answer): the code is made from the answer.");
                }
                if (!raw.isEmpty()) {
                    JsonShape.of(raw);   // the place of a mistake when it is not JSON
                }
                e.responseSample = keepReal.isSelected() ? raw : QuickConnect.safeSample(raw);
                String reqBody = body.isEnabled() ? body.getText().strip() : "";
                e.requestSample = reqBody.isEmpty() || keepReal.isSelected() ? reqBody : QuickConnect.safeSample(reqBody);
                String at = String.valueOf(listAt.getSelectedItem());
                e.listPath = raw.isEmpty() || at.equals(ONE) || at.equals("null") ? null : at.equals(LIST) ? "" : at;
                // the model that saves the answer
                if (newModel.isSelected() || oldModel.isSelected()) {
                    if (e.record() == null) {
                        throw new IllegalArgumentException("The answer has no record to save: choose where the records are, or save nothing.");
                    }
                }
                if (newModel.isSelected()) {
                    r.model = "new";
                    r.newModel = newModelName.getText().strip();
                    r.newKey = newKey.getSelectedIndex() <= 0 ? "" : String.valueOf(newKey.getSelectedItem());
                    if (!r.newModel.matches("[A-Z][A-Za-z0-9]*")) {
                        throw new IllegalArgumentException("The new model's name must be StudlyCase, such as Invoice.");
                    }
                    if (models.containsKey(r.newModel)) {
                        throw new IllegalArgumentException("The model " + r.newModel + " is already there: choose \"An existing model\" or another name.");
                    }
                } else if (oldModel.isSelected()) {
                    r.model = "existing";
                    String m = String.valueOf(oldModelName.getSelectedItem());
                    List<String> cols = models.getOrDefault(m, List.of());
                    ApiSpec.Mapping mp = new ApiSpec.Mapping();
                    mp.model = m;
                    mp.direction = "receive";
                    List<String> apiFields = ApiDtoWriter.mappable(e.record());
                    mp.fields.putAll(ApiSpec.autoMap(apiFields, cols));
                    if (mp.fields.isEmpty()) {
                        throw new IllegalArgumentException("No field of the answer matches a column of " + m + " by name: use the full wizard to match them.");
                    }
                    for (String k : new String[] {"id", "uuid", "code", "number"}) {
                        if (mp.apiKey.isEmpty() && mp.fields.containsKey(k)) {
                            mp.apiKey = k;
                            mp.modelKey = mp.fields.get(k);
                        }
                    }
                    e.mappings.add(mp);
                }
                QuickConnect.putEndpoint(s, e);
                r.spec = s;
                r.endpoint = e.name;
                r.target.controller = newCtl.isSelected() ? newCtlName.getText().strip() : String.valueOf(oldCtlName.getSelectedItem());
                if (!r.wizard && !r.target.controller.matches("(?:[A-Z]\\w*/)*[A-Z]\\w*")) {
                    throw new IllegalArgumentException("The controller must be a class name such as BillingApiController (or Api/BillingApiController).");
                }
                r.target.routeFile = routeFile.getSelectedIndex() == 0 ? "web" : routeFile.getSelectedIndex() == 1 ? "api" : "none";
                r.target.url = routeUrl.getText().strip();
                if (!r.target.routeFile.equals("none") && !r.target.url.startsWith("/")) {
                    throw new IllegalArgumentException("The route URL must start with /");
                }
                r.target.middleware = middleware.getText().strip();
                r.target.save = !r.model.equals("none");
                return r;
            } catch (IllegalArgumentException ex) {
                DialogDisplayer.getDefault().notify(new NotifyDescriptor.Message(ex.getMessage(), NotifyDescriptor.WARNING_MESSAGE));
            }
        }
    }

    private static void copyAuth(ApiSpec.Auth from, ApiSpec.Auth to) {
        to.type = from.type;
        to.keyName = from.keyName;
        to.tokenUrl = from.tokenUrl;
        to.scope = from.scope;
        to.token = from.token;
        to.user = from.user;
        to.password = from.password;
        to.clientId = from.clientId;
        to.clientSecret = from.clientSecret;
    }

    /** The record of an answer for where the records are. */
    private static JsonShape.Node record(String json, String at) {
        JsonShape.Node n;
        try {
            n = JsonShape.of(json);
        } catch (IllegalArgumentException ex) {
            return null;
        }
        if (n == null) {
            return null;
        }
        if (at == null || at.equals(ONE) || at.equals("null")) {
            return n.isObject() ? n : null;
        }
        JsonShape.Node list = at.equals(LIST) ? n : JsonShape.at(n, at);
        return list == null ? null : list.item;
    }

    private static String safePretty(String json) {
        try {
            return JsonShape.pretty(json);
        } catch (IllegalArgumentException ex) {
            return json;
        }
    }

    /** The API as typed (base URL, sign-in, headers, options); secrets in headers move to the sign-in. */
    private static ApiSpec specOf(JTextField url, JComboBox<String> method, JComboBox<String> authType, JPasswordField token, JTextField user,
            JPasswordField password, JTextField keyName, JTextField tokenUrl, JTextField clientId, JPasswordField clientSecret, JTextField scope,
            DefaultTableModel headerRows, DefaultTableModel queryRows, JCheckBox selfSigned, JTextField proxy, JSpinner timeout, JLabel hint) {
        QuickConnect.Parts parts = QuickConnect.split(url.getText());
        ApiSpec s = new ApiSpec();
        s.baseUrl = parts.base;
        s.auth.type = AUTH[authType.getSelectedIndex()];
        s.auth.token = new String(token.getPassword()).strip();
        s.auth.user = user.getText().strip();
        s.auth.password = new String(password.getPassword());
        s.auth.keyName = keyName.getText().strip();
        s.auth.tokenUrl = tokenUrl.getText().strip();
        s.auth.clientId = clientId.getText().strip();
        s.auth.clientSecret = new String(clientSecret.getPassword());
        s.auth.scope = scope.getText().strip();
        s.allowSelfSigned = selfSigned.isSelected();
        s.proxy = proxy.getText().strip();
        s.timeout = (Integer) timeout.getValue();
        if (s.auth.type.equals("oauth2") && !s.auth.tokenUrl.matches("(?i)https?://.+")) {
            throw new IllegalArgumentException("OAuth2 needs the token URL.");
        }
        for (int r = 0; r < headerRows.getRowCount(); r++) {
            String k = String.valueOf(headerRows.getValueAt(r, 0) == null ? "" : headerRows.getValueAt(r, 0)).strip();
            String v = String.valueOf(headerRows.getValueAt(r, 1) == null ? "" : headerRows.getValueAt(r, 1)).strip();
            if (k.isEmpty()) {
                continue;
            }
            if (!k.matches("[A-Za-z0-9!#$%&'*+.^_`|~-]+")) {
                throw new IllegalArgumentException("\"" + k + "\" is not a header name.");
            }
            String low = k.toLowerCase(Locale.ROOT);
            if (low.equals("authorization")) {
                // a secret never goes to the saved spec: it becomes the sign-in (and .env)
                if (v.regionMatches(true, 0, "Bearer ", 0, 7) && s.auth.type.equals("none")) {
                    s.auth.type = "bearer";
                    s.auth.token = v.substring(7).strip();
                    hint.setText("The Authorization header became the Bearer sign-in (its token goes to .env, not to the code).");
                }
                continue;
            }
            if (low.matches(".*(api-?key|token|secret|password).*")) {
                if (s.auth.type.equals("none")) {
                    s.auth.type = "header";
                    s.auth.keyName = k;
                    s.auth.token = v;
                    hint.setText("The " + k + " header became the sign-in (its value goes to .env, not to the code).");
                }
                continue;
            }
            if (low.equals("accept") || low.equals("content-type")) {
                continue;
            }
            s.headers.put(k, v);
        }
        return s;
    }

    /** The endpoint as typed: the path with its numbers as {params} (values in {@code vals}), the query. */
    private static ApiSpec.Endpoint endpointOf(JTextField url, JComboBox<String> method, DefaultTableModel queryRows, JTextArea body,
            Map<String, String> vals) {
        QuickConnect.Parts parts = QuickConnect.split(url.getText());
        ApiSpec.Endpoint e = new ApiSpec.Endpoint();
        e.method = String.valueOf(method.getSelectedItem());
        e.path = QuickConnect.paramPath(parts.path, vals);
        List<String> q = new ArrayList<>();
        if (!parts.query.isEmpty()) {
            q.add(parts.query);
        }
        for (int r = 0; r < queryRows.getRowCount(); r++) {
            String k = String.valueOf(queryRows.getValueAt(r, 0) == null ? "" : queryRows.getValueAt(r, 0)).strip();
            String v = String.valueOf(queryRows.getValueAt(r, 1) == null ? "" : queryRows.getValueAt(r, 1)).strip();
            if (!k.isEmpty()) {
                q.add(java.net.URLEncoder.encode(k, java.nio.charset.StandardCharsets.UTF_8) + "="
                        + java.net.URLEncoder.encode(v, java.nio.charset.StandardCharsets.UTF_8));
            }
        }
        e.query = String.join("&", q);
        e.name = ApiSpec.suggestName(e.method, e.path);
        return e;
    }

    // ---------------------------------------------------------------- small parts

    private static DefaultTableModel pairs() {
        DefaultTableModel m = new DefaultTableModel(new Object[] {"Name", "Value"}, 0);
        for (int k = 0; k < 4; k++) {
            m.addRow(new Object[] {"", ""});
        }
        return m;
    }

    private static JTable table(DefaultTableModel m) {
        JTable t = new JTable(m);
        t.putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);
        t.setFillsViewportHeight(true);
        return t;
    }

    private static JComponent titled(String title, JTable t, DefaultTableModel m) {
        JPanel p = new JPanel(new BorderLayout());
        p.add(new JScrollPane(t), BorderLayout.CENTER);
        JButton add = new JButton("+");
        add.setMargin(new Insets(0, 6, 0, 6));
        add.setToolTipText("Another row");
        add.addActionListener(ev -> m.addRow(new Object[] {"", ""}));
        p.add(add, BorderLayout.EAST);
        p.setBorder(BorderFactory.createTitledBorder(title));
        return p;
    }

    private static JTextArea mono(int rows, int cols) {
        JTextArea a = new JTextArea(rows, cols);
        a.setFont(new Font(Font.MONOSPACED, Font.PLAIN, a.getFont().getSize()));
        a.setTabSize(2);
        return a;
    }

    private static JPanel flow(JComponent... cs) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, 4, 0));
        for (JComponent c : cs) {
            p.add(c);
        }
        return p;
    }

    private static JLabel note(String text) {
        return new JLabel("<html><small>" + RadResultsWindow.esc(text) + "</small></html>");
    }

    private static int row(JPanel p, int y, String label, JComponent c) {
        GridBagConstraints a = new GridBagConstraints();
        a.gridx = 0;
        a.gridy = y;
        a.anchor = GridBagConstraints.NORTHWEST;
        a.insets = new Insets(3, 4, 3, 8);
        p.add(new JLabel(label), a);
        GridBagConstraints b = new GridBagConstraints();
        b.gridx = 1;
        b.gridy = y;
        b.weightx = 1;
        b.fill = GridBagConstraints.HORIZONTAL;
        b.anchor = GridBagConstraints.WEST;
        b.insets = new Insets(3, 0, 3, 4);
        p.add(c, b);
        return y + 1;
    }
}
