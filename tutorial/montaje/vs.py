# Cliente minimo del MCP local de VoiceStudio (127.0.0.1:3900)
import json, sys, urllib.request
U = "http://127.0.0.1:3900/mcp/"
H = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream", "X-OmniVoice-Client-Id": "claude-code"}
def post(body, sid=None, timeout=3600):
    h = dict(H)
    if sid: h["mcp-session-id"] = sid
    r = urllib.request.urlopen(urllib.request.Request(U, json.dumps(body).encode(), h), timeout=timeout)
    raw = r.read().decode("utf-8", "replace")
    return r.headers.get("mcp-session-id"), raw
def session():
    sid, _ = post({"jsonrpc": "2.0", "id": 1, "method": "initialize", "params": {"protocolVersion": "2025-03-26", "capabilities": {}, "clientInfo": {"name": "cc", "version": "1"}}})
    post({"jsonrpc": "2.0", "method": "notifications/initialized"}, sid)
    return sid
def call(sid, name, args, timeout=3600):
    _, raw = post({"jsonrpc": "2.0", "id": 2, "method": "tools/call", "params": {"name": name, "arguments": args}}, sid, timeout)
    for l in raw.splitlines():
        l = l[6:] if l.startswith("data: ") else l
        if l.startswith("{"):
            res = json.loads(l)
            if "result" in res:
                return "\n".join(c.get("text", "") for c in res["result"].get("content", []))
            return json.dumps(res)
    return raw
if __name__ == "__main__":
    sid = session()
    print(call(sid, sys.argv[1], json.loads(sys.argv[2]) if len(sys.argv) > 2 else {}))
