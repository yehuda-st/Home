# ContinuousSpeech experimental Android 13+ app

Install the debug APK from Actions. Grant microphone permission. On-device only is selected by default; Hebrew availability depends on the installed engine. Disable it only for non-sensitive tests if needed; the system provider may send audio off-device.

MacroDroid Send Intent: target Activity, package com.yehudast.continuousspeech, class com.yehudast.continuousspeech.MainActivity, action com.yehudast.continuousspeech.START or .STOP or .CANCEL (full prefix). Optional Boolean extra on_device (default true). The activity must remain visible during recording; this prototype is not a background service. Successful results are copied to clipboard. No transcript broadcast in this prototype to avoid exposing text to other apps.

Test with synthetic Hebrew speech, 30 and 120 seconds of silence, then more speech, then STOP. Engine ended early indicates the engine did not sustain the session. Compare with ordinary Voice Input. No guarantee of engine support or local Hebrew availability. Do not use patient information in testing.

Build: Gradle 8.9, JDK 17, Android SDK 35, gradle :app:assembleDebug.
