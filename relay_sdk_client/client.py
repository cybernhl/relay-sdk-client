"""Client (MQTT client2): local HTTP entry with token auth, two-stage relay,
allowlist-checked execution of processed KV, dedupe, signed receipts, session limits."""
import base64, http.client, json, os, threading, time
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import urlparse, parse_qs, urlencode

from .common import (CryptoFailure, decrypt_envelope, log,
                     make_encrypted_envelope, make_receipt, new_id, sign_obj)
from .peer import Peer, load_peer_cfg

HOP_BY_HOP = {"host", "content-length", "connection", "transfer-encoding",
              "keep-alive", "proxy-authorization", "te", "trailer", "upgrade"}


def strip_hop(headers: dict) -> dict:
    return {k: v for k, v in headers.items() if k.lower() not in HOP_BY_HOP}


class Client(Peer):
    role = "client"

    def __init__(self, cfg, ident_cfg):
        super().__init__(cfg, ident_cfg)
        self.pending = {}         # (txn_id, phase) -> [Event, envelope]
        self.executed = set()     # txn_ids already executed (dedupe)
        self.lock = threading.Lock()
        self.txn_done = 0
        self.end_sent = False
        self.semaphore = threading.Semaphore(cfg["session"]["max_concurrent_txns"])
        # Dry-run/println mode: pretend to POST, print processed KV, return a
        # simulated response. No network egress. RELAY_DRY_RUN=1 or cfg dry_run.
        self.dry_run = bool(cfg.get("dry_run")) or \
            os.environ.get("RELAY_DRY_RUN", "").lower() in ("1", "true", "yes")

    def reset_session_state(self):
        with self.lock:
            self.pending.clear()
            self.executed.clear()
            self.txn_done = 0
            self.end_sent = False

    def registration_payload(self):
        return {
            "id": self.id, "role": "client", "service": "api-processing",
            "need_payload_bytes": 65536, "need_concurrent_txns": 4,
        }

    def real_subscriptions(self):
        p, cid = self.prefix, self.id
        return [f"{p}/{cid}/prepare/resp", f"{p}/{cid}/process-response/resp",
                f"{p}/{self.handshake['peer_id']}/presence"]

    def on_real_msg(self, topic, payload, props):
        phase = payload.get("phase")
        if phase not in ("prepared-request", "processed-response"):
            return
        # QoS1 transport duplicate of an already-received response: ignore
        # before decrypt so legit redelivery is not mistaken for replay attack.
        with self.lock:
            entry0 = self.pending.get((payload.get("txn_id"), phase))
            if entry0 is not None and entry0[1] is not None:
                log(self.id, f"dedupe duplicate {phase} txn={payload.get('txn_id')} ignored")
                return
        try:
            payload = decrypt_envelope(self.peer_identity, self.crypto, payload,
                                       expect_phase=phase)
        except CryptoFailure as e:
            self.abort_crypto(e)
            # wake pending rpc waiters so HTTP callers fail fast
            with self.lock:
                for entry in self.pending.values():
                    entry[0].set()
            return
        key = (payload["txn_id"], phase)
        with self.lock:
            entry = self.pending.get(key)
            if entry is None:
                log(self.id, f"dedupe/unknown {phase} txn={payload['txn_id']} ignored")
                return
            if entry[1] is not None:
                log(self.id, f"dedupe duplicate {phase} txn={payload['txn_id']} ignored")
                return
            entry[1] = payload
            entry[0].set()

    def rpc(self, txn, phase, resp_phase, topic, resp_topic, payload, context=None, timeout=15):
        entry = [threading.Event(), None]
        with self.lock:
            self.pending[(txn, resp_phase)] = entry
        env = make_encrypted_envelope(self.identity, self.crypto, txn, phase, self.id,
                                      self.handshake["peer_id"], payload, context=context)
        self.real_mqtt.publish(topic, env, response_topic=resp_topic,
                               correlation=f"{txn}:{phase}")
        if not entry[0].wait(timeout):
            raise TimeoutError(f"{phase} timeout txn={txn}")
        if entry[1] is None:
            raise ConnectionError(f"session aborted during {phase} txn={txn}")
        return entry[1]

    def execute_prepared(self, txn, prepared):
        """Allowlist check then actually call target API. Returns raw response payload."""
        url = prepared["url"]
        parsed = urlparse(url)
        allow = self.cfg["allowlist"]  # list of "host:port"
        hostport = f"{parsed.hostname}:{parsed.port or (443 if parsed.scheme=='https' else 80)}"
        if hostport not in allow and not self.dry_run:
            return {"status": 0, "headers": {}, "body_b64": "", "duration_ms": 0,
                    "error": {"code": "allowlist_rejected", "message": f"{hostport} not in allowlist"}}
        with self.lock:
            if txn in self.executed:
                return {"status": 0, "headers": {}, "body_b64": "", "duration_ms": 0,
                        "error": {"code": "duplicate_execute_blocked", "message": txn}}
            self.executed.add(txn)
        headers = {}
        for k, vals in strip_hop(prepared.get("headers", {})).items():
            if "\r" in k or "\n" in k or any("\r" in v or "\n" in v for v in vals):
                return {"status": 0, "headers": {}, "body_b64": "", "duration_ms": 0,
                        "error": {"code": "header_injection", "message": k}}
            headers[k] = ", ".join(vals)
        body = base64.b64decode(prepared.get("body_b64", ""))
        path = parsed.path or "/"
        query = dict(parse_qs(parsed.query))
        for k, vals in prepared.get("query", {}).items():
            query[k] = vals
        if query:
            path += "?" + urlencode(query, doseq=True)
        start = time.time()
        if self.dry_run:
            full_url = f"{parsed.scheme}://{hostport}{path}"
            body_text = body.decode("utf-8", "replace")
            print(f"[println] {prepared['method']} {full_url} "
                  f"headers={json.dumps(headers, ensure_ascii=False)} "
                  f"body={body_text}", flush=True)
            log(self.id, f"dry-run simulated execute txn={txn} "
                         f"{prepared['method']} {full_url}")
            sim = {"simulated": True, "dry_run": True,
                   "method": prepared["method"], "url": full_url,
                   "headers": headers, "query": query, "body": body_text}
            return {"status": 200,
                    "headers": {"Content-Type": ["application/json"],
                                "X-Relay-Dry-Run": ["simulated"]},
                    "body_b64": base64.b64encode(
                        json.dumps(sim, ensure_ascii=False).encode()).decode(),
                    "duration_ms": int((time.time() - start) * 1000),
                    "error": None}
        try:
            conn_cls = http.client.HTTPSConnection if parsed.scheme == "https" else http.client.HTTPConnection
            conn = conn_cls(parsed.hostname, parsed.port, timeout=prepared.get("execute_timeout_ms", 10000) / 1000)
            conn.request(prepared["method"], path, body=body, headers=headers)
            resp = conn.getresponse()
            resp_body = resp.read()
            resp_headers = {}
            for k, v in resp.getheaders():
                resp_headers.setdefault(k, []).append(v)
            conn.close()
            if resp.status in (301, 302, 303, 307, 308):
                loc = resp_headers.get("Location", [""])[0]
                lp = urlparse(loc)
                lhp = f"{lp.hostname}:{lp.port or (443 if lp.scheme=='https' else 80)}" if lp.hostname else ""
                if lp.hostname and lhp not in allow:
                    return {"status": 0, "headers": {}, "body_b64": "",
                            "duration_ms": int((time.time() - start) * 1000),
                            "error": {"code": "redirect_outside_allowlist", "message": loc}}
            return {"status": resp.status, "headers": strip_hop(resp_headers),
                    "body_b64": base64.b64encode(resp_body).decode(),
                    "duration_ms": int((time.time() - start) * 1000), "error": None}
        except Exception as e:
            return {"status": 0, "headers": {}, "body_b64": "",
                    "duration_ms": int((time.time() - start) * 1000),
                    "error": {"code": "execute_failed", "message": str(e)}}

    def relay_request(self, method, url, headers, body: bytes):
        """Full two-stage flow. Returns (status, headers dict, body bytes)."""
        if not self.session_ready.is_set():
            return 503, {"Content-Type": ["application/json"]}, b'{"error":"session_not_ready"}'
        max_txns = self.handshake["session"]["max_txns"]
        with self.lock:
            if self.txn_done >= max_txns:
                return 503, {"Content-Type": ["application/json"]}, b'{"error":"session_txn_limit"}'
        if not self.semaphore.acquire(timeout=10):
            return 429, {"Content-Type": ["application/json"]}, b'{"error":"too_many_concurrent"}'
        try:
            txn = new_id("t-")
            sid = self.handshake["peer_id"]
            p = self.prefix
            parsed = urlparse(url)
            req_payload = {
                "method": method, "url": url,
                "headers": strip_hop(headers),
                "query": parse_qs(parsed.query),
                "body_b64": base64.b64encode(body).decode(),
            }
            prepared_env = self.rpc(txn, "prepare-request", "prepared-request",
                                    f"{p}/{sid}/prepare/req", f"{p}/{self.id}/prepare/resp",
                                    req_payload)
            prepared = prepared_env["payload"]
            raw_resp = self.execute_prepared(txn, prepared)
            processed_env = self.rpc(txn, "process-response", "processed-response",
                                     f"{p}/{sid}/process-response/req",
                                     f"{p}/{self.id}/process-response/resp",
                                     raw_resp, context=prepared_env.get("context"))
            receipt = make_receipt(self.identity, self.handshake["match_id"], txn,
                                   prepared, raw_resp)
            self.send_receipt(receipt)
            with self.lock:
                self.txn_done += 1
                done = self.txn_done
            log(self.id, f"txn {txn} done status={processed_env['payload']['status']} "
                         f"count={done}/{max_txns}")
            self.save_status("ready", {"txn_done": done})
            if done >= max_txns:
                self.end_session("max_txns_reached")
            out = processed_env["payload"]
            return out["status"], strip_hop(out.get("headers", {})), \
                base64.b64decode(out.get("body_b64", ""))
        finally:
            self.semaphore.release()

    def end_session(self, reason):
        # Notify server over broker real presence (both detached from init),
        # then reconnect init to flush receipts + session-end (SPEC 18.6).
        try:
            self.real_mqtt.publish(
                f"{self.prefix}/{self.id}/presence",
                sign_obj(self.identity, {"type": "session-end-notice",
                                         "match_id": self.handshake["match_id"],
                                         "reason": reason}))
        except Exception as e:
            log(self.id, f"presence session-end notice failed: {e}")
        self.end_session_via_init(reason)


def make_handler(client: Client, cfg):
    class Handler(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"

        def log_message(self, *a):
            pass

        def _handle(self):
            if self.headers.get("X-Local-Token") != cfg["local_token"]:
                return self._reply(401, b'{"error":"bad_local_token"}')
            length = int(self.headers.get("Content-Length") or 0)
            body = self.rfile.read(length) if length else b""
            target = self.headers.get("X-Target-Url") or (cfg["default_target_base"] + self.path)
            headers = {}
            for k, v in self.headers.items():
                if k.lower() in ("x-local-token", "x-target-url"):
                    continue
                headers.setdefault(k, []).append(v)
            try:
                status, resp_headers, resp_body = client.relay_request(
                    self.command, target, headers, body)
            except Exception as e:
                log(client.id, f"relay error: {e}")
                return self._reply(502, json.dumps({"error": str(e)}).encode())
            self._reply(status, resp_body, resp_headers)

        def _reply(self, status, body, headers=None):
            self.send_response(status)
            for k, vals in (headers or {}).items():
                for v in vals:
                    self.send_header(k, v)
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)

        do_GET = _handle
        do_POST = _handle
        do_PUT = _handle
        do_DELETE = _handle

    return Handler


def main():
    cfg, ident = load_peer_cfg("client-1")
    client = Client(cfg, ident)
    client.start_init()
    server = ThreadingHTTPServer(("127.0.0.1", cfg["client_http_port"]),
                                 make_handler(client, cfg))
    log(client.id, f"local HTTP entry 127.0.0.1:{cfg['client_http_port']} dry_run={client.dry_run}")
    try:
        server.serve_forever()
    except KeyboardInterrupt:
        pass


if __name__ == "__main__":
    main()
