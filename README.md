# SyncShelf for Android

Browse files on your Syncthing devices without copying a whole library to your phone. Open a PDF, save a folder for later, or sync just the directories you choose.

[Download the signed APK](https://github.com/Soliman-Elhassanein/syncshelf-android/releases/latest) · [User guide](GUIDE.md) · [Build and contribute](CONTRIBUTING.md)

**Early release · Android 11 or newer · ARM64**
SyncShelf is an independent community client. It supports one Syncthing peer and multiple shares. Try a disposable folder before syncing important files. Keep independent backups.

## Connect your first folder

1. Install the APK and open SyncShelf. Copy the phone ID. On your server or computer, add it as a remote device and share a folder with it.
2. On that peer, use **Actions → Show ID**. Paste the ID into SyncShelf. Use **dynamic** for Syncthing discovery or specify a direct address such as `tcp://host:22000`. Save the server.
3. Tap **Add folder**. Enter the exact folder ID. For a Receive Encrypted peer, supply the folder password from a trusted device. For an ordinary share, only choose **Trusted server** if the peer may read these files.
4. Open **Browse**. New folders start in **Browse only**. Long-press an item to download it. Select **Sync settings** to change how each share behaves.

The peer ID locks after adding a folder. This release has no in-app account switcher. It installs independently of other Syncthing clients and does not import their identities. Never sync the same local directory with two clients.

## Choose how each folder works

| Mode | Behavior |
| --- | --- |
| Browse only | Open files and download copies without sending changes |
| On demand | Also upload, create folders and confirm shared deletions |
| Download only | Receive changes and deletions from the peer |
| Upload only | Publish local changes and deletions |
| Bidirectional | Sync edits and deletions in both directions |
| Disabled | Stop transfers and keep local copies |

For automatic sync, Android schedules periodic jobs. Wi-Fi restrictions are configurable per share. The **+** menu is available in writable modes. **Delete from phone** removes copies downloaded by SyncShelf. **Delete from shared folder** can remove data on other devices.

## Privacy and limitations

* Dynamic discovery can announce your device ID and network addresses to Syncthing services. A direct server address disables discovery, NAT traversal and relays. No SyncShelf account is required.
* Browsing and exporting work without broad storage access. Editable folder sync requires Android’s All files access. Synced files and downloaded copies are decrypted on the phone. Other viewers can retain copies.
* Share names, indexes and device keys live in app storage. A crash can leave temporary plaintext until cleanup. Clearing app data removes the local identity. Read the [storage and transfer notes](GUIDE.md) before enabling writes.
* One active transfer session at a time. Shared deletions may need temporary space for the selected data. The file picker or Android lifecycle can interrupt transfers. Check the peer before retrying.

## Project and license

This fork started from [Syncthing-Lite](https://github.com/researchxxl/syncthing-lite). The **syncshelf** branch contains the standalone app. The **main** branch preserves the upstream baseline. Please target **syncshelf** with pull requests.

SyncShelf’s original code is [MIT licensed](LICENSE). The APK bundles a separate [Syncthing](https://syncthing.net/) executable under MPL 2.0. See [notices and corresponding source](NOTICE.md). SyncShelf is independently maintained and has no official affiliation with the Syncthing project.
