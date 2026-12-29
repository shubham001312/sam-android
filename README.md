<div align="center">

<img src="screenshots/icon.png" width="96" alt="SAM">

# SAM Music

**A free music app for Android. Songs play with the screen off, with no audio ads. Lyrics, live radio, podcasts, offline play, listening together and short lessons.**

### [Download for Android →](https://github.com/shubham001312/sam-android/releases) · [Website](https://sam.imutechz.in)

[![Stars](https://img.shields.io/github/stars/shubham001312/sam-android?style=for-the-badge&logo=github&label=Star%20SAM%20Music&color=5b3fc4)](https://github.com/shubham001312/sam-android/stargazers)
[![Downloads](https://img.shields.io/github/downloads/shubham001312/sam-android/total?style=for-the-badge&logo=android&logoColor=white&label=Downloads&color=1b7472)](https://github.com/shubham001312/sam-android/releases)
![Android](https://img.shields.io/badge/Android-Kotlin-1b7472?style=for-the-badge&logo=android&logoColor=white)

<img src="screenshots/music-light.webp" width="230" alt="Music"> <img src="screenshots/player.webp" width="230" alt="Player"> <img src="screenshots/guide-together.webp" width="230" alt="Listen together"> <img src="screenshots/music-violet.webp" width="230" alt="Themes">

</div>

## Features
- Stream songs, download them and play offline
- Plays in the background
- Listen together in a room, at the same second
- Live radio, podcasts and synced lyrics
- Short lessons and study help
- Themes, light and dark

If you like SAM Music, please **star this repository** ⭐. It helps others find it.

## Build
You need JDK 17, the Android SDK (compile SDK 36) and Gradle 8.14.

```
gradle :app:assembleDebug
```

The app talks to a server for accounts, rooms and some content. The server is **not** part of this repository. Set your own address in `gradle.properties`:

```
samServer=https://your.server
```

The address `sam.example.com` in the code is a placeholder. Replace it with yours. Push messages stay off until you fill in `firebase.json` with your own Firebase project.

## Licence
[PolyForm Noncommercial 1.0.0](LICENSE.md). You may read, use, change and share this code for **non-commercial** purposes, and you must keep the credit to **Shubham Mallick (ImuTechz)**. **Commercial use needs written permission.** The SAM name and logo are not included. See also [NOTICE.md](NOTICE.md).

---
#android #kotlin #jetpackcompose #musicplayer #musicapp #offlinemusic #liveradio #podcast #lyrics #listentogether
