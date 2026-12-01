# ClipBridge

ClipBridge shares plain-text clipboard content between an Android phone and a PC on the same Wi-Fi. The Android app provides two Quick Settings tiles: **PC send** and **PC get**.

## PC companion

Requires Python 3.11 or newer.

```bash
cd pc
python3 -m venv .venv
source .venv/bin/activate
pip install -e .
python -m clipbridge
```

Linux also needs `xclip` or `xsel` for clipboard access:

```bash
sudo apt install xclip
```

The tray menu shows the local address and certificate fingerprint, and quits the app. If a system tray is unavailable, the app switches to terminal mode; press Ctrl+C to stop.

For a headless run:

```bash
python -m clipbridge --no-tray
```

## Autostart

On this PC the companion runs as the systemd user service `clipbridge.service`, enabled at login:

```bash
systemctl --user status clipbridge
systemctl --user restart clipbridge
journalctl --user -u clipbridge -n 20 --no-pager
```

The saved connection survives a PC reboot and an ordinary phone reboot. It does not survive clearing the Android app data, reinstalling the app without preserving data, or a phone factory reset; connect again in those cases.

## Android app

Open `android/` in Android Studio, or build with Gradle:

```bash
cd android
./gradlew assembleDebug
adb install app/build/outputs/apk/debug/app-debug.apk
```

## Connecting

1. Start the PC app and note its address and certificate fingerprint.
2. Open ClipBridge on the phone.
3. Select a discovered PC, or enter its IP address and port manually.
4. Confirm that the displayed fingerprint matches the PC.
5. Tap **Connect**.

The phone stores the PC address and certificate fingerprint. There is no PIN or bearer token.

## Security

ClipBridge encrypts traffic with TLS and pins the PC certificate fingerprint on the phone. There is no client authentication: any device that can reach the PC on the local network can read and write the PC clipboard. Only use it on a trusted Wi-Fi network, and always verify the fingerprint before connecting.

## Quick Settings tiles

Open the Quick Settings edit screen and add **PC send** and **PC get**.

- **PC send** briefly opens a small screen, reads the phone clipboard, sends it to the PC, and closes.
- **PC get** fetches the PC clipboard and writes it to the phone clipboard.

Android prevents background apps from reading the clipboard, which is why Send uses the short foreground screen. Both tiles are unavailable until a PC is connected.

## Checks

```bash
python3 -m pytest pc/tests
cd pc && python3 -m ruff check . && python3 -m mypy .
cd ../android && ./gradlew ktlintCheck testDebugUnitTest lint assembleDebug
```

## Limitations

- Plain text only.
- Both devices must reach each other on the local network. If mDNS is blocked by Wi-Fi isolation or router settings, use the manual address field.
- Clipboard transfers are explicit; there is no automatic clipboard mirroring.
- The Quick Settings tiles must be added manually by the user.
# Clipbridge
