# SPDX-License-Identifier: GPL-3.0-or-later
# A stand-in for the runtime service (docs/runtime/service-protocol.md) for test_runtime_client:
# prints ready, answers "search" with two results, "dialog" with a dialog it waits to have answered,
# "details" with a site's check, "links" with some and, after "more", the rest, "crash" by exiting, anything else with an error.
import json, sys

print(json.dumps({"event": "ready", "protocol": 1}), flush=True)
waiting = {}
cancelled = looking = ""
for line in sys.stdin:
    req = json.loads(line)
    op, rid = req.get("op"), req.get("id")
    if op == "search":
        for n in ("One", "Two"):
            print(json.dumps({"id": rid, "event": "result", "name": n, "url": "u/" + n}), flush=True)
        print(json.dumps({"event": "done", "id": rid, "ok": True}), flush=True)
    elif op == "details":  # a site with a check; "open" gets past it some other way
        print(json.dumps({"id": rid, "event": "site_check", "message": "This site asks"}), flush=True)
        ok = req.get("url") == "open"
        if not ok:
            print(json.dumps({"id": rid, "event": "error", "type": "cloudflare_check", "message": "This site asks"}), flush=True)
        print(json.dumps({"event": "done", "id": rid, "ok": ok}), flush=True)
    elif op == "links":  # some at once; the rest after the next request, whatever it is
        for u in ("a", "b", "a"):
            print(json.dumps({"id": rid, "event": "link", "name": u, "url": "https://x/" + u}), flush=True)
        print(json.dumps({"id": rid, "event": "site_check", "message": "This site asks"}), flush=True)
        looking = rid
    elif op == "more":
        print(json.dumps({"id": looking, "event": "link", "name": "c", "url": "https://x/c"}), flush=True)
        print(json.dumps({"id": looking, "event": "subtitle", "name": "en", "url": "https://x/s"}), flush=True)
        print(json.dumps({"event": "done", "id": looking, "ok": True}), flush=True)
        print(json.dumps({"event": "done", "id": rid, "ok": True}), flush=True)
    elif op == "cancelled?":
        print(json.dumps({"id": rid, "event": "result", "name": cancelled}), flush=True)
        print(json.dumps({"event": "done", "id": rid, "ok": True}), flush=True)
    elif op == "dialog":
        waiting[7] = rid
        print(json.dumps({"id": rid, "event": "dialog", "dialog": 7, "title": "T"}), flush=True)
    elif op == "answer":
        rid = waiting.pop(req.get("dialog"), None)
        ok = req.get("button") == "positive"
        print(json.dumps({"event": "done", "id": rid, "ok": ok}), flush=True)
    elif op == "crash":
        sys.exit(3)
    elif op == "cancel":
        cancelled = req.get("target")
    else:
        print(json.dumps({"id": rid, "event": "error", "message": "unknown op " + str(op)}), flush=True)
        print(json.dumps({"event": "done", "id": rid, "ok": False}), flush=True)
