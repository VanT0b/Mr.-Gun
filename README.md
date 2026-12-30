# Mr Gun Bot — Android prototype v0.6

Target device: Realme 11 (Android 11+).

## Implemented
- Accessibility service captures the game display.
- ML Kit OCR detects broad screen labels.
- White rectangular face/head proposals are generated from each frame.
- Proposal geometry accepts both square and wider face shapes.
- Temporal tracker follows a candidate between frames and rejects large sudden lateral movement (a heuristic for a target being knocked away).
- Diagnostic coordinates and confidence are written to Android logcat.

## Not yet a working automatic player
The detector has not been validated against a full gameplay recording on-device. It can still mistake other white UI/game elements for a head. No firing, aiming, boss, reward-wheel, or restart gestures are enabled. The tracker is a filtering heuristic, not a trained model.

## Build
GitHub Actions builds a debug APK on pushes to main. Download the `MrGunBot-debug-apk` artifact from the latest completed workflow run.
