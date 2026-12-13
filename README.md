# Aurora Client

A Minecraft client in the style of Lunar or Feather: a launcher app plus in-game features.

## What it does

| Feature | Details |
|---|---|
| **Accounts** | Premium (Microsoft login) and cracked (offline username) accounts, as many as you want |
| **Versions** | Any Minecraft version: releases, snapshots, old beta/alpha. Vanilla or Fabric. One profile per version |
| **FPS boost** | Installs Sodium, Lithium, FerriteCore, Entity Culling and ImmediatelyFast automatically, uses low-pause GC settings, and uncaps FPS with VSync off on first launch |
| **In-game client** (1.21.11) | HUD: FPS, CPS, ping, coordinates, clock, keystrokes, armor, potions, sprint status. Zoom (C), fullbright (G), toggle sprint (V), mod menu (Right Shift), drag-and-drop HUD editor |
| **Capes** | 10 free built-in HD capes, or upload your own. Shown on your own screen |
| **Skins & avatar** | Premium: upload a real skin to your Minecraft account. Cracked: local skin. Custom launcher profile picture |
| **Mods & Packs** | Search and install from **Modrinth** (no setup) or **CurseForge** (free API key): mods, resource packs, shaders (Iris installed for you), and whole modpacks |
| **My Servers** | Create and run your own Minecraft server on your PC for free: vanilla or Fabric, any version, a cracked-accounts toggle, and a live console |

## Run it

You need **Java 21** to start the launcher. It then downloads the right Java for each Minecraft version by itself.

```
java -jar AuroraLauncher.jar
```

On Windows and macOS you can usually just double-click `AuroraLauncher.jar`.

If you'd rather not install Java at all, push this folder to GitHub. The included workflow (`.github/workflows/build.yml`) builds a ready-to-run app for Windows, macOS and Linux with Java bundled. Download it from the Actions tab.

## Premium (Microsoft) login: one-time setup

Every launcher needs its own free Microsoft app ID:

1. Go to the [Azure portal app registrations](https://portal.azure.com/#view/Microsoft_AAD_RegisteredApps/ApplicationsListBlade), click **New registration**, and choose **Personal Microsoft accounts only**.
2. Under **Authentication**, turn on **Allow public client flows**.
3. Copy the **Application (client) ID** into Aurora: **Settings → Microsoft login**.
4. Submit the ID for Minecraft API access at https://aka.ms/mce-reviewappid. Premium login starts working once Mojang approves it.

Cracked accounts work immediately with no setup.

## Notes and limits

- The in-game features (HUD, zoom, capes) are built for **Minecraft 1.21.11**. Other versions still get the launcher, mods, packs and the FPS boost.
- Capes and cracked-account skins are visible **to you**. Showing them to other players would need an online cosmetics server.
- Cracked accounts can only join servers with `online-mode=false` (and singleplayer or LAN).
- FPS depends on your hardware. The boost mods typically give 2–5× more FPS than vanilla.
- Servers you host run on your own computer. Friends on your Wi-Fi join with your LAN address; friends elsewhere can use a free tunnel such as playit.gg, or a port forward.
- Data folder: `%APPDATA%\.aurora` (Windows), `~/Library/Application Support/AuroraClient` (macOS), `~/.aurora` (Linux).

## Build from source

```
./gradlew build
```

The output is `build/dist/AuroraLauncher.jar`, a single file with the in-game client bundled inside.

- `mod/`: the in-game client (Fabric, Minecraft 1.21.11)
- `launcher/`: the launcher app (Java 21, Swing + FlatLaf)
