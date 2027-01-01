<?php
/**
 * ক্ষুদ্র SMTP ক্লায়েন্ট — কোনো composer/এক্সটার্নাল লাইব্রেরি ছাড়াই।
 * শেয়ার্ড হোস্টিং-এ কাজ করার জন্য শুধুমাত্র PHP-এর fsockopen ব্যবহার করে।
 */
class SimpleSMTP {
    private $host, $port, $user, $pass, $secure; // secure: 'ssl' | 'tls' | ''
    private $sock;
    private $timeout = 15;

    public function __construct($host, $port, $user, $pass, $secure = 'tls') {
        $this->host = $host;
        $this->port = (int)$port;
        $this->user = $user;
        $this->pass = $pass;
        $this->secure = $secure;
    }

    private function _read() {
        $data = '';
        while (($line = fgets($this->sock, 515)) !== false) {
            $data .= $line;
            if (isset($line[3]) && $line[3] === ' ') break;
        }
        return $data;
    }

    private function _write($cmd) {
        fwrite($this->sock, $cmd . "\r\n");
    }

    private function _code($resp) { return (int) substr($resp, 0, 3); }

    public function send($from, $fromName, $to, $toName, $subject, $htmlBody, &$error = null) {
        $target = ($this->secure === 'ssl' ? 'ssl://' : '') . $this->host;
        $this->sock = @fsockopen($target, $this->port, $errno, $errstr, $this->timeout);
        if (!$this->sock) { $error = "কানেকশন ব্যর্থ: $errstr ($errno)"; return false; }
        stream_set_timeout($this->sock, $this->timeout);

        $resp = $this->_read();
        if ($this->_code($resp) != 220) { $error = 'সার্ভার প্রস্তুত নয়: ' . trim($resp); $this->_close(); return false; }

        $ehloHost = isset($_SERVER['HTTP_HOST']) ? $_SERVER['HTTP_HOST'] : 'localhost';
        $this->_write("EHLO $ehloHost");
        $resp = $this->_read();
        if ($this->_code($resp) != 250) { $error = 'EHLO ব্যর্থ: ' . trim($resp); $this->_close(); return false; }

        if ($this->secure === 'tls') {
            $this->_write("STARTTLS");
            $resp = $this->_read();
            if ($this->_code($resp) != 220) { $error = 'STARTTLS ব্যর্থ: ' . trim($resp); $this->_close(); return false; }
            $cryptoMethod = STREAM_CRYPTO_METHOD_TLS_CLIENT;
            if (defined('STREAM_CRYPTO_METHOD_TLSv1_2_CLIENT')) {
                $cryptoMethod = STREAM_CRYPTO_METHOD_TLSv1_2_CLIENT | STREAM_CRYPTO_METHOD_TLS_CLIENT;
            }
            if (!@stream_socket_enable_crypto($this->sock, true, $cryptoMethod)) {
                $error = 'TLS চালু করা যায়নি'; $this->_close(); return false;
            }
            $this->_write("EHLO $ehloHost");
            $resp = $this->_read();
            if ($this->_code($resp) != 250) { $error = 'EHLO(TLS) ব্যর্থ: ' . trim($resp); $this->_close(); return false; }
        }

        if ($this->user !== '') {
            $this->_write("AUTH LOGIN");
            $resp = $this->_read();
            if ($this->_code($resp) != 334) { $error = 'AUTH LOGIN ব্যর্থ: ' . trim($resp); $this->_close(); return false; }
            $this->_write(base64_encode($this->user));
            $resp = $this->_read();
            if ($this->_code($resp) != 334) { $error = 'ইউজারনেম গ্রহণযোগ্য নয়: ' . trim($resp); $this->_close(); return false; }
            $this->_write(base64_encode($this->pass));
            $resp = $this->_read();
            if ($this->_code($resp) != 235) { $error = 'লগইন ব্যর্থ (পাসওয়ার্ড/অ্যাপ পাসওয়ার্ড চেক করুন): ' . trim($resp); $this->_close(); return false; }
        }

        $this->_write("MAIL FROM:<$from>");
        $resp = $this->_read();
        if ($this->_code($resp) != 250) { $error = 'MAIL FROM ব্যর্থ: ' . trim($resp); $this->_close(); return false; }

        $this->_write("RCPT TO:<$to>");
        $resp = $this->_read();
        if ($this->_code($resp) != 250 && $this->_code($resp) != 251) { $error = 'RCPT TO ব্যর্থ: ' . trim($resp); $this->_close(); return false; }

        $this->_write("DATA");
        $resp = $this->_read();
        if ($this->_code($resp) != 354) { $error = 'DATA কমান্ড ব্যর্থ: ' . trim($resp); $this->_close(); return false; }

        $encSubject  = '=?UTF-8?B?' . base64_encode($subject) . '?=';
        $encFromName = $fromName ? '=?UTF-8?B?' . base64_encode($fromName) . '?=' : '';
        $encToName   = $toName ? '=?UTF-8?B?' . base64_encode($toName) . '?=' : '';

        $headers   = [];
        $headers[] = 'From: ' . ($encFromName ? "$encFromName <$from>" : $from);
        $headers[] = 'To: ' . ($encToName ? "$encToName <$to>" : $to);
        $headers[] = 'Subject: ' . $encSubject;
        $headers[] = 'MIME-Version: 1.0';
        $headers[] = 'Content-Type: text/html; charset=UTF-8';
        $headers[] = 'Content-Transfer-Encoding: 8bit';
        $headers[] = 'Date: ' . date('r');
        $headers[] = 'X-Mailer: Tutor App';

        // ডট-স্টাফিং (RFC 5321) — লাইনের শুরুতে একক ডট থাকলে ডাবল করতে হয়
        $body = preg_replace('/^\./m', '..', $htmlBody);

        $data = implode("\r\n", $headers) . "\r\n\r\n" . $body . "\r\n.";
        $this->_write($data);
        $resp = $this->_read();
        if ($this->_code($resp) != 250) { $error = 'মেইল পাঠানো ব্যর্থ: ' . trim($resp); $this->_close(); return false; }

        $this->_write("QUIT");
        $this->_close();
        return true;
    }

    private function _close() {
        if ($this->sock) { @fclose($this->sock); $this->sock = null; }
    }
}

/**
 * settings array থেকে SMTP মেইলার বানিয়ে মেইল পাঠায়।
 * $settings তে থাকতে হবে: smtpHost, smtpPort, smtpEncryption, smtpUser, smtpPass,
 *                          smtpFromEmail, smtpFromName, notifyToEmail
 */
function tutor_send_email($settings, $subject, $htmlBody, &$error = null) {
    $host = trim($settings['smtpHost'] ?? '');
    $port = (int)($settings['smtpPort'] ?? 587);
    $enc  = $settings['smtpEncryption'] ?? 'tls'; // ssl | tls | none
    $user = trim($settings['smtpUser'] ?? '');
    $pass = (string)($settings['smtpPass'] ?? '');
    $fromEmail = trim($settings['smtpFromEmail'] ?? $user);
    $fromName  = trim($settings['smtpFromName'] ?? 'টিউটর অ্যাপ');
    $toEmail   = trim($settings['notifyToEmail'] ?? '');

    if (!$host || !$toEmail || !$fromEmail) { $error = 'SMTP সেটিংস অসম্পূর্ণ (হোস্ট / প্রেরক ইমেইল / প্রাপক ইমেইল দরকার)'; return false; }
    if (!filter_var($toEmail, FILTER_VALIDATE_EMAIL)) { $error = 'প্রাপকের ইমেইল সঠিক নয়'; return false; }
    if (!filter_var($fromEmail, FILTER_VALIDATE_EMAIL)) { $error = 'প্রেরকের ইমেইল সঠিক নয়'; return false; }

    $smtp = new SimpleSMTP($host, $port, $user, $pass, $enc === 'none' ? '' : $enc);
    return $smtp->send($fromEmail, $fromName, $toEmail, '', $subject, $htmlBody, $error);
}
