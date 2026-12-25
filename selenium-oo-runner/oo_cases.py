#!/usr/bin/env python3
"""Defines TCOO01-23 and runs them, reporting JSON results."""
import json, os, sys, time, traceback, datetime
import urllib.request, ssl
import oo_runner as R

TYPES = [("docx", "Document"), ("txt", "TextFile"), ("xlsx", "Spreadsheet"),
         ("csv", "CSVFile"), ("pptx", "Presentation")]

def close_editor_back_to(d, main):
    """Close current editor tab(s) and return focus to main files tab."""
    for h in list(d.window_handles):
        if h != main:
            try:
                d.switch_to.window(h)
                d.close()
            except Exception:
                pass
    d.switch_to.window(main)

# ---- editor-case primitives -------------------------------------------------
def case_create(d, main, t, label):
    base = f"QA-{label}-Create-{R.ts()}"
    name = f"{base}.{t}"
    R.open_folder(d)
    ed = R.create_file(d, t, base)
    d.switch_to.window(ed)
    R.wait_ready(d, t)
    mode = R.editor_mode(d)
    ver = R.oo_version(d)
    assert mode in ("USER_EDIT", "COLLABORATIVE_EDIT"), f"editorMode={mode}"
    close_editor_back_to(d, main)
    info = R.wait_for_file(d, name, 30)
    return {"file": name, "editorMode": mode, "ooVersion": ver,
            "versionMatchesExpected": bool(ver and ver.startswith(R.EXPECTED_OO_VERSION))}

def case_save(d, main, t, label):
    base = f"QA-{label}-Save-{R.ts()}"
    name = f"{base}.{t}"
    line1 = "Save test line 1"
    line2 = "Autosave test line 2"
    R.open_folder(d)
    ed = R.create_file(d, t, base)
    created = R.wait_for_file(d, name, 30)  # api runs on main tab; focus still main here
    d.switch_to.window(ed)
    R.wait_ready(d, t)
    R.type_line(d, t, line1, 1)
    R.save(d)
    close_editor_back_to(d, main)
    saved_on_close = R.wait_for_change(d, name, created, R.SAVE_CALLBACK_TIMEOUT)
    assert line1 in R.read_file_text(d, name), "line1 not saved on close"
    # autosave round
    R.open_file(d, name)
    ed2 = [h for h in d.window_handles if h != main]
    # /open navigates in same tab; stay in main tab context
    R.wait_ready(d, t)
    R.type_line(d, t, line2, 2)
    autosaved = R.wait_document_saved(d, R.AUTOSAVE_WAIT)
    R.open_folder(d)
    R.wait_for_change(d, name, saved_on_close, R.SAVE_CALLBACK_TIMEOUT)
    txt = R.read_file_text(d, name)
    assert line1 in txt and line2 in txt, "autosaved content missing"
    return {"file": name, "savedOnClose": True, "autosaved": bool(autosaved)}

def case_rename(d, main, t, label):
    base = f"QA-{label}-Rename-{R.ts()}"
    name = f"{base}.{t}"
    new_base = f"QA-{label}-Renamed-{R.ts()}"
    new_name = f"{new_base}.{t}"
    R.open_folder(d)
    ed = R.create_file(d, t, base)
    R.wait_for_file(d, name, 30)
    d.switch_to.window(ed)
    R.wait_ready(d, t)
    close_editor_back_to(d, main)
    d.refresh(); time.sleep(2); R.dismiss_modals(d)
    R.click_xpath(d, R.ROW_MENU % name)
    R.click_xpath(d, R.ROW_RENAME % name)
    R.set_name(d, new_base)
    R.click_xpath(d, R.OK_BTN)
    R.wait_for_file(d, new_name, 30)
    assert R.file_info(d, name) is None, "old name still present"
    return {"from": name, "to": new_name}

def case_delete(d, main, t, label):
    base = f"QA-{label}-Delete-{R.ts()}"
    name = f"{base}.{t}"
    R.open_folder(d)
    ed = R.create_file(d, t, base)
    R.wait_for_file(d, name, 30)
    d.switch_to.window(ed)
    R.wait_ready(d, t)
    close_editor_back_to(d, main)
    d.refresh(); time.sleep(2); R.dismiss_modals(d)
    R.click_xpath(d, R.ROW_MENU % name)
    R.click_xpath(d, R.ROW_DELETE % name)
    R.click_xpath(d, R.YES_BTN)
    R.wait_for_file_gone(d, name, 30)
    return {"file": name, "deleted": True}

# ---- infra cases ------------------------------------------------------------
def http_get(url):
    ctx = ssl.create_default_context()
    req = urllib.request.Request(url, headers={"User-Agent": "oo-qa"})
    with urllib.request.urlopen(req, context=ctx, timeout=30) as r:
        return r.status, r.read().decode("utf-8", "replace")

def tcoo01(d, main):
    st, body = http_get(f"{R.OO_URL}/healthcheck")
    assert st == 200 and body.strip() == "true", f"healthcheck {st}:{body[:60]}"
    return {"healthcheck": body.strip(), "https": True,
            "note": "transport only; editor round-trip covered by TCOO05-style cases"}

def tcoo02(d, main):
    st, body = http_get(f"{R.OO_URL}/")
    assert st == 200, f"landing {st}"
    import re
    m = re.search(r"Version\s*([0-9]+\.[0-9]+\.[0-9]+)", body)
    ver = m.group(1) if m else None
    return {"reachable": True, "version": ver,
            "matchesExpected": bool(ver and ver.startswith(R.EXPECTED_OO_VERSION))}

def tcoo03(d, main):
    try:
        st, body = http_get(f"{R.OO_URL}/hosting/discovery")
    except urllib.error.HTTPError as e:
        st, body = e.code, ""
    if st != 200:
        raise AssertionError(f"/hosting/discovery -> HTTP {st}; WOPI discovery not available")
    import re
    exts = {}
    for mobj in re.finditer(r'<action\b[^>]*name="edit"[^>]*ext="([^"]+)"[^>]*urlsrc="([^"]+)"', body):
        exts[mobj.group(1).lower()] = mobj.group(2)
    need = ["docx", "txt", "xlsx", "csv", "pptx"]
    missing = [e for e in need if e not in exts]
    assert not missing, f"missing edit actions: {missing}"
    return {"editActions": sorted(exts.keys())}

# ---- registry ---------------------------------------------------------------
def build_cases():
    cases = [
        ("TCOO01_HTTPS_Connection", tcoo01),
        ("TCOO02_OO_Landing_Page", tcoo02),
        ("TCOO03_WOPI", tcoo03),
    ]
    idmap = {
        "Document": (4, 5, 6, 7), "TextFile": (8, 9, 10, 11),
        "Spreadsheet": (12, 13, 14, 15), "CSVFile": (16, 17, 18, 19),
        "Presentation": (20, 21, 22, 23),
    }
    for t, label in TYPES:
        c, s, r, dl = idmap[label]
        cases.append((f"TCOO{c:02d}_{label}_Create", lambda d, m, t=t, l=label: case_create(d, m, t, l)))
        cases.append((f"TCOO{s:02d}_{label}_Save", lambda d, m, t=t, l=label: case_save(d, m, t, l)))
        cases.append((f"TCOO{r:02d}_{label}_Rename", lambda d, m, t=t, l=label: case_rename(d, m, t, l)))
        cases.append((f"TCOO{dl:02d}_{label}_Delete", lambda d, m, t=t, l=label: case_delete(d, m, t, l)))
    return cases

def main():
    only = None
    if "--only" in sys.argv:
        only = sys.argv[sys.argv.index("--only") + 1]
    user, pw = R.load_creds()
    cases = build_cases()
    if only:
        cases = [c for c in cases if only in c[0]]
    results = []
    d = R.make_driver()
    try:
        R.log(f"login as {user[:3]}***")
        R.login(d, user, pw)
        main_h = d.current_window_handle
        R.log("login OK")
        for cid, fn in cases:
            start = time.time()
            R.log(f"--- {cid} ---")
            try:
                # ensure only main tab open and focused
                for h in list(d.window_handles):
                    if h != main_h:
                        d.switch_to.window(h); d.close()
                d.switch_to.window(main_h)
                detail = fn(d, main_h)
                results.append({"id": cid, "status": "PASS", "secs": round(time.time()-start, 1), "detail": detail})
                R.log(f"    PASS ({round(time.time()-start,1)}s) {detail}")
            except Exception as e:
                sp = R.shot(d, cid)
                results.append({"id": cid, "status": "FAIL", "secs": round(time.time()-start, 1),
                                "error": str(e)[:400], "shot": sp})
                R.log(f"    FAIL {e}")
                try:
                    for h in list(d.window_handles):
                        if h != main_h:
                            d.switch_to.window(h); d.close()
                    d.switch_to.window(main_h)
                except Exception:
                    pass
    finally:
        out = os.path.join(R.RUN_DIR, "results.json")
        with open(out, "w", encoding="utf-8") as fh:
            json.dump(results, fh, indent=2)
        R.log(f"wrote {out}")
        try:
            d.quit()
        except Exception:
            pass
    npass = sum(1 for r in results if r["status"] == "PASS")
    R.log(f"DONE {npass}/{len(results)} passed")

if __name__ == "__main__":
    main()
