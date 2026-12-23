# Our Wedding: install, sync and updates

## Install (both phones and the tablet)
1. Get `our-wedding.apk` onto the device and tap it. Allow the install when Android asks.
2. If Samsung blocks it: Settings > Security and privacy > Auto Blocker > off.

## Sync (no computer)
1. Share `wedding-sync.json` in Google Drive with the other person as Editor.
2. On each device: More > Sync and settings > Pick the shared file > Google Drive >
   `wedding-sync.json` (on the second phone, under Shared with me).

The app merges record by record, newest edit wins. It never writes over a file that is not its own.

## Updates
The app looks in the public repository's `release/` folder on opening and every five minutes while
open. A newer version is offered in a popup; Android asks you to confirm the install.
