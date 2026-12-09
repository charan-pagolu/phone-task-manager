# Play Console answers (ready to use)

These are the answers that match what the app does in version 2.2. Check them again if the app changes.

## App content > Privacy policy

Paste the public address where you host `PRIVACY.md` (see the README for hosting options).

## App content > Ads

Does your app contain ads? **No.**

## App content > App access

All functionality is available without special access? **Yes** (no login).

## App content > Content rating

Category: **Utility, productivity, communication, or other**. Answer **No** to every question about violence, sexual content, language, drugs, gambling and user interaction. The app has no user-generated content, chat or sharing between users, and doesn't share the user's location.

## App content > Target audience

Choose **18 and over** (or 13+ if you prefer). The app is not designed for children.

## App content > Data safety

- Does your app collect or share any of the required user data types? **No.**
  - "Collected" means sent off the device. The app has no internet permission, so nothing is collected or shared.
  - The History export only happens when the user chooses Share or Save, and goes where the user picks. Google's Data safety guidance has an exception for transfers the user starts and expects; check its current wording when you fill in the form.
- Is all of the user data collected by your app encrypted in transit? Not applicable (nothing is collected).
- Do you provide a way for users to request that their data is deleted? Not applicable; uninstalling deletes everything.

## App content > Government apps, financial features, health

All **No**.

## Permissions

- **QUERY_ALL_PACKAGES:** the Play build doesn't use it, so no declaration is needed.
- **PACKAGE_USAGE_STATS (Usage Access):** Play has no declaration form for it today. Explain it in the store listing (already done in `store-listing.md`).
- **Location:** foreground only, used just for the Wi-Fi name, and asked only when the user taps "Show Wi-Fi name". If Play Console asks about location, say it is used in the foreground only to display the Wi-Fi network name and is never stored or sent.
- **POST_NOTIFICATIONS:** used only for battery alerts the user turns on.
- **REQUEST_DELETE_PACKAGES:** opens Android's own uninstall prompt when the user taps Uninstall.
