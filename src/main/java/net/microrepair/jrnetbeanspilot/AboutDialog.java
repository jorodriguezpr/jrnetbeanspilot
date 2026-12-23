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

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.net.URL;
import javax.swing.JButton;
import javax.swing.JEditorPane;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;
import javax.swing.event.HyperlinkEvent;
import javax.swing.text.html.HTMLEditorKit;
import org.openide.DialogDescriptor;
import org.openide.DialogDisplayer;
import org.openide.awt.HtmlBrowser;

/**
 * Tools &gt; Copilot App &gt; About JR NetBeans Pilot: the plugin's version, developer, license and third-party
 * software, and the versions and settings in use (with a button that copies them, for a support request).
 */
public final class AboutDialog {

    /** The plugin's version (the same as in pom.xml: a test checks it). */
    public static final String VERSION = "0.10.0";
    public static final String PROJECT_URL = "https://github.com/jorodriguezpr/jrnetbeanspilot";

    private AboutDialog() {
    }

    /** Plain-text facts for a support request: versions and settings (no keys, no personal data). */
    public static String facts() {
        StringBuilder b = new StringBuilder();
        b.append("JR NetBeans Pilot ").append(VERSION).append('\n');
        b.append("NetBeans: ").append(netbeans()).append('\n');
        b.append("Java: ").append(System.getProperty("java.version")).append(" (")
                .append(System.getProperty("java.vendor")).append(")\n");
        b.append("OS: ").append(System.getProperty("os.name")).append(' ').append(System.getProperty("os.version"))
                .append(" (").append(System.getProperty("os.arch")).append(")\n");
        try {
            b.append("Copilot: ").append(Settings.copilotEnabled() ? "on" : "off").append('\n');
            b.append("Privacy filter: ").append(Settings.privacyFilter()).append('\n');
            b.append("Laravel names in the editor: ").append(Settings.laravelEditor() ? "on" : "off").append('\n');
        } catch (RuntimeException ex) {
            b.append("Settings: ").append(ex.getMessage()).append('\n');
        }
        return b.toString();
    }

    private static String netbeans() {
        String v = System.getProperty("netbeans.productversion");
        if (v == null || v.isEmpty()) {
            v = System.getProperty("netbeans.buildnumber", "unknown");
        }
        return v;
    }

    static String html() {
        String esc = facts().replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\n", "<br>");
        return "<html><body style='font-family: sans-serif; font-size: 11pt; margin: 10px'>"
                + "<h2 style='color: #1f4e79; margin-bottom: 2px'>JR NetBeans Pilot " + VERSION + "</h2>"
                + "<p>A NetBeans plugin that works with the Microsoft Copilot app for Windows: ask and insert code, the "
                + "Copilot Agent window that reads and writes project files after a review, Laravel Tools that need no "
                + "AI (experts, generators, the Visual Builder, Duplicate a Tab / Page, Form from PDF/DOCX, Laravel "
                + "Docs offline, tests), and a privacy filter.</p>"
                + "<p><b>Developer:</b> Jose Rodriguez Arroyo<br>"
                + "<b>Web:</b> <a href='https://microrepair.net'>https://microrepair.net</a><br>"
                + "<b>GitHub:</b> <a href='https://github.com/jorodriguezpr'>https://github.com/jorodriguezpr</a><br>"
                + "<b>Project:</b> <a href='" + PROJECT_URL + "'>" + PROJECT_URL + "</a></p>"
                + "<p><b>License:</b> Copyright 2026 Jose Rodriguez Arroyo. Licensed under the Apache License, Version "
                + "2.0 (<a href='https://www.apache.org/licenses/LICENSE-2.0'>apache.org/licenses/LICENSE-2.0</a>).</p>"
                + "<p><b>Third-party software:</b> Apache PDFBox, FontBox, PDFBox-IO and Apache Commons Logging (Apache "
                + "License 2.0), included.</p>"
                + "<p style='color: #666666'>Microsoft and Copilot are trademarks of Microsoft Corporation; Laravel and "
                + "NetBeans are trademarks of their owners. This plugin is not made or endorsed by them.</p>"
                + "<p><b>This installation</b><br><span style='font-family: monospace'>" + esc + "</span></p>"
                + "</body></html>";
    }

    public static void show() {
        if (!SwingUtilities.isEventDispatchThread()) {
            SwingUtilities.invokeLater(AboutDialog::show);
            return;
        }
        JEditorPane p = new JEditorPane();
        p.setEditable(false);
        p.setEditorKit(new HTMLEditorKit());
        p.setBackground(Color.WHITE);
        p.setText(html());
        p.setCaretPosition(0);
        p.addHyperlinkListener(e -> {
            if (e.getEventType() == HyperlinkEvent.EventType.ACTIVATED && e.getURL() != null) {
                HtmlBrowser.URLDisplayer.getDefault().showURL(e.getURL());
            }
        });
        JScrollPane sp = new JScrollPane(p);
        sp.setPreferredSize(new Dimension(620, 500));
        JButton copy = new JButton("Copy details");
        copy.setToolTipText("Copy the versions and settings above, for a support request");
        copy.addActionListener(e -> Toolkit.getDefaultToolkit().getSystemClipboard()
                .setContents(new StringSelection(facts()), null));
        JButton site = new JButton("Project page");
        site.addActionListener(e -> {
            try {
                HtmlBrowser.URLDisplayer.getDefault().showURL(new URL(PROJECT_URL));
            } catch (java.net.MalformedURLException ex) {
                // the address is fixed
            }
        });
        DialogDescriptor dd = new DialogDescriptor(sp, "About JR NetBeans Pilot", true,
                new Object[] {copy, site, DialogDescriptor.CLOSED_OPTION}, DialogDescriptor.CLOSED_OPTION,
                DialogDescriptor.DEFAULT_ALIGN, null, null);
        dd.setClosingOptions(new Object[] {DialogDescriptor.CLOSED_OPTION});
        DialogDisplayer.getDefault().notify(dd);
    }
}
