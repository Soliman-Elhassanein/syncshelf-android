# Contributing to SyncShelf

Fork this repository, branch from `syncshelf`, then open a pull request against `syncshelf`. GitHub requires a PR for changes to the protected branches. Describe the behavior, relevant tests and any privacy or data-loss risk. Use synthetic examples. Keep IDs, logs containing personal data, credentials, private keys and APKs out of Git.

## Build

Use Linux, JDK 21, Go 1.26.2, Android SDK platform 35, build tools 36.0.0, Git and zip. Set `JAVA_HOME` and `ANDROID_HOME`. From the repository root run

```sh
bash build.sh
```

The script builds an ARM64 executable from the pinned upstream Syncthing tag and caches it under `out/`. Run `bash engine.sh` to rebuild after changing engine settings. The engine omits the web UI and self-updater. Its Android network dependency needs the Go linker’s checklinkname compatibility flag. The locally signed output is `out/debug.apk`. It cannot update a differently signed release.

## Integration tests

Use a dedicated ARM64 Android 11+ test device with USB debugging, platform tools, Python 3, and Syncthing 2.2 on PATH. Select the device with ANDROID_SERIAL if needed. Run each test separately, allowing ports to be released between runs.

```sh
bash test/roundtrip.sh
PLAIN=1 bash test/roundtrip.sh
```

The fixture generates temporary identities on the phone and host, connects over adb reverse, and exercises two shares using local peers. It writes temporary synthetic files to public Downloads. Expect `result=PASS`. It checks uploads, downloads, read-only restrictions, sync directions, selection, folder isolation, deletion, scheduling and action menus. The script removes the test app and tunnel on exit. Never put real files or credentials in the fixture.

## Release

Only sign a reviewed, clean revision. Keep the keystore and password file outside the checkout. Set `SYNCSHELF_KEYSTORE` and `SYNCSHELF_PASSWORD_FILE`, then run `bash build.sh release`. Verify `out/release.apk` with apksigner and publish the signed APK and SHA-256 checksum from the tagged revision. No signing keys are available to pull requests.
