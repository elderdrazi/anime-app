# Kumo

An Android app for sharing what anime you've watched, what you want to watch, and how far along you are, then picking shows to watch with friends.

- **Discover:** every anime on AniList, one card per show. Sort by Popular, Trending, Top rated, Airing or Upcoming, filter by genre or theme (Isekai, Shounen, School and so on), or search. Each show has its cover art, banner and full synopsis.
- **Forgiving search:** a misspelled title still finds the show. When nothing is spelled the way you typed it, Discover lists the closest titles instead ("naurto" finds Naruto, "deth note" finds Death Note). It works for manga too.
- **Describe it:** can't remember the name? Tap **Describe it** in the search box and say what you remember: the plot, a character, a scene. Google's Gemini suggests the titles that fit, and Kumo shows the ones AniList actually has. Ten searches a day per person.
- **Trivia of the day:** one anime question a day, made from AniList's best-known shows and the same for everyone. Your score, and your run of right answers, show on your profile and to friends.
- **Manga:** a slider at the top flips the whole app between Anime and Manga. The manga half has its own Discover, Reading / Want to read / Read lists, chapter tracking, ratings, friends' favorites, recommendations, "Read together" and profile view. The catalogue is AniList's: Japanese manga, Korean manhwa, Chinese manhua and light novels, including series with no official English release (shown under their romanised titles). An AniList sync brings a manga list in too.
- **Where to watch / read:** each show and manga lists the official services that carry it, as recorded by AniList, with a link to its page on each.
- **New episode alerts:** a notification when a show on your Watching or Watched list airs a new episode, checked in the background. On by default, with a switch on the Profile tab.
- **Seasons in one place:** AniList lists every season, film and special separately. Kumo follows their prequel/sequel links and folds them into one show, listed in release order on the show's page.
- **My list:** Want to watch, Watching and Watched. Each season, film and OVA is ticked on its own, so you can skip an OVA between two seasons. The tracker follows the furthest point you've reached ("Season 2 · Episode 5"), and finishing the newest released season marks a show watched.
- **Updates from inside the app:** Kumo checks GitHub for a newer release at launch. The Profile tab shows an Update button that downloads it and opens Android's install prompt.
- **AniList sync:** connect an AniList username on the Profile tab and Kumo brings that public list in, with seasons joined into shows. It then picks up new episodes logged on AniList (by hand, or by a tracker add-on) at launch and about once an hour in the background. It only reads from AniList, and only ever adds to your Kumo list.
- **Recommend:** send a show to a friend with a note; they can add it to their list from the inbox.
- **Ratings and top ten:** score any show you've started from 1 to 100. Your ten highest appear on your profile.
- **Profile:** your username, member-since date, list counts and top ten, with an optional email so the account survives a new phone. Friends see a separate public profile with only your lists and top ten; your email is never stored where they can read it.
- **Profile pictures:** tap your picture on the Profile tab to choose a photo, then move and zoom it inside the circle. It shows wherever friends see you. The picture is saved as a small image in your own profile record, so no file storage service is needed.
- **Levels and achievements:** watching episodes, finishing shows and rating them earn XP towards your level. There are 100 achievements across episodes, genres, variety, friends, habits and more, each bronze to platinum. Friends see your level and achievements on your profile.
- **Cover photo:** once you've rated a show, the banner art of your five highest-rated shows becomes a cover photo on your profile, fading from one to the next. Friends see it too.
- **Friends' ratings:** a badge on covers in Discover and a line on each show's page give your friends' average rating next to AniList's. The "Friends' favorites" filter lists what they rate 70 or higher, with shows you haven't watched first.
- **Reporting, blocking and account deletion:** report or block someone from the menu on their profile; blocked people can't see your list or send you anything. Delete your account and everything in it from the Profile tab.
- **Two versions:** the `github` build is shared by link and updates itself from GitHub releases. The `play` build is for Google Play and leaves the updater out. See `store/README.md` for publishing on Google Play.
- **Picture borders:** thirteen borders for your profile picture unlock as you level up and collect achievements; the rarest ones slowly turn.
- **Your lists in Discover:** the Watching, Want to watch and Watched filters show your own list, most recently updated first.
- **Friends:** add people by username, or share a `kumo://u/<you>` link. Their lists, progress and the shows you both want to watch appear on their profile.
- **Watch together:** suggest an anime to a friend; when they say "I'm in" it lands on both of your Watching together rows.
- **Inbox and notifications:** friend requests, suggestions, replies, and "@friend caught up to you on X".
- **A tour for new people:** right after picking a username, five short screens say what the app is for. It can be skipped at any point, and opened again with **Take the tour** at the bottom of the Profile tab. People who already had Kumo aren't shown it.
- **What you own:** switch on **Track what I own** on the Profile tab and every show and manga gets an **Own it** button. Pick what your copy is on (VHS, DVD, Blu-ray or digital for anime; print or digital for manga; more than one is fine) and add your own notes. Everything saved is listed under **Owned** in My list. It's kept apart from your watch list and only you can see it.

Anime data comes from the public [AniList API](https://anilist.co) (no key needed). Accounts and sharing use Firebase on the free plan, and so does "Describe it", through Gemini's no-cost tier.

## One-time Firebase setup (about 5 minutes)

Without this, the app still builds and Discover works, but lists and friends show a "not set up" notice.

1. Go to <https://console.firebase.google.com>, click **Create a project**, and give it any name. You can turn Google Analytics off.
2. In the project, click the **Android** icon to add an app. Package name: `com.kumo.anime`. Skip the SHA-1. Download `google-services.json` and put it in `app/` (next to `app/build.gradle.kts`).
3. **Build > Authentication > Get started > Sign-in method:** enable **Anonymous** and **Email/Password**.
4. **Build > Firestore Database > Create database:** pick a location near you and start in **production mode**.
5. In Firestore, open the **Rules** tab, replace everything with the contents of [`firestore.rules`](firestore.rules), and click **Publish**. Do this again whenever `firestore.rules` changes; 1.11 added the rule that lets people save what they own, and until it's published **Own it** answers "Couldn't save".
6. For "Describe it": open **AI Services > AI Logic** in the side menu, click **Get started** and choose the **Gemini Developer API**. Stay on the free Spark plan; don't link a billing account, or every search becomes pay-as-you-go. Skip this step and everything else still works; "Describe it" just says it isn't switched on yet.
7. Also for "Describe it": Google only answers a copy of Kumo it can verify (App Check), and enforces that for AI Logic in every project.
   - In the [Google Cloud console](https://console.cloud.google.com/apis/library/playintegrity.googleapis.com), pick the same project and **Enable** the Play Integrity API.
   - In Firebase, open **Security > App Check > Apps**, choose the Android app and register it with **Play Integrity**. It asks for the SHA-256 fingerprint of the key the APK is signed with; `.\gradlew.bat signingReport` prints it (the `githubRelease` entry for the version shared by link).
   - While Kumo is only shared by link, open the app's advanced settings there and set **PLAY_RECOGNIZED** to not required, **LICENSED** to not required and the device integrity level to **Device integrity**. Without this Google rejects every copy that didn't come from Google Play.
8. Rebuild the app.

## Building

Open this folder in Android Studio and press Run, or from a terminal:

```powershell
.\gradlew.bat assembleRelease
```

The APK lands in `app/build/outputs/apk/release/app-release.apk`. Friends can install it directly; their phone will ask them to allow installs from that source.

## Known limits

- **Accounts start out tied to the install.** Until you add an email on the Profile tab, uninstalling or clearing app data loses the account.
- **Background notifications arrive within about 15 minutes**, because Android batches background checks. Instant push needs Firebase Cloud Functions, which requires the paid Blaze plan.
- **Version 1.0 saved one list entry per season.** 1.1 converts your own entries the first time it opens; a friend's list lines up with yours once they update too.
- **AniList sync is one-way.** Changes made in Kumo aren't sent to AniList, private AniList lists can't be read, and shows that were only dropped on AniList aren't imported. The connection is kept on the phone, so it's set up again after a reinstall.
- **"Describe it" runs on Gemini's free tier.** Google gives the whole app a daily allowance shared by everyone using it (the figure is on the rate-limit page in [Google AI Studio](https://aistudio.google.com) for your project). When it runs out, searches say so and work again the next day; nothing is ever charged. On the free tier Google may use what people type to improve its services, and its terms don't allow offering the free tier to people in the EEA, Switzerland or the UK. The model is named in `Describe.kt`; when Google retires it, change the name there.
- **"Describe it" needs a phone Google trusts.** Each search is checked by Play Integrity, so it won't work on an emulator, a rooted phone or one without Google Play services; it says Google couldn't confirm this copy of Kumo. A debug build uses a debug token instead: it's printed to logcat (tag `DebugAppCheckProvider`) on first run and works once added under **App Check > Apps > Manage debug tokens**.
- **Spelling help covers the best-known titles best.** A misspelling is matched against the 500 most popular anime (or manga), then against whatever AniList finds for each correctly spelled word. An obscure one-word title spelled wrong may still come up empty.
- **AniList allows 30 requests a minute.** Fast browsing can pause for a few seconds while the app waits its turn.
- The share link uses a `kumo://` address, which some chat apps don't make tappable. The username in the message always works.
