#!/usr/bin/env python3
"""Lets the Wrist AI phone app give jobs to Ultron on this PC.

    python wrist_ultron.py "C:\\path\\to\\your\\project"

Only signed messages from your phone are accepted, only one job runs at a time, and Ultron's own
approval rules stay on: this script never passes --approve, so risky tools are still refused.
Stop it with Ctrl+C. Needs only Python and `ultron` (pip install ultron-vrce).
"""
import hashlib, hmac, ipaddress, json, secrets, shutil, socket, subprocess, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

PORT = 8765
KEY_FILE = Path.home() / ".wrist_ultron_key"
EXTRA = [a for a in sys.argv[1:] if a == "--offline"]
FOLDERS = [a for a in sys.argv[1:] if not a.startswith("-")]
JOBS, SEEN, LOCK = {}, {}, threading.Lock()


def key():
    if not KEY_FILE.exists():
        KEY_FILE.write_text(secrets.token_hex(8))
        try:
            KEY_FILE.chmod(0o600)
        except OSError:
            pass
    return KEY_FILE.read_text().strip()


def work(job, text, folder):
    try:
        # A list of arguments, never a shell, so spoken text can't become a shell command.
        done = subprocess.run([shutil.which("ultron"), "operator", "run", "--mode", "work", "--json", *EXTRA, "--", text],
                              cwd=folder, capture_output=True, text=True, encoding="utf-8", errors="replace",
                              stdin=subprocess.DEVNULL, timeout=900)
        out = done.stdout
        try:
            data = json.loads(out[out.index("{"):])
            job.update(ok=data.get("terminal_state") == "completed", text=str(data.get("response") or data.get("stop_reason") or "")[:4000])
        except ValueError:
            job.update(ok=False, text=(out + done.stderr)[-1500:].strip())
    except subprocess.TimeoutExpired:
        job.update(ok=False, text="Stopped after 15 minutes.")
    except Exception as e:
        job.update(ok=False, text=f"{type(e).__name__}: {e}")
    job["state"] = "done"
    print(time.strftime("%H:%M"), "finished:", "ok" if job["ok"] else "not completed")


class Handler(BaseHTTPRequestHandler):
    timeout = 15

    def reply(self, code, data):
        b = json.dumps(data).encode()
        self.send_response(code)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(b)))
        self.end_headers()
        self.wfile.write(b)

    def do_POST(self):
        size = int(self.headers.get("Content-Length") or 0)
        ip = ipaddress.ip_address(self.client_address[0])
        if not 0 < size <= 8000 or not (ip.is_private or ip.is_loopback or ip in ipaddress.ip_network("100.64.0.0/10")):
            return self.reply(403, {})
        body, stamp = self.rfile.read(size), self.headers.get("X-Stamp", "")
        good = hmac.new(key().encode(), stamp.encode() + b"\n" + body, hashlib.sha256).hexdigest()
        now = time.time()
        with LOCK:
            for s in [s for s, t in SEEN.items() if now - t > 300]:
                del SEEN[s]
            fresh = stamp.split(".")[0].isdigit() and abs(now - int(stamp.split(".")[0])) < 120 and stamp not in SEEN
            if not hmac.compare_digest(good, self.headers.get("X-Sign", "")) or not fresh:
                return self.reply(403, {})
            SEEN[stamp] = now
        ask = json.loads(body)
        if ask.get("do") == "run":
            text = str(ask.get("text", "")).strip()[:2000]
            with LOCK:
                if any(j["state"] == "working" for j in JOBS.values()):
                    return self.reply(409, {})
                jid = secrets.token_hex(4)
                job = JOBS[jid] = {"state": "working", "ok": False, "text": ""}
            print(time.strftime("%H:%M"), "job from your watch:", text)
            threading.Thread(target=work, args=(job, text, FOLDER), daemon=True).start()
            return self.reply(200, {"id": jid})
        if ask.get("do") == "status":
            return self.reply(200, JOBS.get(ask.get("id"), {"state": "lost", "ok": False, "text": ""}))
        self.reply(200, {"state": "ready"})

    def log_message(self, *a):
        pass


if __name__ == "__main__":
    if not shutil.which("ultron"):
        sys.exit("Ultron was not found. Run: pip install ultron-vrce")
    FOLDER = str(Path(FOLDERS[0] if FOLDERS else ".").expanduser().resolve())
    if not Path(FOLDER).is_dir():
        sys.exit(f"No such folder: {FOLDER}")
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("10.255.255.255", 1)); addr = s.getsockname()[0]
    except OSError:
        addr = "127.0.0.1"
    print(f"Ultron works in: {FOLDER}\n\nIn Wrist AI, More, Ultron, enter:\n  PC address: {addr}\n  Key:        {key()}\n\nWaiting for your watch. Ctrl+C stops it.")
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
