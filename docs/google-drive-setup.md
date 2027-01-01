# Google Drive setup (once)

Until this is done, "Link Google Drive" fails in the app. Everything else works without it.

1. Open https://console.cloud.google.com and create a project, for example "Creditor".
2. APIs & Services > Library: enable **Google Drive API**.
3. Google Auth Platform (OAuth consent screen): choose **External**, fill in the app name, support email and privacy policy link.
4. Data access: add the scope `https://www.googleapis.com/auth/drive.appdata`. Nothing else is needed.
5. Clients > Create client > **Android**, with package name `com.ameshjayaweera.creditor` and a SHA-1. Create one client for each key:
   - your debug key: `./gradlew signingReport`
   - your upload key: `./gradlew signingReport` after setting up release signing
   - the Play key: Play Console > App integrity > App signing key certificate. **Without this one, Drive works on your phone and fails for everyone who installs from Play.**
6. Audience: add yourself as a test user while testing. Before release, press **Publish app** so anyone can link.

No client ID or key goes in the code. Google matches the app by its package name and signing key.
