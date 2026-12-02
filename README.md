# my-youtube

A YouTube client for Android with no Google account, no ads and no tracking. It is a fork of [PipePipe](https://github.com/InfinityLoop1308/PipePipe), which is itself a fork of [NewPipe](https://newpipe.net), with a dark blue look, a YouTube-style video page and a few things I kept missing.

Everything PipePipe does is still here: local subscriptions, playlists, watch later, downloads, background and audio-only playback, SponsorBlock, dislike counts, copyable descriptions.

## What I changed

| | |
|---|---|
| **Look** | Dark and black themes in navy with light-blue accents, instead of grey and red. |
| **Comments** | A *Comments* button under the video opens them in a pull-up panel. No more scrolling past everything to reach them. |
| **Like / dislike** | Buttons under the video. They are stored only on your phone and listed in the drawer under *Likes and dislikes*. YouTube never hears about them. |
| **Upload date filter** | A clock icon in search: newer than a week, a month, a year, or older than a year, or any span you type in. |
| **Backup servers** | If YouTube refuses a video (bot check on a VPN address, age gate, blocked address) the app asks a public Piped or Invidious server for it instead. |
| **Own identity** | Different app id and name, so it installs next to PipePipe. No update check, donation prompt or announcements from the upstream project. |

More detail in [`docs/WHAT-CHANGED.md`](docs/WHAT-CHANGED.md). The limits of the backup servers are in [`docs/WHEN-YOUTUBE-SAYS-NO.md`](docs/WHEN-YOUTUBE-SAYS-NO.md), please read that one before relying on it.

## Install

Grab an APK from [Releases](../../releases). Most phones want the `arm64-v8a` one. Allow installing from your browser or file manager when Android asks.

## Build it yourself

See [`docs/BUILD-IT-YOURSELF.md`](docs/BUILD-IT-YOURSELF.md). Short version: the GitHub Actions workflow builds it, so a fork of this repo can produce APKs without installing anything.

## Layout

- `PipePipeClient/` the Android app
- `PipePipeExtractor/` the library that talks to YouTube, pulled in through Gradle `includeBuild`
- `docs/` notes

## Honest status

I could not run the app on a device while writing it. It compiles and the build passes, but the layout of the new parts (video page buttons, comments panel, lists screen) has only been checked by reading the code. If something looks off, open an issue with a screenshot.

## License

GPLv3, like upstream. The original authors' notices stay in the source. Thanks to the NewPipe and PipePipe teams, none of this exists without their work.
