# Wecandoit MCP host bridge

A separate JVM service that connects to a remote MCP Streamable HTTP server using the official Kotlin MCP SDK. It is deliberately not packaged into the Android APK: the Android app can call this bridge over HTTPS, while the bridge owns MCP transport and tool policy.

## Run

Requires JDK 17+ and Gradle 8.14.3+.

Required environment:
- `WECANDOIT_API_TOKEN`: random API bearer token, at least 24 characters.
- `MCP_SERVER_URL`: remote MCP Streamable HTTP endpoint. Must be HTTPS; plain HTTP is allowed only for localhost/127.0.0.1.
- `MCP_SERVER_TOKEN`: optional bearer token forwarded to the MCP server.
- `MCP_ALLOWED_TOOLS`: comma-separated exact tool names. Empty means deny all.
- `MCP_WRITE_TOOLS`: subset of allowed tools that require a second approval token.
- `WECANDOIT_APPROVAL_TOKEN`: separate approval secret required for tools in `MCP_WRITE_TOOLS`.
- `PORT`: optional listen port (default 8787).

Start with `gradle run` (or generate a wrapper with `gradle wrapper` first). Place the service behind a TLS reverse proxy before exposing it outside loopback/private networks. Do not put either service token in source control or APK resources.

## API

- `GET /health` — unauthenticated process/configuration health.
- `GET /v1/tools` — bearer-authenticated allowlisted tool catalogue.
- `POST /v1/tools/{name}/call` — bearer-authenticated tool call with a JSON object body. Write tools additionally require `X-Wecandoit-Approval`.

The bridge opens an MCP session for each request, closes it afterwards, and forwards only exact allowlisted tool names. The approval token is checked separately and in constant time. Tool arguments are not interpreted as shell commands by this bridge.

## Current boundary

This is the first host-side MCP adapter slice. It does not yet connect OpenHands, provide a filesystem workspace, or execute shell/Gradle commands. Those capabilities require a separately sandboxed agent worker and must not be enabled by adding broad MCP tool permissions.
