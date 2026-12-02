# When YouTube says no

The backup-server feature is easy to oversell, so here is what it does and doesn't.

## What it does
When the normal route fails, the app asks a public Piped server, then an Invidious server, for the video's streams. Those servers fetch the video from their own address and hand it to you through their proxy. That is why it can work when **your** address is the problem, which is the usual VPN case ("confirm you're not a bot").

It tries your own servers first (Settings > Content), then Piped, then Invidious, three servers each, and gives up after about 40 seconds. A toast tells you which server played the video.

## What it can't do
- If the server's address is blocked too, it fails as well. Public instances get blocked all the time, and some are down on any given day. The fix is a different instance, or your own.
- **Age-restricted videos** normally need a signed-in account. Backup servers have no login either, so some of those videos will still not open. I have not found a way around this that doesn't involve an account.
- Private, deleted, paid and not-yet-released videos are skipped on purpose: no server can play them.
- Invidious servers can switch off the `/api/v1/videos` endpoint the app uses (`disable_abusable_api` in their config), and some public ones do. The Invidious part of the fallback also asks for `?local=true` so the streams come through the server, which the API docs page does not list for that endpoint. I have not tested either against a live server, so expect the Invidious step to fail on some instances. Piped is tried first for that reason. A server of your own, with that switch left off, is the reliable option.
- The video id goes to the server you end up using. It is only used after the normal route fails, and there is a switch to turn it off.
- It only helps when the *info* request fails. If YouTube hands over streams and the *playback* then gets refused, you will see a player error, not a fallback.

## If a video still won't open
1. Change the VPN server, then retry.
2. Add a working Piped or Invidious instance under Settings > Content > Your own servers (one `https://` address per line).
3. Try again later; instances come and go.
