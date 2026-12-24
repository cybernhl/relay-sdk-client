"""Mock target API: echoes method/path/query/headers/body, counts requests."""
import json, threading
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs

count = 0
lock = threading.Lock()


class Handler(BaseHTTPRequestHandler):
    protocol_version = "HTTP/1.1"

    def log_message(self, *a):
        pass

    def _handle(self):
        global count
        parsed = urlparse(self.path)
        if parsed.path == "/__count":
            body = json.dumps({"count": count}).encode()
            return self._reply(200, body)
        length = int(self.headers.get("Content-Length") or 0)
        raw = self.rfile.read(length) if length else b""
        with lock:
            count += 1
            n = count
        try:
            body_obj = json.loads(raw.decode()) if raw else None
        except Exception:
            body_obj = raw.decode(errors="replace")
        echo = {
            "echo": True, "request_number": n, "method": self.command,
            "path": parsed.path, "query": parse_qs(parsed.query),
            "headers": {k: v for k, v in self.headers.items()},
            "body": body_obj,
        }
        self._reply(200, json.dumps(echo).encode())

    def _reply(self, status, body):
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    do_GET = _handle
    do_POST = _handle
    do_PUT = _handle
    do_DELETE = _handle


def main():
    import os
    port = int(os.environ.get("MOCK_PORT", "18081"))
    print(f"[mock] listening 127.0.0.1:{port}", flush=True)
    ThreadingHTTPServer(("127.0.0.1", port), Handler).serve_forever()


if __name__ == "__main__":
    main()
