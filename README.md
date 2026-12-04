# ES100 Audio Pro 3.6

Scope: ES100 and future XZ10. BTD700 excluded.

- Bluetooth and USB playback: the documented main analog volume field (0x0010 bytes 7–8) and command 0x0110 are used, with USB source volume (bytes 11–12) displayed separately. USB playback control through Classic is experimental and not physically validated; readback mismatch stops further commands. BLE remains read-only. USB cable alone does not establish the GAIA control connection.
- Rotary: confirmed hardware value drives the indicator. Upward target is limited to one step ahead of confirmed hardware state; one explicit final 0.5 dB increase may be sent after release, no delayed ramp. Latest downward target sent directly.
- EQ: draft, graph, verified full-array apply, local presets. USB format and charging controls retained.
- Source 100%: conditional one-time initialization only; never automatically unmutes. Existing Normal -15 dB / High -20 dB caps and device limit retained.

Reference: https://github.com/igorgarbuz/earstudio-mac/blob/main/Docs/ControlAudit.md (reverse-engineered protocol). CI tests do not establish physical audio output.
