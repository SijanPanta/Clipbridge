# ClipBridge protocol

Version 1 uses HTTPS on a local TCP port and JSON request bodies.

## Discovery

The PC registers an mDNS service:

- Type: `_clipbridge._tcp.local.`
- TXT values: `id`, `name`, `fp`, `v`

`fp` is the first 16 uppercase hex characters of SHA-256 over the DER-encoded TLS certificate.

## Trust model

The phone calls `GET /api/v1/info` with temporary certificate verification disabled and compares the service certificate fingerprint with the fingerprint reported by the PC. The phone then pins that certificate for later requests.

There is no PIN, bearer token, or client authentication. Any client that can reach the HTTPS port on the LAN can call every endpoint. The fingerprint check protects against a wrong PC only when the user verifies it out of band.

## Endpoints

All endpoints are below `/api/v1`.

- `GET /info` — device ID, name, protocol version, certificate fingerprint.
- `GET /status` — device ID, name, protocol version, timestamp.
- `GET /clipboard` — returns `{"type": "text", "text": "...", "deviceId": "...", "timestamp": "..."}`.
- `PUT /clipboard` — body `{"type": "text", "text": "..."}`; writes the PC clipboard.

Plain text is limited to 1 MiB. Non-text clipboard types are rejected in version 1.
