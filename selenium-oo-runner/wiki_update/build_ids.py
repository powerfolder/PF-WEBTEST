import json, subprocess, sys, html
rows = json.loads(subprocess.check_output([sys.executable, "parse_table.py"], text=True))

SEC_ORDER = {"Document": (4,5,6,7), "TextFile": (8,9,10,11), "Spreadsheet": (12,13,14,15),
             "CSVFile": (16,17,18,19), "Presentation": (20,21,22,23)}
OPS = ["Create","Save","Rename","Delete"]
def tc_for(row):
    if row.get("tc"): return row["tc"]
    sec=row["section"]; nm=row["name"]
    if sec in SEC_ORDER and nm in OPS: return f"TCOO{SEC_ORDER[sec][OPS.index(nm)]:02d}"
    return None

edits=[]; summ=[]
for r in rows:
    tc=tc_for(r)
    if not tc or not r.get("testPid"): continue
    name = html.escape(r["testText"])
    pid = r["testPid"]
    # put the web test id first, bold, then the name
    val = f'<p data-local-id="{pid}"><strong>{tc}</strong> {name}</p>'
    edits.append({"name":"replaceNode","localId":pid,"value":val})
    summ.append(f"{tc}  <- {r['section']}/{r['name']}  (pid {pid})")

json.dump(edits, open("ids_edits.json","w"), ensure_ascii=False)
print("\n".join(summ)); print("OPS:", len(edits))
