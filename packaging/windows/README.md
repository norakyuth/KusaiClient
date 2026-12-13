# Windows installer

`installer.nsi` builds `KusaiClient-Setup.exe` with NSIS (works on Linux too: `apt install nsis`).

Put these next to the script in a `stage/` folder, then run `makensis installer.nsi`:

- `stage/KusaiClient.jar`: from `./gradlew build` (build/dist)
- `stage/KusaiClient.ico`: the app icon
- `stage/runtime/`: an unzipped Temurin 21 JRE for Windows x64 (github.com/adoptium/temurin21-binaries)

It installs per user (no admin) to `%LOCALAPPDATA%\Programs\KusaiClient`, adds Desktop and Start menu
shortcuts and an uninstaller. Uninstalling keeps the player's data in `%APPDATA%\.kusai`.
