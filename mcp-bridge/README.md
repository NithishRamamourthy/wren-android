# Wren phone bridge (stdio)

**This needs the [Wren app](https://github.com/NithishRamamourthy/wren-android) on your Android phone.** Wren lets AI agents read your screen, tap and type, and asks before anything risky. No root, no adb.

Wren's phone tools (read the screen, tap, type, scroll, open apps, screenshots, notifications, the background browser…) are an MCP server inside the Wren app on your Android phone. This bridge speaks MCP over stdio and passes every request on to Wren, for any MCP client that starts servers as a command. It has no dependencies (Node 18+). It isn't published to npm: run it from a clone of this repository, so `/path/to/wren-android` below is where you put that.

## From a computer (over Tailscale)

With the phone and the computer on the same tailnet, switch on **Settings → Phone tools in your own sessions → Phone tools on Tailscale** in Wren. It shows the phone's address. Then:

```bash
claude mcp add -s user phone -e WREN_URL=http://<phone's Tailscale address>:8785 -- node /path/to/wren-android/mcp-bridge/bridge.mjs
```

Or in any MCP client's config:

```json
{
  "mcpServers": {
    "phone": {
      "command": "node",
      "args": ["/path/to/wren-android/mcp-bridge/bridge.mjs"],
      "env": { "WREN_URL": "http://<phone's Tailscale address>:8785" }
    }
  }
}
```

The first time the agent uses a phone tool, the phone asks you to pair this computer, on a card that names it and its Tailscale address. Approve it and the bridge keeps the key it gets in your settings folder (`~/.config/wren-phone-bridge/keys.json`, or `%APPDATA%\wren-phone-bridge\keys.json` on Windows), so later starts need no card. Remove the computer in Wren's Settings and its key stops working: the next call asks to pair again.

## On the phone itself (Termux)

```bash
WREN_TOKEN=<token from Wren's Settings> node /path/to/wren-android/mcp-bridge/bridge.mjs
```

Most agents on the phone connect to `http://127.0.0.1:8785/mcp` directly instead: Wren's Settings give the command for Claude Code, Codex, OpenCode, Antigravity, Grok, Copilot and Pi.

## Settings

- `WREN_URL`: Wren's address, `http://127.0.0.1:8785` if not set (with or without `/mcp`).
- `WREN_TOKEN`: a token to use instead of pairing (with or without `Bearer `).

When Wren can't be reached, the bridge still lists the tools (from `tools.json`, a copy of Wren's list) and each call says why it couldn't run.

Wren is an independent project, not made by or affiliated with Anthropic, OpenAI, Google or xAI.
