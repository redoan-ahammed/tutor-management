# Tutor Management

**Tutor Management** is a complete tuition / private-tutor management system with a
**native Android app** and a **PHP web app** that stay **synced with each other** in
real time. Manage students, attendance, payments, exams, routine, reminders,
income–expense and reports from your phone or browser — change something in one
place and it appears in the other.

A complete app and website for keeping student, attendance, payment, exam,
routine, reminder and income-expense records — both stay in sync with each other.

## Features

- **Students** — add / edit / delete, archive & restore, search, class filter,
  full student profile with attendance calendar, payments and exam history
- **Attendance** — daily quick attendance + monthly grid
- **Payments** — monthly dues, paid/partial tracking, auto income entry
- **Exams** — marks, grade percentage, filters, PDF report
- **Routine** — weekly class schedule with colors, PDF export
- **Reminders** — pending / done tracking with exact-time notifications
- **Income-Expense** — monthly ledger with automatic carry-over savings
- **Reports** — monthly summary, attendance/payment/range reports as PDF
- **Notes & Number Directory** — notes, contacts with one-tap call
- **Backup / Restore** — full JSON backup export and import
- **Email reports** — optional SMTP daily routine & attendance report via cron

## Android App

- Fully **native** Android app (no WebView), same design, colors and icon as the website
- **Two-way sync** with the website through the PHP API, offline cache with auto re-sync
- **Native notifications**: morning routine summary, evening attendance reminder,
  class reminder 10 minutes before, reminder alerts, payment-due summary —
  works even when the app is closed
- Step-by-step back navigation, splash screen, Hind Siliguri Bengali typography
- Package: `com.redoan.tutormanagement` · minSdk 24 · targetSdk 35

Source code is in [`android-app/`](android-app/).

## Website

- Single-page Bengali web app (`website/index.html`) with a small PHP JSON API
  (`website/api/load.php`, `website/api/save.php`) — no database needed,
  data is stored as JSON files with per-key timestamps for conflict-safe sync
- PWA-ready: `manifest.json` + service worker (`sw.js`)
- Optional cron endpoint (`website/api/cron.php`) for scheduled email reports

Deploy the `website/` folder on any PHP hosting and open `setup.php` once.

> **Note:** live data files (`data/*.json` — students, password, SMTP settings)
> are intentionally **not** included in this repository.

## Tech Stack

- Android: Java (native Views), AlarmManager notifications
- Web: HTML/CSS/JavaScript, PHP, JSON file storage
- Sync: REST-style JSON API with per-key last-write-wins timestamps

## Keywords

tutor management app, tuition management, student management, attendance tracker,
payment tracker, private tutor app, coaching management, tuition management,
student attendance, tuition accounts, teacher app, attendance register

## Developer

**Developer Redoan** (Redoan Ahammed) — Bangladeshi Web Developer, Blogger &
Musical Artist · Founder, Siox Social · https://redoanahammedweb.blogspot.com/

## License
MIT - see LICENSE. Copyright (c) 2027 Redoan Ahammed.
