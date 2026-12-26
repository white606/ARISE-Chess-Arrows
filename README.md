# ARISE Chess Arrows (Android)

A lightweight Android overlay for manually drawing chess arrows and circles over Chess.com or other apps. It does **not** read the board, use a chess engine, or recommend moves.

## Features
- Floating toolbar above other apps
- DRAW mode captures touch gestures to annotate the screen
- PASS mode makes the drawing layer touch-through
- Green, red, blue and yellow annotations
- Arrow and circle tools, undo and clear
- Drag the toolbar by its ARISE header
- Minimum Android 6.0; designed for Android 11

## Build
Open in Android Studio and choose **Build > Build Bundle(s) / APK(s) > Build APK(s)**. GitHub Actions also builds a debug APK on each push to `main` and when manually triggered. Download it from the workflow run's **Artifacts** section.

## Install
1. Install the APK.
2. Open ARISE Chess Arrows and grant **Display over other apps**.
3. Tap **Start floating toolbar**.
4. Open Chess.com. Use **DRAW** to mark the board; use **PASS** to interact normally.
5. Tap **CLOSE** to stop the overlay.

## Limitations
- DRAW mode captures touches, so tap PASS before moving chess pieces.
- This prototype draws screen-coordinate marks, not square-snapped arrows. If the board moves or resizes, annotations may no longer line up.
- Vivo battery management may restrict overlays/background services.
- Not affiliated with Chess.com. Respect fair-play rules; do not use annotations to gain prohibited assistance in live rated games.
