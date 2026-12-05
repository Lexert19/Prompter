#!/usr/bin/env python3
import asyncio
import json
import logging
import signal
import sys

import httpx
import websockets
from websockets.exceptions import ConnectionClosed

logging.basicConfig(level=logging.INFO,
                    format="%(asctime)s %(levelname)s %(name)s %(message)s")


class NodeConfig:
    def __init__(self, path: str):
        with open(path, "r", encoding="utf-8") as f:
            data = json.load(f)

        self.path = path
        self.name = data.get("name", path)
        self.node_id = self._require(data, "node_id")
        self.auth_token = self._require(data, "auth_token")
        self.base_url = data.get("base_url", "http://localhost:8080")
        self.api_key = self._require(data, "api_key")
        self.upstream_url = data.get(
            "upstream_url", "https://openrouter.ai/api/v1/chat/completions")
        self.default_model = data.get("default_model")
        self.model_map = data.get("model_map", {})
        self.extra_headers = data.get("extra_headers", {})
        self.timeout_seconds = float(data.get("timeout_seconds", 120))

    @staticmethod
    def _require(data: dict, key: str) -> str:
        if key not in data or not data[key]:
            raise SystemExit(f"Missing required config key: {key}")
        return data[key]

    @property
    def ws_url(self) -> str:
        ws_base = self.base_url.replace("http://", "ws://").replace("https://", "wss://")
        return f"{ws_base}/tunnel/{self.node_id}"


class NodeClient:
    def __init__(self, cfg: NodeConfig):
        self.cfg = cfg
        self.log = logging.getLogger(f"node:{cfg.name}")

    async def call_upstream(self, payload: dict) -> str:
        body = {k: v for k, v in payload.items()
                if k not in ("correlationId", "nodeId")}

        model = body.get("model") or self.cfg.default_model
        if model:
           mapped_model = self.cfg.model_map.get(model, model)
           body["model"] = mapped_model
           self.log.info(
               "upstream model: requested=%s mapped=%s",
               model, mapped_model
           )

        body["stream"] = False

        headers = {
            "Authorization": f"Bearer {self.cfg.api_key}",
            "Content-Type": "application/json",
        }
        headers.update(self.cfg.extra_headers)

        async with httpx.AsyncClient(timeout=self.cfg.timeout_seconds) as client:
            r = await client.post(self.cfg.upstream_url, headers=headers, json=body)
            try:
                returned_model = r.json().get("model")
            except (ValueError, AttributeError):
                returned_model = None

                self.log.info(
                    "upstream response: status=%s model=%s",
                    r.status_code, returned_model
                )

            if r.status_code >= 400:
                self.log.warning("upstream %s: %s", r.status_code, r.text[:300])
                return json.dumps({
                    "error": {
                        "message": f"upstream error {r.status_code}",
                        "type": "upstream_error",
                        "detail": r.text,
                    }
                })
            return r.text

    async def handle_message(self, ws, raw: str):
        try:
            msg = json.loads(raw)
        except json.JSONDecodeError:
            self.log.warning("non-JSON from server: %r", raw[:200])
            return

        corr_id = msg.get("correlationId")
        if not corr_id:
            self.log.warning("missing correlationId: %r", msg)
            return

        self.log.info("-> request %s model=%s", corr_id, msg.get("model"))

        try:
            result = await self.call_upstream(msg)
        except Exception as e:
            self.log.exception("upstream call failed")
            result = json.dumps({"error": {"message": str(e)}})

        await ws.send(json.dumps({"correlationId": corr_id, "result": result}))
        self.log.info("<- response %s (%d B)", corr_id, len(result))

    async def run_forever(self):
        backoff = 1
        while True:
            try:
                self.log.info("connecting to %s", self.cfg.ws_url)
                async with websockets.connect(
                    self.cfg.ws_url,
                    additional_headers={
                        "Authorization": f"Bearer {self.cfg.auth_token}"},
                    ping_interval=20,
                    ping_timeout=20,
                    max_size=16 * 1024 * 1024,
                ) as ws:
                    self.log.info("connected")
                    backoff = 1
                    async for raw in ws:
                        await self.handle_message(ws, raw)

            except ConnectionClosed as e:
                self.log.warning("disconnected (%s). reconnect in %ss", e, backoff)
            except Exception:
                self.log.exception("loop error. reconnect in %ss", backoff)

            await asyncio.sleep(backoff)
            backoff = min(backoff * 2, 60)


def _cancel(*_):
    raise SystemExit(0)


def main():
    if len(sys.argv) != 2:
        print("usage: python node_tunnel.py <config.json>", file=sys.stderr)
        sys.exit(2)

    cfg = NodeConfig(sys.argv[1])
    client = NodeClient(cfg)

    signal.signal(signal.SIGINT, _cancel)
    signal.signal(signal.SIGTERM, _cancel)
    try:
        asyncio.run(client.run_forever())
    except SystemExit:
        logging.getLogger(f"node:{cfg.name}").info("stopped.")


if __name__ == "__main__":
    main()