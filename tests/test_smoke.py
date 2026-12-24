import sys, pathlib
sys.path.insert(0, str(pathlib.Path(__file__).resolve().parents[1]))
from relay_sdk_client.sdk import RelayClientSdk  # noqa
from relay_sdk_client.client import Client  # noqa
from relay_sdk_client.common import Identity
from relay_sdk_client.server_group import (
    CertificateError, EpochAuthority, GroupClient, ServerGroup,
    SimulatedServerNode, issue_member_certificate, make_kv_payload,
    make_switch_announcement)

def test_failover_rekey_state_continuity():
    # SPEC 19.5/19.6: primary killed -> LWT + heartbeat threshold ->
    # epoch-fenced switch to backup, rekey, unfinished txn failed,
    # new txn completes with seq/quota continuity (simulated transport)
    now, far = 1_800_000_000_000, 1_800_086_400_000
    market = Identity("marketplace")
    primary, backup = Identity("server-1"), Identity("server-2")
    group = ServerGroup("group-1", "seller-1",
                        Identity.from_pub("marketplace", market.pub_b64))
    cert1 = issue_member_certificate(market, "seller-1", "server-1",
                                     primary.pub_b64, "primary", 0,
                                     "group-1", far, now_ms=now)
    cert2 = issue_member_certificate(market, "seller-1", "server-2",
                                     backup.pub_b64, "backup", 1,
                                     "group-1", far, now_ms=now)
    group.add_member(cert1, now_ms=now); group.add_member(cert2, now_ms=now)
    node1 = SimulatedServerNode(primary, cert1, group=group)
    node2 = SimulatedServerNode(backup, cert2, group=group)
    client = GroupClient(Identity("client-1"), group,
                         heartbeat_fail_threshold=3)
    client.register_node(node1, now_ms=now)
    client.register_node(node2, now_ms=now)
    try:  # uncertified server never enters the group list
        client.register_node(SimulatedServerNode(Identity("rogue"), None,
                                                 group=group), now_ms=now)
        raise AssertionError("rogue accepted")
    except CertificateError:
        pass
    auth = EpochAuthority(market)
    lease = auth.issue_epoch("group-1", "server-1", now_ms=now)
    client.connect_initial(make_switch_announcement(primary, lease,
                                                    now_ms=now), now_ms=now)
    assert client.active_server == "server-1"
    node1.store.open_session("client-1", "session-1", quota_total=100)
    payload = make_kv_payload("POST", "/echo", body=b"\x00\xff")
    assert client.send_txn("txn-1", payload)["state_seq"] == 1
    key_before = client.session_key_fingerprint
    client.sync_context_to_backups()
    client.begin_txn("txn-unfinished")
    node1.kill()
    client.mark_presence("server-1", online=False, source="lwt")
    for _ in range(3):
        client.record_heartbeat("server-1", ok=False)
    assert client.auto_failover(auth, now_ms=now) == "server-2"
    assert client.session_key_fingerprint not in (None, key_before)  # rekey
    assert "txn-unfinished" in client.failed_txns  # failed, not retried
    resp = client.send_txn("txn-2", payload)
    assert resp["server_id"] == "server-2" and resp["state_seq"] == 2

if __name__ == "__main__":
    test_failover_rekey_state_continuity(); print("ok")
