# Google Play checklist (free app)

What the app now has for Google Play's rules, and what to fill in on the Play Console.

## On the server

Set these in the server's environment file on the Oracle VM (see deploy/server/README.md):

- `ADMIN_USERNAMES=admin` lets that player review reports (🚩 Reports on the website; a push
  notification arrives when there's a new one). Comma-separate several names.
- `CONTACT_EMAIL=you@example.com` shows a contact address on the privacy policy page.
- Password reset emails: `SMTP_HOST`, `SMTP_PORT` (587), `SMTP_USER`, `SMTP_PASSWORD`, `MAIL_FROM`.
  Free with Gmail: `SMTP_HOST=smtp.gmail.com`, your Gmail address as `SMTP_USER`, and an
  [app password](https://myaccount.google.com/apppasswords) as `SMTP_PASSWORD`. Without these,
  the reset link is only written to the server's log.
- Backups: the server makes one every night (deploy/server), and the PC's 3am job copies them to
  D:\AnimalCollect\releases\server-backups so they survive if the VM goes away.

## Play Console answers

- **Privacy policy URL:** https://kurosatto.github.io/CollectAnimals/privacy.html
- **Community rules (UGC policy):** https://kurosatto.github.io/CollectAnimals/rules.html, agreed to at sign-up
- **Account deletion URL:** https://kurosatto.github.io/CollectAnimals/delete-account.html
  (in the app: Account → Delete account)
- **Target audience:** 13 and older. Choosing under-13 brings in the Families policy.
- **Content rating:** players share photos and comments, with reporting and blocking.
- **Ads:** none. **In-app purchases:** none.
- **Data safety** (all sent over HTTPS, deletable on request, nothing shared with third parties):
  - Personal info: email address, username (account management)
  - Photos (app functionality)
  - Approximate and precise location, optional (app functionality)
  - App activity: in-app actions (likes, friends) and other user-generated content (comments), for app functionality
  - Not collected: contacts, payment info, device or advertising IDs, health, files

Those two pages are `docs/privacy.html` and `docs/delete-account.html`, published free by GitHub Pages
(repo Settings → Pages → Deploy from branch `main`, folder `/docs`). They stay up even if the game server is down,
and the delete page finds the game server's current address the same way the app does. The server
also serves the policy at `/privacy` and the delete page at `/delete-account`.

## Play builds

- The "new version is available" APK prompt is skipped when Google Play installed the app
  (Play's rules forbid updating outside Play); demo APK installs still get it.

## Launch (1.0.0)

Done: developer account verified, store icon and feature graphic, listing text and Play Console answers
(listing doc), reviewer login `playreview` for App access, always-on server at
https://captureanimals.duckdns.org, nightly backups, signed bundle built by the PC.

Steps left, all in the Play Console (only kuro can do them):

1. Upload the newest `D:\AnimalCollect\releases\CaptureAnimals-1.0.x.aab` (1.0.0 is versionCode 10000, 1.0.1 is 10001)
   to the closed test track. It replaces every older bundle; skip the 0.x ones.
2. Paste the release notes below.
3. Keep the closed test running with at least 12 testers for 14 days in a row.
4. Then apply for production access, and release to the United States only.

Release notes for 1.0.0 (under 500 characters):

> Capture Animals 1.0 is here! Photograph wild animals, and the game names them and adds them to your
> Field Guide. Collect animals across all 50 US states, 42 European countries and Singapore, each with
> its own painted habitat. Play 16 hard minigames with your animals, decorate their habitat, and share
> photos with friends. Sizes show in metric outside the US. Thank you for testing!

Store screenshots are taken on kuro's phone. The 512 px icon is docs/store/icon-512.png (tools/make_app_icons.py)
and the 1024x500 feature graphic is docs/store/feature-graphic.png (tools/make_store_graphics.py).
