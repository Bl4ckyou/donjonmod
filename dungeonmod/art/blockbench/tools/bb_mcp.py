"""Petit client JSON-RPC pour le serveur MCP Blockbench (port 3000 par défaut).

Usage CLI (compatible avec les scripts historiques) :
    python3 bb_mcp.py risky_eval '{"code":"..."}'
    python3 bb_mcp.py export_model '{"codec_id":"project"}'

Usage Python :
    from bb_mcp import call_tool, eval_js
    result = eval_js("JSON.stringify({ok:true})")
"""
from __future__ import annotations

import base64
import json
import os
import sys
import urllib.request

URL = os.environ.get("BB_MCP_URL", "http://127.0.0.1:3000/bb-mcp")


def _req(method, params=None, session=None, notif=False):
    body = {"jsonrpc": "2.0", "method": method, "params": params or {}}
    if not notif:
        body["id"] = 1
    data = json.dumps(body).encode()
    headers = {"Content-Type": "application/json", "Accept": "application/json, text/event-stream"}
    if session:
        headers["Mcp-Session-Id"] = session
    req = urllib.request.Request(URL, data=data, headers=headers, method="POST")
    with urllib.request.urlopen(req, timeout=120) as resp:
        sid = resp.headers.get("Mcp-Session-Id")
        raw = resp.read().decode()
        if raw.startswith("event:"):
            lines = [line for line in raw.splitlines() if line.startswith("data:")]
            raw = lines[-1][5:] if lines else "{}"
        try:
            return json.loads(raw) if raw else {}, sid
        except Exception:
            return {"raw": raw}, sid


class BlockbenchSession:
    """Session MCP réutilisable (plus rapide pour plusieurs appels)."""

    def __init__(self):
        self.sid = None

    def call(self, tool, args=None):
        if self.sid is None:
            _, self.sid = _req(
                "initialize",
                {
                    "protocolVersion": "2025-03-26",
                    "capabilities": {},
                    "clientInfo": {"name": "donjoncraft-bb-tools", "version": "1.0"},
                },
            )
            _req("notifications/initialized", {}, self.sid, notif=True)
        out, _ = _req("tools/call", {"name": tool, "arguments": args or {}}, self.sid)
        if "error" in out:
            raise RuntimeError(f"MCP {tool}: {out['error']}")
        return out

    def eval_js(self, code):
        out = self.call("risky_eval", {"code": code})
        text = out["result"]["content"][0]["text"]
        try:
            value = json.loads(text)
        except Exception:
            value = text
        if isinstance(value, str):
            try:
                return json.loads(value)
            except Exception:
                return value
        return value

    def export_model(self, codec_id=None, path=None, overwrite=True, max_content_length=2_000_000):
        args = {"max_content_length": max_content_length, "result_format": "text"}
        if codec_id:
            args["codec_id"] = codec_id
        if path:
            args["path"] = path
            args["overwrite"] = overwrite
        out = self.call("export_model", args)
        text = out["result"]["content"][0]["text"]
        data = json.loads(text)
        return data


_SESSION = None


def session():
    global _SESSION
    if _SESSION is None:
        _SESSION = BlockbenchSession()
    return _SESSION


def call_tool(tool, args=None):
    return session().call(tool, args)


def eval_js(code):
    return session().eval_js(code)


def export_model(**kwargs):
    return session().export_model(**kwargs)


def create_texture_from_png(name, png_path, width, height):
    """Crée une texture dans le projet courant à partir d'un PNG du dépôt."""
    with open(png_path, "rb") as f:
        b64 = base64.b64encode(f.read()).decode("ascii")
    # Le format Bedrock utilise les dimensions UV du projet : pas de uv_width/height ici.
    args = {
        "name": name,
        "width": width,
        "height": height,
        "data": f"data:image/png;base64,{b64}",
    }
    return session().call("create_texture", args)


def main():
    tool = sys.argv[1]
    args = json.loads(sys.argv[2]) if len(sys.argv) > 2 else {}
    if tool == "list":
        out, _ = _req("tools/list", {}, None)
    else:
        out = call_tool(tool, args)
    print(json.dumps(out, ensure_ascii=False))


if __name__ == "__main__":
    main()
