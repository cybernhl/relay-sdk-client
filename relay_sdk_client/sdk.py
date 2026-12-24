"""Client SDK facade: ack/handshake/completion handled internally;
integrators only see session state and relay_request."""
from .client import Client

class RelayClientSdk:
    def __init__(self, cfg, ident_cfg):
        self._peer = Client(cfg, ident_cfg)
    def start(self):
        self._peer.start_init(); return self
    @property
    def session_ready(self):
        return self._peer.session_ready.is_set()
    @property
    def match_outcome(self):
        return "ready" if self.session_ready else getattr(self._peer, "_sdk_state", "pending")
    def relay_request(self, method, url, headers, body):
        return self._peer.relay_request(method, url, headers, body)
