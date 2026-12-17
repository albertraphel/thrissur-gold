# Publishing on Google Play

Cost: Google charges a one-time **US$25** developer registration. Nothing else here costs money.

1. **Developer account**: https://play.google.com/console/signup (personal account, ID verification).
2. **Upload key** (run once, keep the file and passwords safe; losing them locks you out of updates):
   ```
   keytool -genkeypair -v -keystore upload.jks -alias upload -keyalg RSA -keysize 2048 -validity 10000
   ```
3. **GitHub secrets** (repo > Settings > Secrets > Actions): `KEYSTORE_B64` (output of
   `[Convert]::ToBase64String([IO.File]::ReadAllBytes("upload.jks"))` in PowerShell), `KEYSTORE_PASSWORD`,
   `KEY_ALIAS` (upload), `KEY_PASSWORD`. Never commit upload.jks.
4. **Unique package name**: change `applicationId` in `app/build.gradle.kts` (e.g. `com.yourname.thrissurgold`).
5. Run "Build Android" -> download `app-release.aab` from Artifacts.
6. **Play Console > Create app**: free app, enrol in Play App Signing, upload the AAB.
7. **Store listing**: name, short and full description, 512x512 icon, 1024x500 feature graphic, 2+ phone screenshots.
8. **Policy forms**: privacy policy URL (publish PRIVACY.md via GitHub Pages or its raw link), Data safety
   ("no data collected"), content rating questionnaire, target audience (18+), ads = none.
   Add a clear "not an official rate, not financial advice" line to the description.
9. **Testing requirement**: new personal accounts must run a **closed test with at least 12 testers for 14
   continuous days** before applying for production. Recruit friends/family by email via a Play testers list.
10. Apply for production access, then publish. Review usually takes a few days.
11. Updates: bump `versionCode` each release.
