# Tutor Management — Android App v3.1 (Fully Native, Final Polish)

A fully **native** Android app for the website (https://retest.unaux.com/b/).
No WebView. Same design, colors and icon as the website, now with the same
**Hind Siliguri** font as the website. The app and website sync both ways
through the same `api/load.php` + `api/save.php`.

## Install
- File: `tutor-management-v3.1.apk` (version 3.1, code 31)
- **Update**-installs over v3.0/v2.1 (same package
  `com.redoan.tutormanagement`, same signing key) — do not uninstall the old app.
- Tap **Allow** if asked for notification permission.

## Notifications — why they did not work on the website, and will in the app
The website bug: if stored settings had no `notif*` keys, the defaults were
never merged, so the scheduler did not run even though Settings showed ON.
A fix is ready in `~/workspace/tutor-management/website-updates/index.html`
(JS logic only, design unchanged) — uploading it to the hosting
`/htdocs/b/index.html` fixes website notifications too. Details are in that
folder's `CHANGES.md`.

App notifications are native (AlarmManager), arrive even when the app is
closed, and follow the website Settings toggles/times exactly (missing key = ON,
morning default 00:05, evening default 22:00):
- Morning routine (notifMorningTime), evening attendance (notifEveningTime;
  skipped if today's attendance is already marked), 10 minutes before class
  (next 7 days, window advances daily by itself), reminders at the exact time,
  Monday 10 AM payment dues (if any are outstanding).
- Settings shows permission + exact-alarm status, battery guidance, a button
  to open notification settings directly, and a test notification. Without
  permission the test button asks for it first (it used to fail silently — fixed).
- Scheduling logic verified by JVM tests: 21/21 pass (`tests/NotifLogicTest.java`).

## Polished/fixed in v3.1
- Hind Siliguri (Regular/Medium/SemiBold/Bold, OFL) bundled — the website's
  exact typography, same font in PDF reports.
- Ripple touch feedback on all buttons/cards/nav/FAB/sheets, drag handle on sheets.
- The top dot pulses while syncing, so sync status is visible.
- PDF: long lines wrap, alternate row shading, Hind Siliguri.
- Bug fix: the evening attendance skip did not actually work (boolean/int
  mismatch) — it now skips correctly when today's attendance is marked, and
  stale-date data no longer causes a wrong skip. With the master toggle off,
  no notification fires even at fire time.
- All sections/buttons re-audited: 121 click handlers, no dead buttons.

## Features (since v3.0)
Dashboard, Students, Attendance, Payments, Exams, Routine, Reminders,
Income-Expense, Reports, Archive, Notes, Number Directory, Settings (theme,
auto lock, notifications, email/SMTP+cron, password, backup/restore, reset).
Two-way sync + offline cache, step-by-step back button + exit confirm.

## Source code
`tutor-management-source.zip` — complete native project + tests.
Build: `./build.sh`. The signing key is not in the zip.

## Known limitations
- PDF reports are close to the website's print design, not identical.
- Not tested on an emulator; needs testing on a real phone.

## On-phone test checklist
1. Update-install over v3.0 + login/data intact, font changed
2. Settings, Notifications: permission and exact alarm show OK;
   "Test" produces 2 notifications
3. Set morning/evening times 2-3 minutes ahead, close the app and wait —
   notifications arrive; with attendance marked, the evening one is skipped
4. Change in app appears on website, change on website appears in app (sync)
5. Back button step by step, all sections/buttons, PDF report opens
6. After uploading the website fix, test website notifications
