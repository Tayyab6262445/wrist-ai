#!/usr/bin/env python3
"""Lets the Wrist AI watch shut down this PC.

    python wrist_pc.py

Only signed messages from your phone on the same Wi-Fi are accepted. Shut down waits one minute,
so "cancel PC shutdown" on the watch can still stop it. Stop this script with Ctrl+C.
Needs only Python.
"""
import hashlib, hmac, ipaddress, json, secrets, socket, subprocess, sys, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

PORT = 8765
KEY_FILE = Path.home() / ".wrist_pc_key"
SEEN, LOCK = {}, threading.Lock()
# Fixed commands only: nothing the phone sends ever becomes part of a command line.
if sys.platform == "win32":
    POWER = {"shutdown": ["shutdown", "/s", "/t", "60"], "cancel": ["shutdown", "/a"]}
elif sys.platform == "darwin":
    POWER = {"shutdown": ["osascript", "-e", 'tell app "System Events" to shut down']}
else:
    POWER = {"shutdown": ["shutdown", "-h", "+1"], "cancel": ["shutdown", "-c"]}


def key():
    if not KEY_FILE.exists():
        KEY_FILE.write_text(secrets.token_hex(8))
        try:
            KEY_FILE.chmod(0o600)
        except OSError:
            pass
    return KEY_FILE.read_text().strip()


def power(what):
    cmd = POWER.get(what)
    if not cmd:
        return {"error": "This PC can't do that from the script."}
    print(time.strftime("%H:%M"), "from your watch:", "shut down in one minute" if what == "shutdown" else "shutdown cancelled")
    try:
        done = subprocess.run(cmd, stdin=subprocess.DEVNULL, capture_output=True, text=True, timeout=20)
    except (OSError, subprocess.TimeoutExpired) as e:
        return {"error": f"The PC couldn't do it: {type(e).__name__}."}
    if done.returncode != 0 and what != "cancel":
        return {"error": "The PC refused. It may need admin rights for that."}
    return {"done": what}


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
        if ask.get("do") == "power":
            return self.reply(200, power(str(ask.get("what", ""))))
        self.reply(200, {"state": "ready"})

    def log_message(self, *a):
        pass


if __name__ == "__main__":
    s = socket.socket(socket.AF_INET, socket.SOCK_DGRAM)
    try:
        s.connect(("10.255.255.255", 1)); addr = s.getsockname()[0]
    except OSError:
        addr = "127.0.0.1"
    print(f"In Wrist AI, More, Your PC, enter:\n  PC address: {addr}\n  Key:        {key()}\n\nThe watch can now shut down this PC. Ctrl+C stops this script.")
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
