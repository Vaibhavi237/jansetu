# Google Play listing for JanSetu

## Before you upload — things only you can do

1. **Deploy the backend over HTTPS** (Postgres, a strong `JWT_SECRET`, `DEV_OTP_ECHO=false`, `SUPPORT_EMAIL` set),
   then set `jansetu.releaseApiUrl` in `android/gradle.properties` and rebuild. The bundle built so far points at
   the placeholder `https://api.jansetu.example` and cannot log anyone in.
2. **Connect an SMS provider** in `backend/app/services/notify.py` (`SmsSender`). Without it nobody receives an OTP.
   In India this needs DLT sender and template registration.
3. **Create the Play Console developer account** (one-time USD 25). New personal accounts must run a closed test
   with at least 12 testers for 14 days before production access is granted.
4. **Give Google's reviewers a way in:** Play Console → App content → App access. Provide a test phone number and
   how to get its OTP (for example a fixed code for that one number on the backend).
5. Confirm the package name `com.jansetu.app` — it can never be changed after the first upload.

## Store listing

- **App name:** JanSetu
- **Short description (80 max):** Report civic issues with a photo and track them until they're fixed.
- **Category:** Social (alternative: Tools)
- **Contact email:** the same address as `SUPPORT_EMAIL`
- **Privacy policy URL:** `https://<your-backend>/legal/privacy`

**Full description**

> JanSetu connects you with the people responsible for fixing your neighbourhood.
>
> Spotted a pothole, a broken streetlight, a water leak or an overflowing bin? Take a photo, add the location and
> submit. Your report goes to the local authority, and you can follow it step by step: received, verified,
> assigned, in progress, resolved.
>
> • Report in seconds — photo, category and GPS location
> • Track every report on a clear status timeline
> • Get notified whenever the status changes
> • Earn civic points and badges, and climb the leaderboard
> • Join community groups to discuss local issues and organise clean-up drives
> • Ask Jal Saathi, the built-in assistant, how things work
> • Emergency SOS: quick-dial helplines and alert your emergency contacts with your location
>
> JanSetu's SOS feature does not contact the police or emergency services directly. In an emergency, call 112.

**Graphics (in this folder):** `icon-512.png`, `feature-graphic-1024x500.png`, `screenshots/` (6 phone screenshots,
1080×2400, taken from the emulator with test data — retake them against your real deployment if you prefer).

## App content declarations

- **Ads:** No ads.
- **Target audience:** 18+ (simplest; avoids the Families policy).
- **Content rating questionnaire:** users can interact and share content (community posts); shares location;
  no violence, gambling or purchases.
- **User-generated content:** the app has "Report post" (hides the post for the reporter and queues it at
  `GET /admin/flags`; staff remove posts with `DELETE /admin/posts/{id}`). Someone must actually review that queue.
  There is no block-user feature yet; add one if Play review asks for it.
- **Government apps declaration:** JanSetu is not an official government app. Do not imply it is unless you hold
  written authorisation, which Play will ask you to upload.
- **Account deletion URL:** `https://<your-backend>/legal/delete-account` (in-app: Profile → Delete account).

## Data safety form

Data is encrypted in transit: **Yes**. Users can request deletion: **Yes**. Data shared with third parties: **None**
(SMS and AI providers act as processors).

| Data type | Collected | Purpose | Required |
|---|---|---|---|
| Phone number | Yes | Account management, app functionality | Required |
| Name | Yes | App functionality | Required |
| Precise location | Yes — only when attached to a report or SOS | App functionality | Optional |
| Photos | Yes — report photos | App functionality | Optional |
| Other in-app messages (posts, comments, assistant chat) | Yes | App functionality | Optional |
| Contacts (emergency contacts typed in by the user) | Yes | App functionality | Optional |

If you add Firebase push notifications later, also declare **Device or other IDs**.

## Permissions the app requests

`INTERNET`, `ACCESS_FINE_LOCATION`, `ACCESS_COARSE_LOCATION` (foreground only, asked when the user taps
"Use my current location" or sends an SOS). No camera, storage, SMS, call or background-location permission:
photos use the system camera and photo picker, and calls/SMS open the phone's own apps.
