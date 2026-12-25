# ONLYOFFICE QA — Selenium runner (PFS-6177)

A Python + Selenium runner that executes the ONLYOFFICE QA suite from the Confluence
page *"ONLYOFFICE - Quality Assurance and Test Cases"* (page id `1007288321`) in a real
browser, **without the Katalon runtime**. It is a faithful port of the Katalon
`Test Cases/ONLYOFFICE` + `Keywords/onlyoffice/*` logic — the Katalon project remains the
source of truth for selectors and steps.

Covers all 23 cases **TCOO01–TCOO23** (3 infrastructure + Create/Save/Rename/Delete for
docx, txt, xlsx, csv, pptx). These IDs are mirrored in the Confluence table's *Test* column.

## Requirements

- Google Chrome (tested with 147). Selenium Manager auto-downloads the matching
  chromedriver — the `Drivers/chromedriver.exe` in this repo is too old for recent Chrome.
- Python 3.9+ and `pip install selenium` (tested with selenium 4.55).
- Credentials file `~/titan_pf_webtest.conf` (same as the Katalon project):

  ```properties
  adminusername=<titan account>
  adminpassword=<password>
  ```

## Run

```bash
python oo_cases.py                      # all 23 cases
python oo_cases.py --only TCOO05_Document_Save   # a single case
OO_HEADLESS=0 python oo_cases.py        # headful (default is headless)
```

Results are written to `results.json` (keyed by TCOO id) and progress is logged to stdout;
failure screenshots go to `shots/`.

## How verification works

- Each file operation is verified through the PowerFolder web API
  `/wapi/folders/<id>?action=getFiles` (version / size / modification time), with the CSRF
  token read from `Picasso.get('CSRF')` in the page.
- Editor readiness and saves are detected via the ONLYOFFICE iframe (`#editor_sdk`,
  `.asc-window`) and the DocsAPI `onDocumentStateChange` post-messages; the OO build via
  `DocsAPI.DocEditor.version()`.

## Gotchas (learned while porting)

- The PowerFolder web UI uses the **base64-encoded** folder id in `/files/<id>` and
  `/wapi/folders/<id>` URLs, **not** the internal OID. Set `FOLDER_ID` in `oo_runner.py`
  to the encoded id (e.g. OID `2MxvctYpWtYcnciG1BqKD` → `Mk14dmN0WXBXdFljbmNpRzFCcUtE`).
- The document-create menu items only appear **inside a folder** (`/files/<encoded-id>`),
  not on the folder-list root.
- A "install the desktop client" promo modal can intercept clicks; `dismiss_modals()`
  clears it.
- `EXPECTED_OO_VERSION` in `oo_runner.py` should track the live build; last run was
  10.0.5.55 (`Profiles/titan.glbl` still said 10.0.2 and should be bumped to 10.0.5).

## wiki_update/ (optional helpers)

Scripts used to write results back into the Confluence table via the Atlassian MCP:
`parse_table.py` (maps each table row to its cell local-ids), `build_edits.py` (Status +
OO EE Version per row), `build_ids.py` (adds the TCOO ids to the Test column). They contain
paths/ids specific to one run and are included for reference — adjust the `PATH`/token
before reuse.

## Last run

16.12.2026 — ONLYOFFICE Docs **10.0.5.55** EE on titan.powerfolder.net + oo.powerfolder.net:
**22/23 passed**. Only failure: **TCOO03 WOPI** (`GET /hosting/discovery` → HTTP 404,
discovery not exposed).
