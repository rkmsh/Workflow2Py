<div align="center">

# Workflow2Py

**Turn any 4-step Burp Suite workflow into a runnable Python `requests` script — in one click.**

[![Release](https://img.shields.io/github/v/release/rkmsh/Workflow2Py?style=flat-square&color=blue)](https://github.com/rkmsh/Workflow2Py/releases)
[![Build](https://img.shields.io/github/actions/workflow/status/rkmsh/Workflow2Py/release.yml?style=flat-square&label=build)](https://github.com/rkmsh/Workflow2Py/actions)
[![License](https://img.shields.io/github/license/rkmsh/Workflow2Py?style=flat-square)](LICENSE)
[![Burp](https://img.shields.io/badge/Burp-Suite%20Montoya%20API-orange?style=flat-square)](https://portswigger.net/burp)
[![Java](https://img.shields.io/badge/Java-21%2B-blue?style=flat-square&logo=openjdk)](https://openjdk.org/)

</div>

---

## What is this?

Most real-world exploits are multi-step — register, log in, fire a payload, fetch the result. Replaying that chain by hand in Repeater gets old fast.

**Workflow2Py** is a Burp Suite extension that takes four requests you captured in Burp and generates a clean, debuggable Python script that runs the whole chain with a single `requests.Session()`.

Built for CTF players, pentesters, and anyone who's ever said *"ugh, I have to replay these four requests again."*

---

## Features

- 🖱️ **One-click generation** — right-click any request and assign it to a workflow slot
- 🔄 **Session-aware** — one `requests.Session` shared across all steps, cookies flow automatically
- 🍪 **Cookie header stripped** — otherwise `requests` would send a stale token and every downstream request would 401
- 🔐 **CSRF-aware (conditional)** — extracts a fresh token from login (body or cookies) and injects it, but only if your downstream requests actually carry a `csrf`/`xsrf` header
- 🧾 **Exact byte replay** — bodies sent via `data=`, not `json.loads`, so nested quotes and malformed JSON survive
- 🧪 **Debugging built in** — per-step `[+] / [*] / [!] / [-]` log lines, cookie dump after login, `raise` on any non-2xx
- 🪶 **Zero runtime deps** — ~30 KB JAR, no shaded libraries

---

## Installation

### Option A — Download a release (recommended)

1. Download the latest **`workflow2py.jar`** from the [Releases page](https://github.com/rkmsh/Workflow2Py/releases).
2. In Burp: **Extensions → Installed → Add** → type `Java` → select the JAR.
3. Look for `Workflow to Python Extension loaded successfully!` in the extension output.

### Option B — Build from source

**Requirements:** JDK 21+ (JDK 25 recommended).

```bash
git clone https://github.com/rkmsh/Workflow2Py.git
cd Workflow2Py
./gradlew clean jar
# JAR → build/libs/workflow2py.jar
```

Load it into Burp as in Option A, step 2.

---

## Usage

1. Open the **Workflow2Py** tab in Burp.
2. Right-click four requests (Proxy, Repeater, HTTP history) → **Send to Workflow Builder** → assign each to a slot:

   | Slot | Typical use |
   |---|---|
   | **Register** | Account-creation endpoint |
   | **Login** | Endpoint that returns a cookie / JWT |
   | **Payload** | The exploit — XXE, SSTI, SQLi, … |
   | **Final** | Endpoint that reflects the result |

3. Click **Generate Python Script** → **Copy to Clipboard**.
4. Save as `exploit.py` and run:

   ```bash
   pip install requests
   python3 exploit.py
   ```

---

## FAQ

**Why four steps?**  
Four covers 95% of auth-gated chains (`register → login → payload → fetch`) without turning the UI into a visual programming language. The slots are role-agnostic.

**401 even though Burp works?**  
Check the `session cookies` line after login. If it's `{}`, login didn't authenticate — usually because you captured a re-login instead of a fresh one. Re-capture from a clean browser session.

**`data=` vs `json=`?**  
`data=` sends exact bytes, which is what you want for exploits. `json=` re-encodes and can break nested quoting.

**File uploads / multipart?**  
Replayed verbatim via `data=` — won't look pretty but it works.

---

## Development

The entire extension lives in one file: `src/main/java/WorkflowToPythonExtension.java`. No dependencies, no modules.

```bash
./gradlew clean jar
```

For faster iteration, load the built JAR in Burp and use **Unload / Add** after each rebuild.

---

## Releasing

The release workflow runs **only when a version tag is pushed** — not when you push code to `main`. `git push` alone does **not** push tags, so nothing happens.

Create the tag, then push it explicitly:

```bash
git tag v1.0.0
git push origin v1.0.0
```

Or push every local tag in one go:

```bash
git push --tags
```

GitHub Actions then builds the JAR and creates the release automatically. You can also trigger it manually under **Actions → Release → Run workflow** and enter the tag.

> **Tip:** if you keep forgetting, configure git to follow tags with `git config --global push.followTags true` — then a plain `git push` will also push any tags that point at commits you're pushing.

---

## Compatibility

| Component | Version |
|---|---|
| Burp Suite | Professional or Community (Montoya API) |
| Montoya API | `2026.7` (compileOnly) |
| Java runtime | 21+ |
| Gradle | 9.6.1 (via wrapper) |

---

## License

MIT. See [`LICENSE`](LICENSE).

---

<div align="center">

**Built because replaying four requests by hand is not a personality trait.**

[Report a bug](https://github.com/rkmsh/Workflow2Py/issues) · [Request a feature](https://github.com/rkmsh/Workflow2Py/issues) · [Releases](https://github.com/rkmsh/Workflow2Py/releases)

</div>