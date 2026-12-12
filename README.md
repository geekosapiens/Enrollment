# Enrol to Sheet

Share a screenshot -> on-device OCR (ML Kit) -> review/edit -> append row to Google Sheet.
The image never leaves the phone; only the few text fields are sent.

## Setup
1. Google Sheet > Extensions > Apps Script > paste apps-script/Code.gs, set TOKEN.
   Deploy > New deployment > Web app (Execute as: Me, Access: Anyone). Copy the /exec URL.
2. Open this folder in Android Studio (Hedgehog or newer), let Gradle sync, Run on your device
   (or Build > Build APK).
3. Open the app once, paste the URL and the same token under Settings.
4. Screenshot -> Share -> "Enrol to Sheet" -> check fields -> Save & send.

Rows that fail to send (offline) stay queued; tap "Retry pending". Duplicate Enrolment IDs are ignored by the script.
