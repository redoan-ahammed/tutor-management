# টিউটর ম্যানেজমেন্ট — Android App v3.1 (Fully Native, Final Polish)

ওয়েবসাইটের (https://retest.unaux.com/b/) সম্পূর্ণ **native** Android অ্যাপ।
কোনো WebView নেই। ওয়েবসাইটের একই ডিজাইন/রঙ/আইকন, এখন ওয়েবসাইটের
একই **Hind Siliguri** ফন্টসহ। অ্যাপ ও ওয়েবসাইট একই
`api/load.php` + `api/save.php` দিয়ে দুই দিকেই সিঙ্ক হয়।

## ইনস্টল
- ফাইল: `tutor-management-v3.1.apk` (version 3.1, code 31)
- v3.0/v2.1-এর উপরেই **Update** ইনস্টল হবে (একই package
  `com.redoan.tutormanagement`, একই signing key) — পুরনো অ্যাপ মুছবেন না।
- নোটিফিকেশন permission চাইলে **Allow** দিন।

## নোটিফিকেশন — ওয়েবসাইটে কেন কাজ করত না, অ্যাপে কেন করবে
ওয়েবসাইটের bug: stored settings-এ `notif*` key না থাকলে defaults merge
হতো না, তাই Settings-এ ON দেখালেও scheduler চলত না। এর fix তৈরি আছে
`~/workspace/tutor-management/website-updates/index.html`-এ (শুধু JS logic,
ডিজাইন অপরিবর্তিত) — hosting-এর `/htdocs/b/index.html`-এ upload করলেই
ওয়েবসাইটের নোটিফিকেশনও ঠিক হবে। বিস্তারিত ওই ফোল্ডারের `CHANGES.md`-তে।

অ্যাপে নোটিফিকেশন native (AlarmManager), অ্যাপ বন্ধ থাকলেও আসে, এবং
ওয়েবসাইটের Settings-এর toggle/time হুবহু মানে (missing key = ON,
সকাল default 00:05, সন্ধ্যা default 22:00):
- 📚 সকালের রুটিন (notifMorningTime), ✅ সন্ধ্যার হাজিরা (notifEveningTime;
  আজকের হাজিরা দেওয়া থাকলে skip), ⏰ ক্লাসের ১০ মিনিট আগে (পরের ৭ দিন,
  প্রতিদিন নিজে নিজে window এগিয়ে নেয়), 🔔 রিমাইন্ডার ঠিক সময়ে,
  💰 সোমবার ১০টায় পেমেন্ট বকেয়া (বাকি থাকলে)।
- Settings-এ permission + exact-alarm অবস্থা, ব্যাটারি guidance, সরাসরি
  নোটিফিকেশন সেটিংস খোলার বাটন ও টেস্ট নোটিফিকেশন আছে। Permission না
  থাকলে টেস্ট বাটন আগে অনুমতি চাইবে (আগে silent fail হতো — fixed)।
- Scheduling logic JVM test-এ যাচাই: 21/21 pass (`tests/NotifLogicTest.java`)।

## v3.1-এ যা polish/fix হয়েছে
- Hind Siliguri (Regular/Medium/SemiBold/Bold, OFL) bundled — ওয়েবসাইটের
  হুবহু typography, PDF রিপোর্টেও একই ফন্ট।
- সব বাটন/কার্ড/nav/FAB/sheet-এ ripple touch feedback, sheet-এ drag handle।
- সিঙ্ক চললে উপরের dot pulse করে; সিঙ্ক অবস্থা বোঝা যায়।
- PDF: লম্বা লাইন wrap, alternate row shading, Hind Siliguri।
- Bug fix: সন্ধ্যার হাজিরা skip আসলে কাজ করত না (boolean/int mismatch) —
  এখন আজকের হাজিরা থাকলে ঠিকই skip হয়; পুরনো তারিখের data দিয়ে ভুল
  skip-ও হবে না। Master toggle বন্ধ থাকলে fire-time-এও নোটিফিকেশন যাবে না।
- সব section/button আবার audit: 121টি click handler, dead button নেই।

## ফিচার (v3.0 থেকে)
ড্যাশবোর্ড, স্টুডেন্ট, হাজিরা, পেমেন্ট, পরীক্ষা, রুটিন, রিমাইন্ডার,
আয়-ব্যয়, রিপোর্ট, আর্কাইভ, নোটস, নম্বর ডাইরেক্টরি, সেটিংস (থিম, অটো লক,
নোটিফিকেশন, ইমেইল/SMTP+cron, পাসওয়ার্ড, ব্যাকআপ/রিস্টোর, reset)।
দুই দিকের সিঙ্ক + অফলাইন ক্যাশ, back button ধাপে ধাপে + exit confirm।

## সোর্স কোড
`tutor-management-source.zip` — সম্পূর্ণ native প্রজেক্ট + tests।
Build: `./build.sh`। Signing key zip-এ নেই।

## জানা সীমাবদ্ধতা
- PDF রিপোর্ট ওয়েবসাইটের print design-এর কাছাকাছি, হুবহু নয়।
- Emulator-এ টেস্ট হয়নি; আসল ফোনে টেস্ট দরকার।

## ফোনে টেস্ট checklist
1. v3.0-এর উপর Update ইনস্টল + লগইন/ডেটা ঠিক আছে কিনা, ফন্ট বদলেছে কিনা
2. Settings → নোটিফিকেশন: permission ✅, exact alarm ✅ দেখায় কিনা;
   "পরীক্ষা করুন"-এ ২টি নোটিফিকেশন আসে কিনা
3. সকাল/সন্ধ্যার সময় ২-৩ মিনিট পরে সেট করে অ্যাপ বন্ধ করে অপেক্ষা —
   নোটিফিকেশন আসে কিনা; হাজিরা দিয়ে রাখলে সন্ধ্যারটা skip হয় কিনা
4. অ্যাপে বদল → ওয়েবসাইটে, ওয়েবসাইটে বদল → অ্যাপে (সিঙ্ক)
5. Back button ধাপে ধাপে, সব section/button, PDF রিপোর্ট খোলে কিনা
6. Website fix upload-এর পর ওয়েবসাইটে নোটিফিকেশন টেস্ট
