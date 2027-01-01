<?php
/**
 * টিউটর অ্যাপ — সার্ভার সেটআপ ও ডায়াগনস্টিক
 * প্রথমবার আপলোডের পরে এই ফাইলটি ব্রাউজারে চালান।
 */
$dataDir  = __DIR__ . '/data';
$dataFile = $dataDir . '/meta.json';
$errors   = [];
$fixes    = [];

if (!is_dir($dataDir)) {
    if (mkdir($dataDir, 0777, true)) $fixes[] = '✅ data/ ডিরেক্টরি তৈরি হয়েছে।';
    else $errors[] = '❌ data/ তৈরি করা যায়নি — FTP দিয়ে ম্যানুয়ালি তৈরি করুন।';
}
if (is_dir($dataDir) && !is_writable($dataDir)) {
    if (chmod($dataDir, 0777)) $fixes[] = '✅ data/ permission 777 করা হয়েছে।';
    else $errors[] = '❌ data/ writable নয় — cPanel/FTP থেকে chmod 777 করুন।';
}
if (is_dir($dataDir) && !file_exists($dataFile)) {
    $init = json_encode(['_updatedAt'=>0,'_keyTs'=>[],'_version'=>'7.0'], JSON_PRETTY_PRINT);
    if (file_put_contents($dataFile, $init, LOCK_EX) !== false) { chmod($dataFile, 0666); $fixes[] = '✅ meta.json তৈরি হয়েছে।'; }
    else $errors[] = '❌ meta.json তৈরি করা যায়নি।';
}
if (file_exists($dataFile) && !is_writable($dataFile)) {
    if (chmod($dataFile, 0666)) $fixes[] = '✅ meta.json permission 666 করা হয়েছে।';
    else $errors[] = '❌ meta.json writable নয়।';
}
$testOk = false;
if (is_dir($dataDir) && is_writable($dataDir)) {
    $tf = $dataDir.'/.wtest';
    if (file_put_contents($tf,'t')!==false){ unlink($tf); $testOk=true; $fixes[]='✅ Write test সফল।'; }
    else $errors[]='❌ Write test ব্যর্থ।';
}
$base = (isset($_SERVER['HTTPS'])&&$_SERVER['HTTPS']==='on'?'https':'http').'://'.$_SERVER['HTTP_HOST'].rtrim(dirname($_SERVER['REQUEST_URI']),'/');
?><!DOCTYPE html>
<html lang="bn">
<head><meta charset="UTF-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<title>টিউটর সেটআপ</title>
<link href="https://fonts.googleapis.com/css2?family=Hind+Siliguri:wght@400;600;700&display=swap" rel="stylesheet">
<style>*{box-sizing:border-box;margin:0;padding:0}body{font-family:'Hind Siliguri',sans-serif;background:#0f0f13;color:#e8e8f0;padding:20px}.w{max-width:580px;margin:0 auto}.hd{background:linear-gradient(135deg,#6366f1,#a855f7);border-radius:16px;padding:24px;margin-bottom:18px;text-align:center}h1{font-size:20px;font-weight:700}.c{background:#1e1e28;border:1px solid #2e2e3e;border-radius:12px;padding:18px;margin-bottom:12px}h2{font-size:14px;font-weight:700;color:#818cf8;margin-bottom:10px}.r{padding:8px 0;border-bottom:1px solid #2e2e3e;font-size:14px}.r:last-child{border-bottom:none}.ok{color:#22c55e}.er{color:#ef4444}.mu{color:#9898b0;font-size:12px}code{background:#22222c;border-radius:4px;padding:2px 7px;font-family:monospace;font-size:12px;color:#a5b4fc}.btn{display:inline-block;padding:12px 28px;background:linear-gradient(135deg,#6366f1,#a855f7);color:#fff;border-radius:8px;font-size:14px;font-weight:700;text-decoration:none;margin-top:8px}.wb{background:rgba(245,158,11,.12);border:1px solid rgba(245,158,11,.3);border-radius:8px;padding:12px;font-size:13px;color:#fde68a;margin-top:10px}</style>
</head><body><div class="w">
<div class="hd"><h1>📚 টিউটর অ্যাপ — সেটআপ</h1><div style="font-size:13px;opacity:.85;margin-top:4px">সার্ভার কনফিগারেশন চেক ও ঠিক করার টুল</div></div>

<?php if($fixes): ?><div class="c"><h2>✅ স্বয়ংক্রিয় সংশোধন</h2><?php foreach($fixes as $f): ?><div class="r ok"><?=htmlspecialchars($f)?></div><?php endforeach; ?></div><?php endif; ?>

<?php if($errors): ?><div class="c"><h2>❌ সমস্যা পাওয়া গেছে</h2><?php foreach($errors as $e): ?><div class="r er"><?=htmlspecialchars($e)?></div><?php endforeach; ?><div class="wb">💡 cPanel File Manager বা FTP দিয়ে <code>data/</code> এর permission <strong>777</strong> এবং <code>data/meta.json</code> এর permission <strong>666</strong> করুন।</div></div><?php endif; ?>

<div class="c"><h2>📊 সার্ভার তথ্য</h2>
<div class="r">PHP: <strong><?=PHP_VERSION?></strong></div>
<div class="r">data/ ডিরেক্টরি: <strong class="<?=is_dir($dataDir)?'ok':'er'?>"><?=is_dir($dataDir)?'আছে ✅':'নেই ❌'?></strong></div>
<div class="r">data/ writable: <strong class="<?=(is_dir($dataDir)&&is_writable($dataDir))?'ok':'er'?>"><?=(is_dir($dataDir)&&is_writable($dataDir))?'হ্যাঁ ✅':'না ❌'?></strong></div>
<div class="r">meta.json: <strong class="<?=file_exists($dataFile)?'ok':'er'?>"><?=file_exists($dataFile)?'আছে ✅':'নেই ❌'?></strong></div>
<div class="r">Write test: <strong class="<?=$testOk?'ok':'er'?>"><?=$testOk?'সফল ✅':'ব্যর্থ ❌'?></strong></div>
<div class="r mu">Save API: <code><?=htmlspecialchars($base)?>/api/save.php</code></div>
<div class="r mu">Load API: <code><?=htmlspecialchars($base)?>/api/load.php</code></div>
</div>

<?php if($testOk&&!$errors): ?>
<div class="c" style="text-align:center;border-color:#22c55e">
<div style="font-size:36px;margin-bottom:10px">🎉</div>
<div style="font-size:17px;font-weight:700;color:#22c55e;margin-bottom:8px">সেটআপ সম্পন্ন!</div>
<div style="font-size:13px;color:#9898b0;margin-bottom:14px">যেকোনো ডিভাইস থেকে একই URL খুললে ডেটা সিঙ্ক হবে।</div>
<a href="index.html" class="btn">▶ অ্যাপ চালু করুন</a>
<div class="wb" style="text-align:left;margin-top:14px">⚠️ নিরাপত্তার জন্য এই <code>setup.php</code> ফাইলটি সার্ভার থেকে মুছে দিন।</div>
</div>
<?php else: ?>
<div class="c" style="text-align:center"><a href="setup.php" class="btn">🔄 আবার চেক করুন</a></div>
<?php endif; ?>
</div></body></html>
