<?php
/**
 * এই ফাইলটি নির্ধারিত সময়ে (Cron Job দিয়ে) চালাতে হবে যাতে ইমেইল নোটিফিকেশন পাঠানো যায়।
 *
 * আপনার হোস্টিং-এ যদি Cron Job সাপোর্ট না থাকে, তাহলে একটি ফ্রি এক্সটার্নাল
 * "ওয়েব ক্রন" সার্ভিস ব্যবহার করুন — যেমন cron-job.org, EasyCron বা Uptime Robot।
 * ঐ সার্ভিসে অ্যাকাউন্ট খুলে নিচের URL-টি (অ্যাপের সেটিংস পেইজ থেকে কপি করে)
 * "প্রতি ১ মিনিটে" (বা যতবার সাপোর্ট করে) চালানোর জন্য বসিয়ে দিলেই হবে —
 * এতে আপনার হোস্টিং-এর নিজস্ব Cron Job লাগবে না, সম্পূর্ণ স্বয়ংক্রিয়ভাবে
 * সার্ভার থেকেই চলবে (আপনি ওয়েবসাইটে না থাকলেও)।
 *
 * URL (browser/curl/wget/ওয়েবক্রন সার্ভিস দিয়ে): https://yourdomain.com/api/cron.php?key=YOUR_SECRET
 * (সিকিউরিটি key অ্যাপের সেটিংস পেইজে পাওয়া যাবে)
 * অথবা হোস্টিং-এ Cron Job সাপোর্ট থাকলে CLI দিয়েও চালানো যায়:  php /path/to/api/cron.php
 */

date_default_timezone_set('Asia/Dhaka');

$dataDir   = __DIR__ . '/../data';
$mainFile  = $dataDir . '/main.json';
$stateFile = $dataDir . '/cron_state.json';

$isCli = (php_sapi_name() === 'cli');
if (!$isCli) header('Content-Type: text/plain; charset=utf-8');

$main     = _read($mainFile, []);
$settings = $main['tutor_settings'] ?? [];

// ---- সিকিউরিটি চেক (URL দিয়ে চালালে) ----
if (!$isCli) {
    $key = $_GET['key'] ?? '';
    $expected = $settings['cronSecret'] ?? '';
    if (!$expected || !hash_equals((string)$expected, (string)$key)) {
        http_response_code(403);
        echo "Forbidden\n";
        exit;
    }
}

if (empty($settings['emailNotifEnabled'])) {
    echo "email notifications disabled\n";
    exit;
}

require_once __DIR__ . '/mailer.php';

$state  = _read($stateFile, []);
$today  = date('Y-m-d');
$nowHM  = date('H:i');

$students = $main['tutor_students'] ?? [];
$routine  = $main['tutor_routine'] ?? [];

$dayIdx = (int) date('w'); // 0=রবি ... 6=শনি (JS getDay() এর সাথে মিল রেখে)
$bengaliDays = ['রবিবার','সোমবার','মঙ্গলবার','বুধবার','বৃহস্পতিবার','শুক্রবার','শনিবার'];
$dayName = $bengaliDays[$dayIdx];

$studentsById = [];
foreach ($students as $s) { $studentsById[$s['id']] = $s; }

// আজকের রুটিন স্লট (আর্কাইভ করা স্টুডেন্ট বাদ)
$todaySlots = [];
foreach ($routine as $r) {
    if ((int)($r['day'] ?? -1) !== $dayIdx) continue;
    if (!empty($r['studentId'])) {
        $st = $studentsById[$r['studentId']] ?? null;
        if ($st && ($st['status'] ?? '') === 'archived') continue;
    }
    $todaySlots[] = $r;
}
usort($todaySlots, function ($a, $b) {
    return strcmp($a['startTime'] ?? '', $b['startTime'] ?? '');
});

// ================= ১. দৈনিক রুটিন ইমেইল =================
// নোট: এক্সটার্নাল ওয়েবক্রন সার্ভিস (যেমন cron-job.org) প্রতি মিনিটে না চালিয়ে
// ৫-১৫ মিনিট পর পর চালাতে পারে, তাই ঠিক ঐ মিনিটে না মিলে গেলেও (নির্ধারিত সময়ের
// পরে প্রথমবার চালু হলে) মেইল পাঠানো হয় — একবার পাঠানো হয়ে গেলে state দিয়ে
// দিনে একবারের বেশি পাঠানো আটকানো হয়।
$routineTime = $settings['emailRoutineTime'] ?? '';
if (!empty($settings['emailRoutineEnabled']) && $routineTime !== '' && $nowHM >= $routineTime) {
    $sentKey = 'routine_' . $today;
    if (empty($state[$sentKey])) {
        $html = build_routine_email($todaySlots, $studentsById, $dayName, $today);
        $error = null;
        $ok = tutor_send_email($settings, "📚 আজকের ক্লাস রুটিন — $dayName", $html, $error);
        $state[$sentKey] = $ok ? 'sent' : ('failed: ' . $error);
        _write($stateFile, $state);
        echo 'routine email: ' . ($ok ? 'sent' : $error) . "\n";
    }
}

// ================= ২. রাতের হাজিরা রিপোর্ট =================
$reportTime = $settings['emailAttendanceTime'] ?? '23:00';
if (!empty($settings['emailAttendanceEnabled']) && $nowHM >= $reportTime) {
    $sentKey = 'attreport_' . $today;
    if (empty($state[$sentKey])) {
        $attFile = $dataDir . '/att_' . substr($today, 0, 7) . '.json';
        $attRecords = _read($attFile, []);
        $attByStudent = [];
        foreach ($attRecords as $rec) {
            if (($rec['date'] ?? '') === $today && !empty($rec['studentId'])) {
                $attByStudent[$rec['studentId']] = $rec['status'] ?? '';
            }
        }
        $html = build_attendance_report_email($todaySlots, $studentsById, $attByStudent, $dayName, $today);
        $error = null;
        $ok = tutor_send_email($settings, "✅ রাতের হাজিরা রিপোর্ট — $dayName", $html, $error);
        $state[$sentKey] = $ok ? 'sent' : ('failed: ' . $error);
        _write($stateFile, $state);
        echo 'attendance report: ' . ($ok ? 'sent' : $error) . "\n";
    }
}

// পুরনো (৭ দিনের বেশি) state এন্ট্রি মুছে ফেলি, ফাইল যেন বড় না হয়
foreach (array_keys($state) as $k) {
    if (preg_match('/(\d{4}-\d{2}-\d{2})$/', $k, $m)) {
        if ($m[1] < date('Y-m-d', strtotime('-7 days'))) unset($state[$k]);
    }
}
_write($stateFile, $state);

echo "ok\n";

// ================= Helpers =================
function _read($path, $default = []) {
    if (!file_exists($path)) return $default;
    $d = @json_decode(@file_get_contents($path), true);
    return is_array($d) ? $d : $default;
}
function _write($path, $data) {
    $enc = json_encode($data, JSON_UNESCAPED_UNICODE | JSON_UNESCAPED_SLASHES | JSON_PRETTY_PRINT);
    $tmp = $path . '.tmp.' . getmypid();
    if (@file_put_contents($tmp, $enc, LOCK_EX) !== false) {
        if (!@rename($tmp, $path)) { @unlink($tmp); @file_put_contents($path, $enc, LOCK_EX); }
    } else {
        @file_put_contents($path, $enc, LOCK_EX);
    }
    @chmod($path, 0666);
}

function build_routine_email($slots, $studentsById, $dayName, $date) {
    if (empty($slots)) {
        $rows = '<p style="color:#666;font-size:14px">আজকে কোনো ক্লাস নির্ধারিত নেই।</p>';
    } else {
        $rows = '';
        foreach ($slots as $slot) {
            $st = !empty($slot['studentId']) ? ($studentsById[$slot['studentId']] ?? null) : null;
            $name = $st ? htmlspecialchars($st['name']) : '';
            $subject = htmlspecialchars($slot['subject'] ?? '—');
            $time = htmlspecialchars($slot['startTime'] ?? '') . (!empty($slot['endTime']) ? ' – ' . htmlspecialchars($slot['endTime']) : '');
            $rows .= "<div style='padding:10px 14px;border-left:4px solid #6366f1;background:#f4f4f8;border-radius:8px;margin-bottom:8px'>
                <div style='font-weight:700;font-size:15px;color:#111'>$subject</div>
                <div style='font-size:13px;color:#555;margin-top:2px'>" . ($name ? "👤 $name &nbsp; " : '') . ($time ? "⏰ $time" : '') . "</div>
            </div>";
        }
    }
    return "<div style='font-family:Arial,sans-serif;max-width:520px;margin:0 auto;padding:20px;background:#fff'>
        <h2 style='color:#6366f1;margin:0 0 4px'>📅 আজকের ক্লাস রুটিন — $dayName</h2>
        <div style='color:#888;font-size:13px;margin-bottom:16px'>$date</div>
        $rows
    </div>";
}

function build_attendance_report_email($slots, $studentsById, $attByStudent, $dayName, $date) {
    $header = "<h2 style='color:#6366f1;margin:0 0 4px'>✅ রাতের হাজিরা রিপোর্ট — $dayName</h2>
        <div style='color:#888;font-size:13px;margin-bottom:16px'>$date</div>";
    if (empty($slots)) {
        return "<div style='font-family:Arial,sans-serif;max-width:520px;margin:0 auto;padding:20px;background:#fff'>
            $header
            <p style='color:#666;font-size:14px'>আজকে রুটিন অনুযায়ী কোনো ক্লাস নির্ধারিত ছিল না।</p>
        </div>";
    }
    $rows = '';
    foreach ($slots as $slot) {
        $st = !empty($slot['studentId']) ? ($studentsById[$slot['studentId']] ?? null) : null;
        $name = $st ? htmlspecialchars($st['name']) : '(নাম নেই)';
        $subject = htmlspecialchars($slot['subject'] ?? '—');
        $status = !empty($slot['studentId']) ? ($attByStudent[$slot['studentId']] ?? null) : null;
        if ($status === 'present') { $label = '✅ উপস্থিত'; $color = '#16a34a'; }
        elseif ($status === 'absent') { $label = '❌ অনুপস্থিত'; $color = '#dc2626'; }
        elseif ($status === 'off') { $label = '🔒 বন্ধ'; $color = '#d97706'; }
        else { $label = '⚠️ হাজিরা দেওয়া হয়নি'; $color = '#9090b0'; }
        $rows .= "<div style='display:flex;justify-content:space-between;align-items:center;padding:10px 14px;background:#f4f4f8;border-radius:8px;margin-bottom:8px'>
            <div><div style='font-weight:700;font-size:14px;color:#111'>$name</div><div style='font-size:12px;color:#666'>$subject</div></div>
            <div style='font-weight:700;font-size:13px;color:$color;white-space:nowrap;padding-left:10px'>$label</div>
        </div>";
    }
    return "<div style='font-family:Arial,sans-serif;max-width:520px;margin:0 auto;padding:20px;background:#fff'>
        $header
        $rows
    </div>";
}
