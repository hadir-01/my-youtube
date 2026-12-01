# my-youtube

A personal fork of [PipePipe](https://github.com/InfinityLoop1308/PipePipe) (itself a fork of NewPipe), aimed at a YouTube-like look, a dark blue theme and more playback fallbacks.

Status: work in progress. The source currently matches upstream PipePipe; changes land as separate commits.

## Planned changes
- Dark theme with light-blue accents
- Comments in a pull-up panel instead of scrolling
- Local like/dislike with Liked and Disliked lists
- Search filter by upload date
- Fallback sources when a video won't play (limits apply: see below)

## Limits
Alternative frontends fetch from YouTube too, so bot checks and blocks can still hit them. Age-restricted videos generally need a sign-in.

## Layout
- `PipePipeClient/` - the Android app
- `PipePipeExtractor/` - the extraction library, built through Gradle `includeBuild`

## Building
GitHub Actions builds the APKs (`.github/workflows/build-apk.yml`). Push a tag like `v0.1.0` to publish them in Releases.

## License
GPLv3, same as upstream. Original authors' credits are kept in the source.
