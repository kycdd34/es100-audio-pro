# ES100 Audio Pro

Android companion for EarStudio ES100. XZ10 integration is a future target. BTD700 is out of scope.

## Audio control
- ES100 hardware main volume, rotary control, mute, EQ and DSP controls over the supported Classic control channel.
- Source volume target: 100%. Automatically attempts once per connection only when the ES100 Bluetooth playback route is verified, playback is idle, the device reports mute and -60 dB main volume, and Android volume is adjustable. Checks readback before and after; attempts to restore the previous Android volume on mismatch. Never automatically unmutes or repeatedly raises a manually lowered volume.
- Android absolute volume can couple source and hardware volume. Independent output is not physically validated. Do not treat a reported dB value as an acoustic safety guarantee.
- USB hardware volume and BLE writes remain unsupported. Bluetooth source 100% is not a guarantee of bit-perfect playback.
- Builds execute protocol fixtures and volume-policy tests.
