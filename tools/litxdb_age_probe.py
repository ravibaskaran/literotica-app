"""Live probe for LitXDB adult/age gate technical parameters. No cookies, no credentials, no retries."""
import json
import urllib.error
import urllib.request
import uuid

URL = "https://litxdb.com/api/search"
BODY = {
    "v": 1,
    "q": "lighthouse",
    "tags": {"include": [], "exclude": []},
    "authors": {"include": [], "exclude": []},
    "categories": {"include": [], "exclude": []},
    "sort": ["rating"],
    "page": 0,
    "page_size": 3,
}

def run(label, headers):
    data = json.dumps(BODY, separators=(",", ":")).encode()
    req = urllib.request.Request(URL, data=data, headers=headers, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=20) as r:
            body = r.read(4096).decode("utf-8", "replace")
            print(f"[{label}] status={r.status} content-type={r.headers.get('content-type')} body={body[:500]!r}")
    except urllib.error.HTTPError as e:
        body = e.read(2048).decode("utf-8", "replace")
        print(f"[{label}] status={e.code} content-type={e.headers.get('content-type')} body={body[:500]!r}")
    except Exception as e:
        print(f"[{label}] error={type(e).__name__}: {e}")

plain = {"Content-Type": "application/json", "Accept": "application/json"}
browser_like = {
    "Content-Type": "application/json",
    "Accept": "application/json, text/plain, */*",
    "Origin": "https://litxdb.com",
    "Referer": "https://litxdb.com/",
    "User-Agent": "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
    "x-litx-session": "probe-" + uuid.uuid4().hex,
    "x-litx-source": "litapp-age-probe",
}
run("plain", plain)
run("browser-like", browser_like)
