import re, json, html
from html.parser import HTMLParser

PATH = r"C:\Users\AhmadAbdullah\.claude\projects\C--Users-AhmadAbdullah-IdeaProjects-PF-WEBTEST\76dd506e-a08a-477d-981f-7115fbfb76d2\tool-results\mcp-claude_ai_Atlassian-getConfluenceContent-1797428442970.txt"
raw = open(PATH, encoding="utf-8").read()
# unescape the JSON string wrapper: the body is inside "value":"...". Extract.
m = re.search(r'"value":"(.*)","lossyConversion"', raw, re.S)
body = m.group(1) if m else raw
body = body.encode().decode("unicode_escape", "ignore")

# isolate first table
ti = body.find("<table")
te = body.find("</table>") + len("</table>")
table = body[ti:te]

class P(HTMLParser):
    def __init__(s):
        super().__init__(); s.rows=[]; s.cur=None; s.cell=None; s.depth=0
        s.text=[]; s.emoji=[]
    def handle_starttag(s, tag, attrs):
        a=dict(attrs)
        if tag=="tr":
            s.cur={"lid":a.get("data-local-id"),"cells":[]}
        elif tag in ("td","th") and s.cur is not None:
            s.cell={"lid":a.get("data-local-id"),"tag":tag,"pids":[],"text":"","emoji":[]}
            s.text=[]; s.emoji=[]
        elif tag=="p" and s.cell is not None:
            s.cell["pids"].append(a.get("data-local-id"))
        elif tag=="span" and s.cell is not None and a.get("data-type")=="emoji":
            s.emoji.append(a.get("data-shortname"))
    def handle_data(s, data):
        if s.cell is not None:
            s.text.append(data)
    def handle_endtag(s, tag):
        if tag in ("td","th") and s.cell is not None:
            s.cell["text"]=re.sub(r"\s+"," ","".join(s.text)).strip()
            s.cell["emoji"]=s.emoji
            s.cur["cells"].append(s.cell); s.cell=None
        elif tag=="tr" and s.cur is not None:
            s.rows.append(s.cur); s.cur=None

p=P(); p.feed(table)

# Walk rows, track section, map test rows
section=None
out=[]
SEC_KEYS={"Document":"Document","Text File":"TextFile","Spreadsheet":"Spreadsheet","CSV File":"CSVFile","Presentation":"Presentation"}
for r in p.rows:
    cells=r["cells"]
    texts=[c["text"] for c in cells]
    joined=" ".join(texts)
    norm=lambda s: re.sub(r"[^\x20-\x7e]","",s or "").strip()
    texts=[norm(t) for t in texts]
    # section header row: single meaningful cell with a section name
    hdr=texts[0].strip() if texts else ""
    if hdr in SEC_KEYS and len([t for t in texts if t])<=1:
        section=SEC_KEYS[hdr]; continue
    if not texts or not texts[0].strip():
        continue
    name=texts[0].strip()
    # infra rows
    infra={"HTTPS Connection":"TCOO01","OO-Landing Page (URL)":"TCOO02","WOPI":"TCOO03"}
    tc=None
    if name in infra:
        tc=infra[name]; sect="Infra"
    elif name in ("Create","Save","Rename","Delete") and section:
        tc=None; sect=section
    else:
        continue
    row={"section":sect,"name":name,"rowLid":r["lid"],
         "ncells":len(cells),
         "testCell":cells[0]["lid"] if cells else None,
         "testPid":(cells[0]["pids"][0] if cells and cells[0]["pids"] else None),
         "testText":texts[0] if texts else None,
         "versionCell":cells[4]["lid"] if len(cells)>4 else None,
         "versionText":texts[4] if len(texts)>4 else None,
         "versionPid":(cells[4]["pids"][0] if len(cells)>4 and cells[4]["pids"] else None),
         "statusCell":cells[5]["lid"] if len(cells)>5 else None,
         "statusText":texts[5] if len(texts)>5 else None,
         "statusEmoji":cells[5]["emoji"] if len(cells)>5 else None,
         "statusPids":cells[5]["pids"] if len(cells)>5 else None}
    if tc: row["tc"]=tc
    out.append(row)

print(json.dumps(out, indent=1))
