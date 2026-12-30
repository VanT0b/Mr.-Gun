# Mr Gun Bot — Android diagnostic prototype v0.4

Target device: Realme 11 (Android 11+). This is not yet an automatic player.

## Current functionality
- Android AccessibilityService scaffold.
- Periodic screenshot capture (Android 11+).
- On-device ML Kit OCR for broad screen-state labels.
- Experimental colour-region proposals for later computer-vision work.
- GitHub Actions workflow to build a debug APK.

## Safety and accuracy status
Automated taps are intentionally disabled. The colour detector finds candidate coloured regions, not verified heads. OCR identifies broad UI states but cannot establish that the reticle is aligned with a head. Head-only firing, boss automation, roulette interaction, and retry automation are not implemented or validated.

## Cloud build
Pushing to main or manually running the "Build MrGunBot APK" workflow installs Android SDK 35 and builds the debug APK. Download the MrGunBot-debug-apk artifact from the completed workflow run.
