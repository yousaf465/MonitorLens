# MonitorLens 1.2.0

[Download the signed Android APK](https://github.com/yousaf465/MonitorLens/releases/download/v1.2.0/MonitorLens-1.2.0.apk) · [SHA-256](SHA256SUMS)

Auto-save is on by default. Choose Moiré on the camera screen before capture (Light by default). Each camera shot is saved as a PNG in Pictures/MonitorLens after filtering. The camera remembers both settings. Imports and later edits are not auto-saved. Use Save copy to preserve edits separately. Tap OCR once to read only the image in review. No OCR runs during capture or save.

Camera and sharing behavior remains untested on physical hardware. The project license is in LICENSE. Third-party notices are in assets/.

Android 10 or newer. Hold the phone parallel to the monitor. Tap the preview to refocus. Try another distance if the screen has rainbow patterns. Use Flicker for camera-supported anti-banding options. For a landscape shot, turn the phone and rotate the result in Review.

Tap the photo to zoom, then drag to inspect. Off shows the unfiltered working image. Light uses a 3×3 low-pass filter, Strong uses 5×5. Both use wider color smoothing. Filtering may soften fine detail. Images are decoded at up to 5 MP with a 3200 pixel longest side. Cropping edits the working copy. Import again to start over. Save image writes PNG to Pictures/MonitorLens. OCR uses the current image including its filter and crop. It runs locally. Verify recognized text before use. There is no Internet permission. Saved images can be visible to gallery and backup apps.

## Build

Use JDK 17, Gradle 8.9 and Android SDK 35. Run gradle assembleDebug in this folder. The included Gradle configuration is for local rebuilds. The distributed APK was compiled directly using javac, D8 and aapt2 and signed with apksig. Private signing credentials are excluded. Your own builds need a consistent signing key for in-place upgrades and cannot update the supplied APK.

## Desktop check

Run the following from this folder with JDK 17 and Tesseract 5 installed.

    javac -d checks src/Filter.java tests/Check.java
    java -cp checks pk.yousaf.monitorlens.Check
    tesseract sample.png stdout --tessdata-dir assets

The test checks constant colors, high-frequency checkerboard attenuation and creates a dark-background test for OCR. Expected text is MonitorLens 12345.

## Recover the signed APK from source

The binary directory contains ordered parts of the signed APK and the Tesseract dependency. Gradle joins the dependency automatically. To recover the exact original installer on Linux, run these commands from the repository root.

    cat binary/MonitorLens.apk.* > MonitorLens-1.2.0.apk
    sha256sum -c SHA256SUMS

## Continue a ChatGPT conversation

From Review, tap ChatGPT. Previous chat copies a PNG and opens ChatGPT. Android may restore the last screen. Select your conversation if needed, paste the image or use + to attach the saved image, and confirm Send. Set a conversation link to open a specific private https://chatgpt.com/c/ address instead. The link is stored in local preferences until cleared. Public share links are unsupported.

Share directly passes the image to the Android ChatGPT app if supported. It may open a new chat. Both modes save the edited photo in Pictures/MonitorLens. Clipboard contents and gallery backups may be accessible outside this app. Remove identifying information before sharing sensitive images.
