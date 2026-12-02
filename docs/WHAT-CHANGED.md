# What changed compared to PipePipe

Where the code lives, for anyone who wants to review or move it.

## Theme
Only colour values changed: `res/values/colors.xml` and `colors_services.xml`. Dark background `#0B1220`, black theme `#050912`, accent `#6CB6FF`. The light theme keeps the layout but swaps red for blue.

## Comments panel
`reactions/CommentsSheet.kt` is a bottom sheet that hosts the existing `CommentsFragmentContainer`, so replies, sorting and paging behave as before. The comments tab was removed from `DetailTabsController.kt`; the button is bound in `DetailHeaderBinder.kt`.

## Likes and dislikes
`reactions/ReactionStore.kt` keeps them in their own SQLite file (`reactions.db`), so the app's main database, its migrations and its backup format are untouched. The cost: they are **not** part of the app's export/import yet. `reactions/ReactionsActivity.kt` is the list screen (long-press an entry to remove it).

## Upload date filter
`fragments/list/search/UploadAgeFilter.kt` and a small hook in `InfoListAdapter` that hides rejected results. It works on the dates attached to each result. YouTube only gives rough dates for search results ("3 weeks ago"), so the edges are fuzzy. Results with no date (live streams, channels, playlists) are never hidden. When the filter hides everything on a page, the search keeps loading more pages, up to 25.

## Backup servers
`util/FrontendFallback.kt`, called from `ExtractorHelper.getNewStreamInfo` when the normal extraction throws. Settings > Content > Backup servers turns it off or adds your own servers.

## Cleaned out
Upstream's donation prompt, announcement fetch, change log dialog and update check were removed from `MainActivity`. The update switch is still in the settings screen but nothing reads it any more.
