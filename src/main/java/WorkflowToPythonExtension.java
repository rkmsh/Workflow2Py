package burp;

import burp.api.montoya.BurpExtension;
import burp.api.montoya.MontoyaApi;
import burp.api.montoya.http.message.requests.HttpRequest;
import burp.api.montoya.ui.contextmenu.ContextMenuEvent;
import burp.api.montoya.ui.contextmenu.ContextMenuItemsProvider;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.datatransfer.StringSelection;
import java.awt.event.ActionEvent;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;

public class WorkflowToPythonExtension implements BurpExtension, ContextMenuItemsProvider {

    private MontoyaApi api;
    private JPanel mainPanel;

    private HttpRequest registerReq, loginReq, payloadReq, finalReq;
    private JTextArea pythonOutput;
    private JLabel regLabel, loginLabel, payloadLabel, finalLabel;

    @Override
    public void initialize(MontoyaApi api) {
        this.api = api;
        api.extension().setName("Workflow to Python Script");
        api.logging().logToOutput("Workflow to Python Extension loaded successfully!");
        api.userInterface().registerContextMenuItemsProvider(this);
        SwingUtilities.invokeLater(this::createUI);
    }

    private void createUI() {
        mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(new EmptyBorder(10, 10, 10, 10));

        JPanel topPanel = new JPanel(new GridLayout(2, 2, 10, 10));
        topPanel.setBorder(BorderFactory.createTitledBorder(
                "Workflow Steps (Right-click requests in Proxy/Repeater to assign)"));

        regLabel     = new JLabel("1. Register: [ Not Set ]");
        loginLabel   = new JLabel("2. Login: [ Not Set ]");
        payloadLabel = new JLabel("3. Payload: [ Not Set ]");
        finalLabel   = new JLabel("4. Final: [ Not Set ]");
        topPanel.add(regLabel);
        topPanel.add(loginLabel);
        topPanel.add(payloadLabel);
        topPanel.add(finalLabel);

        JPanel controlPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        JButton generateBtn = new JButton("Generate Python Script");
        JButton clearBtn    = new JButton("Clear Workflow");
        JButton copyBtn     = new JButton("Copy to Clipboard");

        generateBtn.addActionListener(this::generateScript);
        clearBtn.addActionListener(e -> clearWorkflow());
        copyBtn.addActionListener(e -> copyToClipboard());

        controlPanel.add(generateBtn);
        controlPanel.add(clearBtn);
        controlPanel.add(copyBtn);

        pythonOutput = new JTextArea();
        pythonOutput.setFont(new Font("Monospaced", Font.PLAIN, 13));
        pythonOutput.setEditable(false);
        pythonOutput.setLineWrap(false);
        JScrollPane scrollPane = new JScrollPane(pythonOutput);
        scrollPane.setBorder(BorderFactory.createTitledBorder(
                "Generated Python Script (requests.Session)"));

        JPanel topContainer = new JPanel(new BorderLayout());
        topContainer.add(topPanel, BorderLayout.CENTER);
        topContainer.add(controlPanel, BorderLayout.SOUTH);

        mainPanel.add(topContainer, BorderLayout.NORTH);
        mainPanel.add(scrollPane, BorderLayout.CENTER);

        api.userInterface().registerSuiteTab("Workflow2Py", mainPanel);
    }

    @Override
    public List<Component> provideMenuItems(ContextMenuEvent event) {
        List<Component> menuItems = new ArrayList<>();

        HttpRequest selected = null;
        if (event.messageEditorRequestResponse().isPresent()) {
            selected = event.messageEditorRequestResponse().get().requestResponse().request();
        } else if (!event.selectedRequestResponses().isEmpty()) {
            selected = event.selectedRequestResponses().get(0).request();
        }
        if (selected == null) return menuItems;

        // Effectively-final copy so lambdas can capture it
        final HttpRequest request = selected;

        JMenu submenu = new JMenu("Send to Workflow Builder");

        JMenuItem regItem     = new JMenuItem("1. Set as Register Request");
        JMenuItem loginItem   = new JMenuItem("2. Set as Login Request");
        JMenuItem payloadItem = new JMenuItem("3. Set as Payload Request");
        JMenuItem finalItem   = new JMenuItem("4. Set as Final Request");

        regItem.addActionListener(e     -> setRequest("register", request));
        loginItem.addActionListener(e   -> setRequest("login",    request));
        payloadItem.addActionListener(e -> setRequest("payload",  request));
        finalItem.addActionListener(e   -> setRequest("final",    request));

        submenu.add(regItem);
        submenu.add(loginItem);
        submenu.add(payloadItem);
        submenu.add(finalItem);

        menuItems.add(submenu);
        return menuItems;
    }

    private void setRequest(String category, HttpRequest request) {
        String summary = request.method() + " - " + request.url();
        switch (category) {
            case "register": registerReq = request; regLabel.setText("1. Register: " + summary); break;
            case "login":    loginReq    = request; loginLabel.setText("2. Login: " + summary); break;
            case "payload":  payloadReq  = request; payloadLabel.setText("3. Payload: " + summary); break;
            case "final":    finalReq    = request; finalLabel.setText("4. Final: " + summary); break;
        }
        api.logging().logToOutput("Updated " + category + " request: " + summary);
    }

    private void clearWorkflow() {
        registerReq = loginReq = payloadReq = finalReq = null;
        regLabel.setText("1. Register: [ Not Set ]");
        loginLabel.setText("2. Login: [ Not Set ]");
        payloadLabel.setText("3. Payload: [ Not Set ]");
        finalLabel.setText("4. Final: [ Not Set ]");
        pythonOutput.setText("");
    }

    private void copyToClipboard() {
        String text = pythonOutput.getText();
        if (!text.isEmpty()) {
            Toolkit.getDefaultToolkit().getSystemClipboard()
                    .setContents(new StringSelection(text), null);
            api.logging().logToOutput("Python script copied to clipboard!");
        }
    }

    // ==================================================================
    //  GENERATOR
    // ==================================================================

    private void generateScript(ActionEvent e) {
        if (registerReq == null || loginReq == null || payloadReq == null || finalReq == null) {
            JOptionPane.showMessageDialog(mainPanel,
                    "Please assign all 4 requests before generating the script.",
                    "Missing Requests", JOptionPane.WARNING_MESSAGE);
            return;
        }

        String baseUrl = splitUrl(registerReq.url())[0];

        StringBuilder py = new StringBuilder();
        py.append("import requests\n\n");
        py.append("# Auto-generated by Burp Suite Workflow2Py Extension\n\n");
        py.append("base_url = ").append(pyString(baseUrl)).append("\n\n");
        py.append("# Uncomment to route traffic through Burp / any proxy\n");
        py.append("# proxies = {\n");
        py.append("#     \"http\": \"http://127.0.0.1:8080\",\n");
        py.append("#     \"https\": \"http://127.0.0.1:8080\",\n");
        py.append("# }\n\n");

        // Request variable definitions
        py.append(variables("Register", "register", registerReq, baseUrl));
        py.append(variables("Login",    "login",    loginReq,    baseUrl));
        py.append(variables("Payload",  "payload",  payloadReq,  baseUrl));
        py.append(variables("Final",    "final",    finalReq,    baseUrl));

        // Logging / request helpers
        py.append(loggerHeader());

        // main()
        py.append("def main():\n");
        py.append("    current_step = \"init\"\n");
        py.append("    try:\n");
        py.append("        with requests.Session() as session:\n");
        py.append("            # session.proxies.update(proxies)  # uncomment to use proxy\n\n");

        py.append(stepCall("Register", 1, "register", registerReq));
        py.append(stepCall("Login",    2, "login",    loginReq));

        boolean payloadCsrf = hasCsrfHeader(payloadReq);
        boolean finalCsrf   = hasCsrfHeader(finalReq);
        if (payloadCsrf || finalCsrf) {
            py.append(csrfExtraction(payloadCsrf, finalCsrf));
        }

        py.append(stepCall("Payload", 3, "payload", payloadReq));
        py.append(stepCall("Final",   4, "final",   finalReq));

        py.append("            _log(\"=== Final Response ===\", \"ok\")\n");
        py.append("            print(r.text)\n\n");

        // Outer error handling
        py.append("    except requests.HTTPError as e:\n");
        py.append("        _log(f\"Workflow failed at step '{current_step}': HTTP {e}\", \"err\")\n");
        py.append("        raise\n");
        py.append("    except requests.RequestException as e:\n");
        py.append("        _log(f\"Workflow failed at step '{current_step}' (network): {e}\", \"err\")\n");
        py.append("        raise\n");
        py.append("    except KeyboardInterrupt:\n");
        py.append("        _log(f\"Interrupted during '{current_step}'\", \"warn\")\n");
        py.append("        raise\n\n");

        py.append("if __name__ == \"__main__\":\n");
        py.append("    main()\n");

        pythonOutput.setText(py.toString());
    }

    /** Emits: section comment + `<name>_path`, `<name>_headers`, `<name>_body` (when present). */
    private String variables(String stepName, String varName, HttpRequest req, String baseUrl) {
        StringBuilder sb = new StringBuilder();
        sb.append("# --- ").append(stepName).append(" ---\n");

        String path = splitUrl(req.url())[1];
        sb.append(varName).append("_path = ").append(pyString(path)).append("\n");

        if (hasNonFilteredHeaders(req)) {
            sb.append(varName).append("_headers = {\n");
            for (var h : req.headers()) {
                if (isFilteredHeader(h.name())) continue;
                String value = h.value();
                sb.append("    ").append(pyString(h.name())).append(": ");
                sb.append(value.equals(baseUrl) ? "base_url" : pyString(value));
                sb.append(",\n");
            }
            sb.append("}\n");
        }

        String body = req.bodyToString();
        if (body != null && !body.isEmpty()) {
            sb.append(varName).append("_body = ").append(pyString(body)).append("\n");
        }
        sb.append("\n");
        return sb.toString();
    }

    /** Emits one step of `main()` using the `_do_step(...)` helper. */
    private String stepCall(String stepName, int num, String varName, HttpRequest req) {
        StringBuilder sb = new StringBuilder();
        String method = req.method().toLowerCase();

        sb.append("            current_step = ").append(pyString(stepName)).append("\n");
        sb.append("            r = _do_step(\n");
        sb.append("                session, ").append(pyString(stepName)).append(", ")
          .append(pyString(method)).append(", base_url + ").append(varName).append("_path");
        if (hasNonFilteredHeaders(req)) {
            sb.append(",\n                headers=").append(varName).append("_headers");
        }
        String body = req.bodyToString();
        if (body != null && !body.isEmpty()) {
            sb.append(",\n                data=").append(varName).append("_body");
        }
        sb.append(",\n            )\n");

        // After login, dump session cookies so auth failures are obvious
        if ("login".equalsIgnoreCase(stepName)) {
            sb.append("            _log(f\"session cookies: {session.cookies.get_dict()}\", \"info\")\n");
        }
        sb.append("\n");
        return sb.toString();
    }

    /** Runs only when at least one downstream request had a CSRF/XSRF-named header. */
    private String csrfExtraction(boolean payloadCsrf, boolean finalCsrf) {
        StringBuilder sb = new StringBuilder();
        sb.append("            # --- Extract CSRF token from login response / cookies (if any) ---\n");
        sb.append("            csrf_token = None\n");
        sb.append("            try:\n");
        sb.append("                _login = r.json()\n");
        sb.append("                if isinstance(_login, dict):\n");
        sb.append("                    for _k in (\"csrf_token\", \"csrfToken\", \"csrf\",\n");
        sb.append("                               \"_csrf\", \"xsrfToken\", \"XSRF-TOKEN\"):\n");
        sb.append("                        if _k in _login:\n");
        sb.append("                            csrf_token = _login[_k]\n");
        sb.append("                            break\n");
        sb.append("            except Exception:\n");
        sb.append("                pass\n");
        sb.append("            if not csrf_token:\n");
        sb.append("                for _ck in (\"csrf_token\", \"csrftoken\", \"XSRF-TOKEN\", \"_csrf\"):\n");
        sb.append("                    if _ck in session.cookies:\n");
        sb.append("                        csrf_token = session.cookies.get(_ck)\n");
        sb.append("                        break\n");
        sb.append("            if csrf_token:\n");
        sb.append("                _log(\"CSRF token detected, injecting into csrf headers\", \"info\")\n");

        List<String> targets = new ArrayList<>();
        if (payloadCsrf) targets.add("payload_headers");
        if (finalCsrf)   targets.add("final_headers");

        sb.append("                for _hdrs in (").append(String.join(", ", targets)).append(",):\n");
        sb.append("                    for _name in list(_hdrs.keys()):\n");
        sb.append("                        if \"csrf\" in _name.lower() or \"xsrf\" in _name.lower():\n");
        sb.append("                            _hdrs[_name] = csrf_token\n\n");
        return sb.toString();
    }

    /** Emits `_log()` and `_do_step()` helpers once, at module level. */
    private String loggerHeader() {
        StringBuilder sb = new StringBuilder();
        sb.append("# --- Logging / request helpers ---\n");
        sb.append("def _log(msg, level=\"info\"):\n");
        sb.append("    prefix = {\"info\": \"[*]\", \"ok\": \"[+]\", \"warn\": \"[!]\", \"err\": \"[-]\"}.get(level, \"[*]\")\n");
        sb.append("    print(f\"{prefix} {msg}\", flush=True)\n\n");

        sb.append("def _do_step(session, step_name, method, url, **kwargs):\n");
        sb.append("    _log(f\"{step_name}: {method.upper()} {url}\")\n");
        sb.append("    try:\n");
        sb.append("        r = session.request(method, url, **kwargs)\n");
        sb.append("    except requests.RequestException as e:\n");
        sb.append("        _log(f\"{step_name} FAILED (network): {e}\", \"err\")\n");
        sb.append("        raise\n");
        sb.append("    level = \"ok\" if r.ok else \"warn\"\n");
        sb.append("    _log(f\"{step_name}: HTTP {r.status_code} ({len(r.content)} bytes)\", level)\n");
        sb.append("    if not r.ok:\n");
        sb.append("        body = (r.text or \"\")[:500]\n");
        sb.append("        _log(f\"{step_name} FAILED (HTTP {r.status_code}): {body}\", \"err\")\n");
        sb.append("        r.raise_for_status()\n");
        sb.append("    return r\n\n");
        return sb.toString();
    }

    // ==================================================================
    //  HELPERS
    // ==================================================================

    /** Headers we must NOT replay: requests.Session / urllib3 owns these. */
    private boolean isFilteredHeader(String name) {
        String l = name.toLowerCase();
        return l.equals("host")
            || l.equals("content-length")     // computed from body
            || l.equals("cookie")             // comes from session.cookies
            || l.equals("transfer-encoding"); // urllib3 handles chunking
    }

    private boolean hasNonFilteredHeaders(HttpRequest req) {
        for (var h : req.headers()) {
            if (!isFilteredHeader(h.name())) return true;
        }
        return false;
    }

    private boolean hasCsrfHeader(HttpRequest req) {
        for (var h : req.headers()) {
            String l = h.name().toLowerCase();
            if (l.contains("csrf") || l.contains("xsrf")) return true;
        }
        return false;
    }

    /** ["http://host:port", "/path?query"] — lets generated code use base_url + path. */
    private String[] splitUrl(String fullUrl) {
        try {
            URI uri = new URI(fullUrl);
            String base = uri.getScheme() + "://" + uri.getHost()
                        + (uri.getPort() > 0 ? ":" + uri.getPort() : "");
            String path = uri.getRawPath();
            if (path == null || path.isEmpty()) path = "/";
            if (uri.getRawQuery() != null && !uri.getRawQuery().isEmpty()) {
                path += "?" + uri.getRawQuery();
            }
            return new String[]{base, path};
        } catch (Exception ex) {
            return new String[]{fullUrl, "/"};
        }
    }

    /**
     * Emits a Python string literal that preserves the exact bytes:
     *  - CR present  -> must use escaped double-quote (Python normalises CRLF in source)
     *  - LF only     -> triple-quoted (readable)
     *  - no newline  -> single-quoted if only `"` appear, else double-quoted with escapes
     */
    private String pyString(String s) {
        if (s == null) return "\"\"";
        boolean hasCR = s.contains("\r");
        if (hasCR) {
            return "\"" + escapeDouble(s) + "\"";
        }
        if (s.contains("\n")) {
            if (!s.contains("\"\"\"")) return "\"\"\"" + s + "\"\"\"";
            if (!s.contains("'''"))    return "'''" + s + "'''";
        }
        boolean hasDouble = s.contains("\"");
        boolean hasSingle = s.contains("'");
        if (hasDouble && !hasSingle) {
            return "'" + s.replace("\\", "\\\\") + "'";
        }
        return "\"" + escapeDouble(s) + "\"";
    }

    private String escapeDouble(String s) {
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}