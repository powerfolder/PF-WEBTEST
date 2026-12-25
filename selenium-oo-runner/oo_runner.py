#!/usr/bin/env python3
"""ONLYOFFICE QA runner (Selenium port of the Katalon ONLYOFFICE.ts suite).

Drives the PowerFolder web UI against titan.powerfolder.net + oo.powerfolder.net
and verifies every operation through the PowerFolder web API (getFiles + download),
mirroring Keywords/onlyoffice/OnlyOffice.groovy and OOEditor.groovy.
"""
import base64, io, json, os, sys, time, traceback, zipfile, datetime

from selenium import webdriver
from selenium.webdriver.chrome.options import Options
from selenium.webdriver.common.by import By
from selenium.webdriver.common.keys import Keys
from selenium.webdriver.common.action_chains import ActionChains

# ---- config ----------------------------------------------------------------
LOGIN_URL = "https://titan.powerfolder.net/login"
BASE = "https://titan.powerfolder.net"
OO_URL = "https://oo.powerfolder.net"
FOLDER_ID = "Mk14dmN0WXBXdFljbmNpRzFCcUtE"   # web id = base64("2MxvctYpWtYcnciG1BqKD"), "OO Tests 16.12.26"
EXPECTED_OO_VERSION = "10.0.5"        # live server build 10.0.5.55 (titan.glbl still says 10.0.2)
EDITOR_TIMEOUT = 60
EDITOR_SETTLE = 3
SAVE_CALLBACK_TIMEOUT = 90
AUTOSAVE_WAIT = 15

RUN_DIR = os.path.dirname(os.path.abspath(__file__))
SHOT_DIR = os.path.join(RUN_DIR, "shots")
os.makedirs(SHOT_DIR, exist_ok=True)

HEADLESS = os.environ.get("OO_HEADLESS", "1") == "1"

def load_creds():
    path = os.path.join(os.path.expanduser("~"), "titan_pf_webtest.conf")
    props = {}
    with open(path, "r", encoding="utf-8") as fh:
        for line in fh:
            line = line.strip()
            if not line or line.startswith("#") or "=" not in line:
                continue
            k, v = line.split("=", 1)
            props[k.strip()] = v.strip()
    return props["adminusername"], props["adminpassword"]

# ---- driver ----------------------------------------------------------------
def make_driver():
    opts = Options()
    if HEADLESS:
        opts.add_argument("--headless=new")
    opts.add_argument("--window-size=1680,1050")
    opts.add_argument("--no-sandbox")
    opts.add_argument("--disable-dev-shm-usage")
    opts.add_argument("--disable-gpu")
    d = webdriver.Chrome(options=opts)
    d.set_page_load_timeout(60)
    return d

def ts():
    return datetime.datetime.now().strftime("%H%M%S-") + f"{datetime.datetime.now().microsecond//1000:03d}"

def log(msg):
    print(f"[{datetime.datetime.now().strftime('%H:%M:%S')}] {msg}", flush=True)

# ---- login -----------------------------------------------------------------
def login(d, user, pw):
    d.get(LOGIN_URL)
    wait_css(d, "#login_username", 20).send_keys(user)
    d.find_element(By.CSS_SELECTOR, "#login_submit").click()
    wait_css(d, "#login_password", 15).send_keys(pw)
    d.find_element(By.CSS_SELECTOR, "#login_submit").click()
    # wait until we leave the login page
    end = time.time() + 20
    while time.time() < end:
        if "/login" not in d.current_url:
            return True
        time.sleep(0.5)
    raise RuntimeError(f"login did not leave /login (url={d.current_url})")

# ---- small waits -----------------------------------------------------------
def wait_css(d, css, secs):
    end = time.time() + secs
    last = None
    while time.time() < end:
        els = d.find_elements(By.CSS_SELECTOR, css)
        if els and els[0].is_displayed():
            return els[0]
        time.sleep(0.3)
    raise RuntimeError(f"timeout waiting for css {css}")

def wait_until(secs, what, cond):
    end = time.time() + secs
    while time.time() < end:
        try:
            if cond():
                return True
        except Exception:
            pass
        time.sleep(0.5)
    raise RuntimeError(f"timeout after {secs}s waiting for {what}")

def try_wait(secs, cond):
    end = time.time() + secs
    while time.time() < end:
        try:
            if cond():
                return True
        except Exception:
            pass
        time.sleep(0.5)
    return False

# ---- PowerFolder API via browser fetch (must run on titan origin / main tab) -
API_JS = (
    "var cb=arguments[arguments.length-1];"
    "var token=(window.Picasso&&Picasso.get)?Picasso.get('CSRF'):'';"
    "fetch(arguments[0],{credentials:'same-origin',headers:{'X-CSRFToken':token}})"
    ".then(function(r){return r.text().then(function(t){cb(JSON.stringify({status:r.status,body:t}));});})"
    ".catch(function(e){cb(JSON.stringify({status:-1,body:String(e)}));});"
)

def api(d, path):
    d.switch_to.default_content()
    d.set_script_timeout(60)
    res = json.loads(d.execute_async_script(API_JS, path))
    if res["status"] != 200:
        raise RuntimeError(f"API {path} -> {res['status']}: {str(res['body'])[:200]}")
    return json.loads(res["body"])

def file_info(d, name):
    data = api(d, f"/wapi/folders/{FOLDER_ID}?action=getFiles&page=1&size=&json=1")
    lst = (((data or {}).get("ResultSet") or {}).get("Result")) or []
    f = next((x for x in lst if x.get("fileName") == name and not x.get("deleted")), None)
    if not f:
        return None
    return {"size": int(f["size"]), "version": int(f["version"]),
            "modified": int(f["modifiedDateMS"]), "url": f.get("resourceURL")}

def wait_for_file(d, name, secs):
    box = {}
    wait_until(secs, f"{name} to appear", lambda: box.update(info=file_info(d, name)) or box["info"] is not None)
    return box["info"]

def wait_for_file_gone(d, name, secs):
    wait_until(secs, f"{name} to disappear", lambda: file_info(d, name) is None)

def wait_for_change(d, name, prev, secs):
    box = {}
    def changed():
        cur = file_info(d, name)
        box["cur"] = cur
        return cur is not None and (cur["version"] != prev["version"] or cur["size"] != prev["size"] or cur["modified"] != prev["modified"])
    wait_until(secs, f"a saved change of {name}", changed)
    log(f"   {name}: {prev} -> {box['cur']}")
    return box["cur"]

DL_JS = (
    "var cb=arguments[arguments.length-1];"
    "fetch(arguments[0],{credentials:'same-origin'}).then(function(r){return r.arrayBuffer().then(function(b){"
    "var a=new Uint8Array(b),s='';for(var i=0;i<a.length;i+=8192){s+=String.fromCharCode.apply(null,a.subarray(i,i+8192));}"
    "cb(JSON.stringify({status:r.status,data:btoa(s)}));});}).catch(function(e){cb(JSON.stringify({status:-1,data:''}));});"
)

def read_file_text(d, name):
    info = file_info(d, name)
    if not info or not info.get("url"):
        raise RuntimeError(f"no download url for {name}")
    d.switch_to.default_content()
    d.set_script_timeout(60)
    res = json.loads(d.execute_async_script(DL_JS, info["url"]))
    if res["status"] != 200:
        raise RuntimeError(f"download {name} -> {res['status']}")
    raw = base64.b64decode(res["data"])
    if name.lower().endswith((".txt", ".csv")):
        return raw.decode("utf-8", "replace")
    out = []
    with zipfile.ZipFile(io.BytesIO(raw)) as z:
        for n in z.namelist():
            if n.endswith(".xml"):
                import re
                out.append(re.sub(r"<[^>]+>", "", z.read(n).decode("utf-8", "replace")))
    return "\n".join(out)

# ---- editor helpers (run in the OO editor tab) -----------------------------
VISIBLE_WINDOWS = ("function vis(e){return !!(e&&(e.offsetWidth||e.offsetHeight||e.getClientRects().length));}"
                   "var w=[].slice.call(document.querySelectorAll('.asc-window')).filter(vis);")

def kind(t):
    return {"xlsx": "cell", "csv": "cell", "pptx": "slide"}.get(t, "word")

def editor_state(d):
    return d.execute_script(
        VISIBLE_WINDOWS +
        "var m=document.querySelector('.asc-loadmask, #loadmask, .loadmask');"
        "var other=w.filter(function(x){return !/CSV/.test(x.innerText);})[0];"
        "return {loading:vis(m), csv:w.some(function(x){return /CSV/.test(x.innerText);}),"
        " dialog: other?other.innerText.trim().replace(/\\s+/g,' '):null};")

def switch_into_editor_iframe(d):
    d.switch_to.default_content()
    fr = wait_until_el(d, "//iframe[@name='frameEditor']", EDITOR_TIMEOUT)
    d.switch_to.frame(fr)

def wait_until_el(d, xpath, secs):
    end = time.time() + secs
    while time.time() < end:
        els = d.find_elements(By.XPATH, xpath)
        if els:
            return els[0]
        time.sleep(0.4)
    raise RuntimeError(f"timeout waiting for {xpath}")

def confirm_csv_options(d):
    if try_wait(8, lambda: editor_state(d).get("csv")):
        d.execute_script(VISIBLE_WINDOWS +
            "w.filter(function(x){return /CSV/.test(x.innerText);}).forEach(function(x){"
            "var b=x.querySelector('[result=\"ok\"]'); if(b){b.click();}});")
        wait_until(10, "CSV options to close", lambda: not editor_state(d).get("csv"))
        log("   confirmed CSV options dialog")

def track_document_state(d):
    d.switch_to.default_content()
    d.execute_script(
        "if(!window.__ooStateListener){window.__ooStateListener=true;"
        "window.addEventListener('message',function(e){try{"
        "var m=typeof e.data==='string'?JSON.parse(e.data):e.data;"
        "if(m&&m.event==='onDocumentStateChange'){window.__ooStates.push(!!m.data);}"
        "}catch(x){}});}window.__ooStates=[];")

def wait_ready(d, t):
    switch_into_editor_iframe(d)
    # editor_sdk visible
    wait_until(EDITOR_TIMEOUT, "editor_sdk", lambda: bool(d.find_elements(By.ID, "editor_sdk")) and d.find_element(By.ID, "editor_sdk").is_displayed())
    wait_until(EDITOR_TIMEOUT, "OO to finish loading",
               lambda: (lambda s: (not s["loading"]) or s["dialog"] or s["csv"])(editor_state(d)))
    if t == "csv":
        confirm_csv_options(d)
        wait_until(EDITOR_TIMEOUT, "OO to load CSV",
                   lambda: (lambda s: (not s["loading"]) or s["dialog"])(editor_state(d)))
    time.sleep(EDITOR_SETTLE)
    s = editor_state(d)
    if s["dialog"]:
        raise RuntimeError(f"OO shows dialog instead of doc: {s['dialog']}")
    if s["csv"]:
        raise RuntimeError("CSV options dialog still open")
    if s["loading"]:
        raise RuntimeError("OO did not finish loading")
    track_document_state(d)
    switch_into_editor_iframe(d)

def editor_mode(d):
    d.switch_to.default_content()
    m = d.execute_script("return (window.Picasso&&Picasso.get)?Picasso.get('ooEditorMode'):null;")
    switch_into_editor_iframe(d)
    return m

def oo_version(d):
    d.switch_to.default_content()
    v = d.execute_script("return (window.DocsAPI&&DocsAPI.DocEditor&&DocsAPI.DocEditor.version)?DocsAPI.DocEditor.version():null;")
    switch_into_editor_iframe(d)
    return v

def editor_area(d, t):
    if kind(t) == "slide":
        els = d.find_elements(By.ID, "id_main_view")
        if els and els[0].is_displayed():
            return els[0]
    return d.find_element(By.ID, "editor_sdk")

def type_line(d, t, text, line_no):
    area = editor_area(d, t)
    a = ActionChains(d)
    k = kind(t)
    if k == "word":
        a.move_to_element(area).click().perform()
        a.key_down(Keys.CONTROL).send_keys(Keys.END).key_up(Keys.CONTROL).perform()
        if line_no > 1:
            ActionChains(d).send_keys(Keys.ENTER).perform()
        ActionChains(d).send_keys(text).perform()
    elif k == "cell":
        a.move_to_element(area).click().perform()
        a.key_down(Keys.CONTROL).send_keys(Keys.HOME).key_up(Keys.CONTROL).perform()
        for _ in range(1, line_no):
            ActionChains(d).send_keys(Keys.DOWN).perform()
        ActionChains(d).send_keys(text).send_keys(Keys.ENTER).perform()
    else:  # slide
        size = area.size
        slide_w = min(size["width"] * 0.92, size["height"] * 0.92 * 16 / 9)
        slide_h = slide_w * 9 / 16
        dy = int(round(-0.08 * slide_h if line_no == 1 else 0.19 * slide_h))
        a.move_to_element(area).move_by_offset(0, dy).double_click().perform()
        time.sleep(1)
        ActionChains(d).send_keys(text).perform()
        ActionChains(d).send_keys(Keys.ESCAPE).perform()
    time.sleep(1)

def wait_document_saved(d, secs):
    d.switch_to.default_content()
    saved = try_wait(secs, lambda: d.execute_script("var s=window.__ooStates||[];return s.indexOf(true)>=0&&s[s.length-1]===false;"))
    log("   OO states: " + str(d.execute_script("return JSON.stringify(window.__ooStates||[]);")))
    switch_into_editor_iframe(d)
    return saved

def save(d):
    ActionChains(d).key_down(Keys.CONTROL).send_keys("s").key_up(Keys.CONTROL).perform()
    time.sleep(1)
    return wait_document_saved(d, 20)

# ---- UI actions on the files page ------------------------------------------
def dismiss_modals(d):
    """Close/suppress promo modals (e.g. #pica_client_install_dialog) that block clicks."""
    d.switch_to.default_content()
    try:
        d.execute_script(
            "document.querySelectorAll('.modal.show').forEach(function(m){"
            "var b=m.querySelector('[data-bs-dismiss=\"modal\"], .btn-close, .close, .pica-dialog-close');"
            "if(b){try{b.click();}catch(e){}}});")
        time.sleep(0.4)
        d.execute_script(
            "document.querySelectorAll('.modal.show').forEach(function(m){m.classList.remove('show');m.style.display='none';});"
            "document.querySelectorAll('.modal-backdrop').forEach(function(b){if(b.parentNode)b.parentNode.removeChild(b);});"
            "document.body.classList.remove('modal-open');document.body.style.overflow='';")
    except Exception:
        pass

def open_folder(d):
    d.switch_to.default_content()
    d.get(f"{BASE}/files/{FOLDER_ID}")
    wait_until(30, "folder page", lambda: f"/files/{FOLDER_ID}" in d.current_url)
    time.sleep(2)
    dismiss_modals(d)

def open_file(d, name):
    import urllib.parse
    d.switch_to.default_content()
    enc = urllib.parse.quote(name)
    d.get(f"{BASE}/open/{FOLDER_ID}/{enc}")
    time.sleep(1)

def click_xpath(d, xpath, secs=20):
    el = wait_until_el(d, xpath, secs)
    end = time.time() + secs
    last = None
    while time.time() < end:
        try:
            d.execute_script("arguments[0].scrollIntoView({block:'center'});", el)
        except Exception:
            pass
        try:
            el.click()
            return
        except Exception as e:
            last = e
            # fallback: JS click
            try:
                d.execute_script("arguments[0].click();", el)
                return
            except Exception as e2:
                last = e2
            time.sleep(0.3)
            try:
                el = wait_until_el(d, xpath, 2)
            except Exception:
                pass
    raise last if last else RuntimeError(f"could not click {xpath}")

PLUS = "//div[@id='pica-files-create-dropdown']//button[contains(concat(' ',normalize-space(@class),' '),' dropdown-toggle ')]"
CREATE_BY_TYPE = "//div[@id='pica-files-create-dropdown']//li[contains(concat(' ',normalize-space(@class),' '),' files-ui-create-doc ')]/*[@data-type='%s']"
NAME_INPUT = "#pica_input_text"
OK_BTN = "//div[@id='pica_input_dialog']//button[contains(concat(' ',normalize-space(@class),' '),' btn-primary ')]"
ROW_MENU = "//tr[contains(@data-search-keys, '%s')]//*[contains(concat(' ',normalize-space(@class),' '),' dropdown-toggle ')]"
ROW_RENAME = "//tr[contains(@data-search-keys, '%s')]//ul[contains(concat(' ',normalize-space(@class),' '),' dropdown-menu ')]//*[contains(concat(' ',normalize-space(@class),' '),' files-ui-rename ')]"
ROW_DELETE = "//tr[contains(@data-search-keys, '%s')]//ul[contains(concat(' ',normalize-space(@class),' '),' dropdown-menu ')]//*[contains(concat(' ',normalize-space(@class),' '),' files-ui-delete ')]"
YES_BTN = "//div[@id='pica_confirmation_dialog' and contains(concat(' ',normalize-space(@class),' '),' show ')]//button[contains(concat(' ',normalize-space(@class),' '),' btn-primary ')]"

def set_name(d, base_name):
    inp = wait_css(d, NAME_INPUT, 15)
    try:
        inp.click()
    except Exception:
        pass
    try:
        inp.send_keys(Keys.CONTROL, "a")
        inp.send_keys(Keys.DELETE)
        inp.send_keys(base_name)
    except Exception:
        # JS fallback: set value + fire input/change
        d.execute_script(
            "arguments[0].value=arguments[1];"
            "arguments[0].dispatchEvent(new Event('input',{bubbles:true}));"
            "arguments[0].dispatchEvent(new Event('change',{bubbles:true}));",
            inp, base_name)

def create_file(d, t, base_name):
    """Click +, choose type, name it, OK. Returns editor window handle."""
    handles_before = set(d.window_handles)
    dismiss_modals(d)
    click_xpath(d, PLUS)
    click_xpath(d, CREATE_BY_TYPE % t)
    set_name(d, base_name)
    click_xpath(d, OK_BTN)
    # wait for a new window (the editor tab)
    wait_until(30, "editor tab", lambda: len(d.window_handles) > len(handles_before))
    new = [h for h in d.window_handles if h not in handles_before][0]
    return new

def shot(d, label):
    try:
        p = os.path.join(SHOT_DIR, f"{label}-{ts()}.png")
        d.save_screenshot(p)
        return p
    except Exception:
        return None
