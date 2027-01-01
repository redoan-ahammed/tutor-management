<?php
header('Content-Type: application/json; charset=utf-8');
header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: POST, OPTIONS');
header('Access-Control-Allow-Headers: Content-Type');
header('Cache-Control: no-store, no-cache, must-revalidate');

if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') { http_response_code(204); exit; }
if ($_SERVER['REQUEST_METHOD'] !== 'POST') {
    echo json_encode(['success'=>false,'error'=>'POST required']); exit;
}

require_once __DIR__ . '/mailer.php';

$body = file_get_contents('php://input');
$settings = json_decode($body, true);
if (!is_array($settings)) { echo json_encode(['success'=>false,'error'=>'Invalid JSON']); exit; }

date_default_timezone_set('Asia/Dhaka');

$subject = '✅ টিউটর অ্যাপ — টেস্ট মেইল';
$html = '<div style="font-family:Arial,sans-serif;max-width:480px;margin:0 auto;padding:20px;background:#fff">
  <div style="background:linear-gradient(135deg,#6366f1,#a855f7);border-radius:12px;padding:20px;text-align:center;color:#fff">
    <div style="font-size:28px;margin-bottom:6px">🎉</div>
    <div style="font-size:17px;font-weight:700">টেস্ট মেইল সফল!</div>
  </div>
  <p style="color:#333;font-size:14px;margin-top:16px">আপনার SMTP সেটিংস সঠিকভাবে কাজ করছে। এখন থেকে আপনি নির্ধারিত সময়ে আজকের রুটিন এবং রাতের হাজিরা রিপোর্ট এই ইমেইলে পাবেন।</p>
  <p style="color:#999;font-size:12px;margin-top:16px">পাঠানো হয়েছে: ' . date('d M Y, h:i A') . '</p>
</div>';

$error = null;
$ok = tutor_send_email($settings, $subject, $html, $error);
echo json_encode($ok ? ['success'=>true] : ['success'=>false,'error'=>$error]);
