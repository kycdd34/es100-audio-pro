# ES100 Audio Pro 3.5

Current Android development scope: ES100, later XZ10; BTD700 excluded. Existing rotary design retained.

- Dial: continuous coalesced user gestures, verified readback, direct decrease, bounded increases. No queued increases after release. USB displayed volume is a separate read-only field.
- EQ: local 11-value draft, live graph, full-array explicit apply (0x0144), device readback 0x0050, named local presets. Enable and Q use independent verified writes.
- USB: Classic control first even during USB playback; BLE fallback is read-only. Android route and ES100 input are separate. USB format (0x01A0) and charging (0x0151) controls use recovered documented mappings. USB format may require restart; no automatic restart. USB-specific analog volume write mapping is unverified and not implemented.
- Digital source 100% target only under previously verified mute/idle/-60 dB conditions; never automatically unmutes.
- Protocol fixtures and volume policy tests run in CI. Physical device verification is pending for new features.

Protocol reference: https://github.com/igorgarbuz/earstudio-mac/blob/main/Docs/Protocol.md and ControlAudit.md (reverse-engineered, not vendor API).
