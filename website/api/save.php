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

$dataDir  = __DIR__ . '/../data';
$mainFile = $dataDir . '/main.json';   // students, ledger, notes, routine, etc.
$metaFile = $dataDir . '/meta.json';   // timestamps only

if (!is_dir($dataDir)) mkdir($dataDir, 0777, true);

$body = file_get_contents('php://input');
if (!$body) { echo json_encode(['success'=>false,'error'=>'Empty body']); exit; }
$inc = json_decode($body, true);
if ($inc === null) { echo json_encode(['success'=>false,'error'=>'Invalid JSON']); exit; }

$incTs = isset($inc['_updatedAt']) ? (int)$inc['_updatedAt'] : time()*1000;

// ---- Wipe ----
if (!empty($inc['_wiped'])) {
    foreach (glob($dataDir.'/*.json') as $f) @unlink($f);
    _write($metaFile, ['_updatedAt'=>0,'_keyTs'=>[],'_version'=>'7.0']);
    echo json_encode(['success'=>true]); exit;
}

// ---- Read current meta ----
$meta = _read($metaFile, ['_updatedAt'=>0,'_keyTs'=>[],'_version'=>'7.0']);
$serverTs  = (int)($meta['_updatedAt'] ?? 0);
$serverKTs = $meta['_keyTs'] ?? [];
$clientKTs = $inc['_keyTs'] ?? [];

// ---- MAIN keys (small, always in one file) ----
$mainKeys = ['tutor_students','tutor_exams','tutor_routine','tutor_reminders',
             'tutor_settings','tutor_activity','tutor_ledger','tutor_notes','tutor_password','tutor_contacts'];

$main = _read($mainFile, []);
$newKTs = $serverKTs;

foreach ($mainKeys as $k) {
    if (!array_key_exists($k, $inc)) continue;
    $ckt = isset($clientKTs[$k]) ? (int)$clientKTs[$k] : $incTs;
    $skt = isset($serverKTs[$k]) ? (int)$serverKTs[$k] : $serverTs;
    if ($ckt >= $skt) {
        $main[$k] = $inc[$k];
        $newKTs[$k] = $ckt;
    }
}
_write($mainFile, $main);

// ---- MONTHLY keys (attendance, payments) — per-month files ----
// শুধু client-এর পাঠানো মাসগুলো update করো, বাকিগুলো intact
foreach (['tutor_attendance'=>'att','tutor_payments'=>'pay'] as $k=>$pfx) {
    if (!array_key_exists($k, $inc) || !is_array($inc[$k])) continue;
    $ckt = isset($clientKTs[$k]) ? (int)$clientKTs[$k] : $incTs;
    $skt = isset($serverKTs[$k]) ? (int)$serverKTs[$k] : $serverTs;
    if ($ckt < $skt) continue; // server newer — skip

    // Group records by YYYY-MM
    $grouped = [];
    foreach ($inc[$k] as $rec) {
        $ym = ($k === 'tutor_attendance')
            ? (isset($rec['date']) ? substr($rec['date'],0,7) : 'unknown')
            : sprintf('%d-%02d', $rec['year']??date('Y'), $rec['month']??date('n'));
        $grouped[$ym][] = $rec;
    }
    foreach ($grouped as $ym => $recs) {
        $safe = preg_replace('/[^0-9\-]/','', $ym);
        _write($dataDir.'/'.$pfx.'_'.$safe.'.json', $recs);
    }
    $newKTs[$k] = $ckt;
}

// ---- Update meta ----
$allTs = array_merge([$incTs, $serverTs], array_values($newKTs));
$globalTs = max($allTs);
_write($metaFile, ['_updatedAt'=>$globalTs,'_keyTs'=>$newKTs,'_version'=>'7.0']);

echo json_encode(['success'=>true,'savedAt'=>$globalTs,'keyTs'=>$newKTs]);

// ---- Helpers ----
function _read($path, $default=[]) {
    if (!file_exists($path)) return $default;
    $d = @json_decode(@file_get_contents($path), true);
    return is_array($d) ? $d : $default;
}
function _write($path, $data) {
    $enc = json_encode($data, JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES);
    $tmp = $path.'.tmp.'.getmypid();
    if (@file_put_contents($tmp, $enc, LOCK_EX) !== false) {
        if (!@rename($tmp, $path)) { @unlink($tmp); @file_put_contents($path, $enc, LOCK_EX); }
    } else { @file_put_contents($path, $enc, LOCK_EX); }
    @chmod($path, 0666);
}
