<?php
header('Content-Type: application/json; charset=utf-8');
header('Cache-Control: no-store, no-cache, must-revalidate, max-age=0');
header('Pragma: no-cache');
header('Expires: 0');
header('Access-Control-Allow-Origin: *');
header('Access-Control-Allow-Methods: GET, OPTIONS');
header('Access-Control-Allow-Headers: Content-Type');

if ($_SERVER['REQUEST_METHOD'] === 'OPTIONS') { http_response_code(204); exit; }

$dataDir  = __DIR__ . '/../data';
$metaFile = $dataDir . '/meta.json';
$mainFile = $dataDir . '/main.json';

// ---- Fresh install ----
if (!file_exists($metaFile)) {
    // পুরানো app_data.json থেকে migrate করো (একবারের জন্য)
    $oldFile = $dataDir.'/app_data.json';
    if (file_exists($oldFile)) {
        $old = @json_decode(@file_get_contents($oldFile), true);
        if ($old && is_array($old)) {
            _migrate($old, $dataDir, $mainFile, $metaFile);
            // migrate করার পরে নিচে পড়বে
        }
    }
    if (!file_exists($metaFile)) {
        echo json_encode(['success'=>true,'updated'=>true,'data'=>['_updatedAt'=>0,'_keyTs'=>[],'_version'=>'7.0']]);
        exit;
    }
}

$meta = @json_decode(@file_get_contents($metaFile), true);
if (!$meta) {
    echo json_encode(['success'=>true,'updated'=>true,'data'=>['_updatedAt'=>0,'_keyTs'=>[],'_version'=>'7.0']]);
    exit;
}

$serverTs  = (int)($meta['_updatedAt'] ?? 0);
$serverKTs = $meta['_keyTs'] ?? [];
$clientTs  = isset($_GET['since']) ? (int)$_GET['since'] : 0;

// Global check — কিছুই নতুন নেই
if ($clientTs > 0 && $clientTs >= $serverTs) {
    echo json_encode(['success'=>true,'updated'=>false,'serverTs'=>$serverTs]);
    exit;
}

// ---- Client-এর per-key timestamps ----
$clientKTs = [];
if (!empty($_GET['keyTs'])) {
    $clientKTs = @json_decode(rawurldecode($_GET['keyTs']), true) ?: [];
}

// ---- Build response ----
$data = ['_updatedAt'=>$serverTs,'_keyTs'=>$serverKTs,'_version'=>'7.0'];

// main.json (students, ledger, notes, etc.) — পুরো file, ছোট
$main = @json_decode(@file_get_contents($mainFile), true) ?: [];
$mainKeys = ['tutor_students','tutor_exams','tutor_routine','tutor_reminders',
             'tutor_settings','tutor_activity','tutor_ledger','tutor_notes','tutor_password','tutor_contacts'];
foreach ($mainKeys as $k) {
    $skt = isset($serverKTs[$k]) ? (int)$serverKTs[$k] : $serverTs;
    $ckt = isset($clientKTs[$k]) ? (int)$clientKTs[$k] : 0;
    if ($skt > $ckt && array_key_exists($k, $main)) {
        $data[$k] = $main[$k];
    }
}

// attendance — শুধু client-এর চেয়ে নতুন মাসগুলো
$sktAtt = isset($serverKTs['tutor_attendance']) ? (int)$serverKTs['tutor_attendance'] : $serverTs;
$cktAtt = isset($clientKTs['tutor_attendance']) ? (int)$clientKTs['tutor_attendance'] : 0;
if ($sktAtt > $cktAtt) {
    $att = [];
    foreach (glob($dataDir.'/att_*.json') as $f) {
        $recs = @json_decode(@file_get_contents($f), true);
        if (is_array($recs)) $att = array_merge($att, $recs);
    }
    $data['tutor_attendance'] = $att;
}

// payments — শুধু নতুন
$sktPay = isset($serverKTs['tutor_payments']) ? (int)$serverKTs['tutor_payments'] : $serverTs;
$cktPay = isset($clientKTs['tutor_payments']) ? (int)$clientKTs['tutor_payments'] : 0;
if ($sktPay > $cktPay) {
    $pay = [];
    foreach (glob($dataDir.'/pay_*.json') as $f) {
        $recs = @json_decode(@file_get_contents($f), true);
        if (is_array($recs)) $pay = array_merge($pay, $recs);
    }
    $data['tutor_payments'] = $pay;
}

echo json_encode(['success'=>true,'updated'=>true,'data'=>$data]);

// ---- One-time migration from app_data.json ----
function _migrate($old, $dataDir, $mainFile, $metaFile) {
    $mainKeys = ['tutor_students','tutor_exams','tutor_routine','tutor_reminders',
                 'tutor_settings','tutor_activity','tutor_ledger','tutor_notes','tutor_password','tutor_contacts'];
    $main = [];
    foreach ($mainKeys as $k) { if (isset($old[$k])) $main[$k] = $old[$k]; }
    _writeJson($mainFile, $main);

    foreach (['tutor_attendance'=>'att','tutor_payments'=>'pay'] as $k=>$pfx) {
        if (!isset($old[$k]) || !is_array($old[$k])) continue;
        $grouped = [];
        foreach ($old[$k] as $rec) {
            $ym = ($k==='tutor_attendance')
                ? (isset($rec['date']) ? substr($rec['date'],0,7) : 'unknown')
                : sprintf('%d-%02d', $rec['year']??date('Y'), $rec['month']??date('n'));
            $grouped[$ym][] = $rec;
        }
        foreach ($grouped as $ym=>$recs) {
            $safe = preg_replace('/[^0-9\-]/','', $ym);
            _writeJson($dataDir.'/'.$pfx.'_'.$safe.'.json', $recs);
        }
    }

    $ts = isset($old['_updatedAt']) ? (int)$old['_updatedAt'] : time()*1000;
    _writeJson($metaFile, ['_updatedAt'=>$ts,'_keyTs'=>[],'_version'=>'7.0']);
}
function _writeJson($path, $data) {
    $enc = json_encode($data, JSON_UNESCAPED_UNICODE|JSON_UNESCAPED_SLASHES);
    @file_put_contents($path, $enc, LOCK_EX);
    @chmod($path, 0666);
}
