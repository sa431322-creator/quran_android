# Upstream items kept out of Tasnim

| Date | Item | Commits | Decision | Reason |
|---|---|---|---|---|
| 2026-12-14 | Quran ID announcement (launch screen) | 17b39f1f5 | Code merged, never shown | quran.com branding; our launch skips AnnouncementActivity |
| 2026-12-14 | Quran ID sign-in flow | da5c76ba2, af86bef36 | Code merged, stays off | Not chosen; no quran.com client ID in Tasnim builds |
| 2026-12-18 | quran.com "Open in app" links (mobile.quran.app) | 194fb582e, 1e0ad8211, f4d76ecf8 | https intent filter removed; quran:// task fix kept | quran.com domain, cannot verify for Tasnim's app ID |
| 2026-12-18 | Old page bookmarks migrate to "Old page bookmarks" only, with a notice | 5f324d8dc, ff3ea767f | Kept the old way (favourites + old page bookmarks) | User chose to keep the earlier migration |
