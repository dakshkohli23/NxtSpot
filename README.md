# NxtSpot

Phase 1: splash, onboarding, city selection (remembered), five-tab shell, theme.
No backend, places, map or sign-in yet. Release APK/AAB and tests come later.

## Upload and build (browser only)
1. In your repository: Add file > Upload files > NxtSpot.zip > Commit.
2. Code > Codespaces > Create codespace. In its terminal run:

       unzip -o NxtSpot.zip && rm NxtSpot.zip
       git add -A && git commit -m "Phase 1" && git push

3. Actions tab: wait for the build. Releases: download app-debug.apk.

## Fixed signing key (do once)
In the Codespace terminal:

    keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
      -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=NxtSpot"
    base64 -w0 debug.keystore

Save the output as the Actions secret DEBUG_KEYSTORE_BASE64, keep a private backup, then delete the file.
This key is for testing only, not for the Play Store.
