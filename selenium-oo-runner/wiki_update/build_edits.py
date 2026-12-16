import re, json, subprocess, sys

# get parsed rows
rows = json.loads(subprocess.check_output([sys.executable, "parse_table.py"], text=True))
results = {r["id"].split("_")[0]: r["status"] for r in json.load(open("results.json"))}

NEWVER = "10.0.5.55"
SEC_ORDER = {"Document": (4,5,6,7), "TextFile": (8,9,10,11), "Spreadsheet": (12,13,14,15),
             "CSVFile": (16,17,18,19), "Presentation": (20,21,22,23)}
OPS = ["Create","Save","Rename","Delete"]

def tc_for(row):
    if row.get("tc"):
        return row["tc"]
    sec = row["section"]; nm = row["name"]
    if sec in SEC_ORDER and nm in OPS:
        return f"TCOO{SEC_ORDER[sec][OPS.index(nm)]:02d}"
    return None

def emoji_p(pid, name):
    return (f'<p data-local-id="{pid}"><span data-type="emoji" data-shortname=":{name}:" '
            f'data-emoji-id="atlassian-{name}" data-emoji-text=":{name}:">:{name}:</span></p>')

edits = []
summary = []
for r in rows:
    tc = tc_for(r)
    if not tc or tc not in results:
        summary.append(f"SKIP {r['section']}/{r['name']} tc={tc}")
        continue
    st = results[tc]
    # version update
    if r["versionPid"]:
        edits.append({"name":"replaceNode","localId":r["versionPid"],
                      "value":f'<p data-local-id="{r["versionPid"]}">{NEWVER}</p>'})
    # status update
    want = "check_mark" if st == "PASS" else "cross_mark"
    cur = (r["statusEmoji"] or [None])[0]
    pid = (r["statusPids"] or [None])[0]
    changed = ""
    if pid:
        edits.append({"name":"replaceNode","localId":pid,"value":emoji_p(pid, want)})
        if cur != f":{want}:":
            changed = f"  (status {cur} -> :{want}:)"
    summary.append(f"{tc} {r['section']}/{r['name']}: {st}{changed}")

# Last QA run line
LASTRUN = ("9aae42e5-e6eb-3fd9-8bbd-3bb398a80c66")
lastrun_html = ('<p data-local-id="9aae42e5-e6eb-3fd9-8bbd-3bb398a80c66"><strong>Last QA run:</strong> '
    '16.12.2026 – ONLYOFFICE Docs 10.0.5.55 Enterprise Edition (oo.powerfolder.net) with PowerFolder Server '
    '(titan.powerfolder.net). Automated browser run (Selenium/Chrome): 22 of 23 cases passed; the only failure is '
    'WOPI – GET /hosting/discovery returns HTTP 404 (discovery not exposed). Previously tested version: 10.0.0 (13.10.2026).</p>')
edits.append({"name":"replaceNode","localId":LASTRUN,"value":lastrun_html})

json.dump(edits, open("edits.json","w"), ensure_ascii=False)
print("\n".join(summary))
print(f"\nTOTAL EDIT OPS: {len(edits)}")
