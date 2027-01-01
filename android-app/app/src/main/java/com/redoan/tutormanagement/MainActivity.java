package com.redoan.tutormanagement;

import android.Manifest;
import android.app.Activity;
import android.app.DatePickerDialog;
import android.app.Dialog;
import android.app.TimePickerDialog;
import android.content.ActivityNotFoundException;
import android.content.ContentValues;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.provider.MediaStore;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.inputmethod.EditorInfo;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Tutor Management — fully native Android app (fully native).
 * Same design/colors/icon and same server data as the website
 * (https://retest.unaux.com/b/): app and website sync both ways
 * through api/load.php + api/save.php with per-key timestamps.
 */
public class MainActivity extends Activity {
    static final String[] MONTHS = {"জানুয়ারি","ফেব্রুয়ারি","মার্চ","এপ্রিল","মে","জুন",
            "জুলাই","আগস্ট","সেপ্টেম্বর","অক্টোবর","নভেম্বর","ডিসেম্বর"};
    static final String[] DAYS = {"রবিবার","সোমবার","মঙ্গলবার","বুধবার","বৃহস্পতিবার","শুক্রবার","শনিবার"};
    static final String[] DAYS_SHORT = {"রবি","সোম","মঙ্গল","বুধ","বৃহঃ","শুক্র","শনি"};
    static final int[] AVATAR_COLORS = {0xFF6366F1,0xFFA855F7,0xFFEC4899,0xFFF97316,
            0xFF14B8A6,0xFF3B82F6,0xFF22C55E,0xFFEF4444};
    static final String[] INCOME_CATS = {"টিউশনি","প্রাইভেট","কোচিং","বাসা থেকে পাঠিয়েছে","পার্টটাইম",
            "ফ্রিল্যান্সিং","ব্যবসা","বিনিয়োগ","ভাড়া","উপহার","অন্যান্য আয়"};
    static final String[] EXPENSE_CATS = {"খাবার","বাড়িভাড়া","যাতায়াত","পোশাক","চিকিৎসা","শিক্ষা",
            "বিদ্যুৎ/গ্যাস","ম্যাচের খরচ","ইন্টারনেট","বিনোদন","কেনাকাটা","সঞ্চয়","অন্যান্য ব্যয়"};
    static final String[][] NAV = {
            {"dashboard","ড্যাশবোর্ড","▦"}, {"students","স্টুডেন্ট","👨‍🎓"},
            {"attendance","হাজিরা","✅"}, {"payments","পেমেন্ট","💳"},
            {"exams","পরীক্ষা","📝"}, {"routine","রুটিন","📅"},
            {"reminders","রিমাইন্ডার","🔔"}, {"reports","রিপোর্ট","📊"},
            {"archive","আর্কাইভ","📦"}, {"settings","সেটিংস","⚙️"},
            {"notes","নোটস","🗒️"}, {"ledger","আয়-ব্যয়","💰"},
            {"contacts","নম্বর ডাইরেক্টরি","📇"},
    };
    static final String[] BOTTOM = {"dashboard","students","attendance","ledger","exams"};

    Store store;
    Sync sync;
    FrameLayout root;
    LinearLayout contentHost;
    ScrollView scroll;
    TextView titleView, syncDot, fab;
    LinearLayout bottomNav;
    String page = "dashboard";
    final List<String> backStack = new ArrayList<>();
    boolean loggedIn = false;
    boolean sessionOnly = false;
    long lastActivity = System.currentTimeMillis();
    final Handler ui = new Handler(Looper.getMainLooper());
    Dialog openSheet;

    String studentSearch = "", studentClass = "";
    String detailId = null, detailTab = "summary";
    int detailAttYear, detailAttMonth;
    String attMode = "quick", attDate;
    int attMonth, attYear;
    String payStudent = "", payMonthF = "", payYearF = "";
    String examMonthF = "", examYearF = "", examStudentF = "", examSubjectF = "";
    String routineStudentF = "";
    String reminderTab = "pending";
    int reportMonth, reportYear, reportFromMonth, reportFromYear, reportToMonth, reportToYear;
    int ledgerYear, ledgerMonth;
    String ledgerType = "all";
    int notesMonth, notesYear;
    String notesStudentF = "";
    String contactSearch = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        store = new Store(this);
        sync = new Sync(store);
        NotifScheduler.createChannels(this);
        NotifScheduler.reschedule(this);
        applySettingsTheme();

        Calendar now = Calendar.getInstance();
        attDate = todayStr();
        attMonth = detailAttMonth = reportMonth = ledgerMonth = notesMonth = now.get(Calendar.MONTH) + 1;
        attYear = detailAttYear = reportYear = ledgerYear = notesYear = now.get(Calendar.YEAR);
        reportFromMonth = reportToMonth = reportMonth;
        reportFromYear = reportToYear = reportYear;
        examMonthF = String.valueOf(reportMonth);
        examYearF = String.valueOf(reportYear);

        root = new FrameLayout(this);
        root.setBackgroundColor(Ui.BG);
        root.setOnApplyWindowInsetsListener((v, insets) -> {
            v.setPadding(insets.getSystemWindowInsetLeft(), insets.getSystemWindowInsetTop(),
                    insets.getSystemWindowInsetRight(), insets.getSystemWindowInsetBottom());
            return insets.consumeSystemWindowInsets();
        });
        setContentView(root);
        showSplash();

        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4102);
        }
        registerPredictiveBack();
        startPolling();
        startAutoLockWatcher();
    }

    void applySettingsTheme() {
        JSONObject s = store.obj(Store.SETTINGS);
        Ui.applyTheme("light".equals(s.optString("theme", "dark")));
        Window w = getWindow();
        w.setStatusBarColor(Ui.BG);
        w.setNavigationBarColor(Ui.BG);
        if (Build.VERSION.SDK_INT >= 23) {
            w.getDecorView().setSystemUiVisibility(Ui.light ? View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR : 0);
        }
        if (root != null) root.setBackgroundColor(Ui.BG);
    }

    // ================= splash + lock =================

    void showSplash() {
        root.removeAllViews();
        LinearLayout box = Ui.col(this);
        box.setGravity(Gravity.CENTER);
        box.setBackgroundColor(0xFF0F0F13);
        try {
            InputStream is = getAssets().open("icon-512.png");
            ImageView img = new ImageView(this);
            img.setImageBitmap(BitmapFactory.decodeStream(is));
            is.close();
            int size = Ui.dp(this, 132);
            LinearLayout.LayoutParams lp = Ui.lp(size, size);
            lp.bottomMargin = Ui.dp(this, 18);
            box.addView(img, lp);
        } catch (Exception ignored) {}
        TextView name = Ui.text(this, "টিউটর ম্যানেজমেন্ট", 24, Color.WHITE, true);
        name.setGravity(Gravity.CENTER);
        box.addView(name);
        TextView sub = Ui.text(this, "TUTOR MANAGEMENT", 12, Ui.ACCENT2, false);
        sub.setGravity(Gravity.CENTER);
        sub.setLetterSpacing(0.25f);
        box.addView(sub, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6, 0, 0));
        TextView loading = Ui.text(this, "সার্ভার থেকে ডেটা লোড হচ্ছে...", 12, 0xFF9898B0, false);
        loading.setGravity(Gravity.CENTER);
        box.addView(loading, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 22, 0, 0));
        root.addView(box, Ui.frameLp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));

        sync.load((ok, changed) -> {
            pushNotifSchedule();
            if (store.authRemembered()) {
                loggedIn = true;
                showApp();
            } else if (contentHost == null) {
                showLock();
            }
        });
        ui.postDelayed(() -> {
            if (!loggedIn && contentHost == null) showLock();
        }, 14000);
    }

    void showLock() {
        if (loggedIn) return;
        contentHost = null;
        root.removeAllViews();
        FrameLayout bg = new FrameLayout(this);
        bg.setBackgroundColor(0xFF0A0A12);
        addOrb(bg, 0xFF6366F1, 0.28f, 300, -80, -60);
        addOrb(bg, 0xFFA855F7, 0.22f, 260, 220, 520);
        addOrb(bg, 0xFFEC4899, 0.12f, 200, 120, 300);

        ScrollView sv = new ScrollView(this);
        LinearLayout center = Ui.col(this);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding(Ui.dp(this, 20), Ui.dp(this, 40), Ui.dp(this, 20), Ui.dp(this, 40));

        LinearLayout card = Ui.col(this);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setBackground(Ui.roundStroke(0xE61E1E2A, 0xFF4338CA, 24, this));
        card.setPadding(Ui.dp(this, 28), Ui.dp(this, 32), Ui.dp(this, 28), Ui.dp(this, 28));
        card.setElevation(Ui.dp(this, 8));

        TextView logo = Ui.text(this, "📚", 36, Color.WHITE, false);
        logo.setGravity(Gravity.CENTER);
        logo.setBackground(Ui.gradient(Ui.ACCENT, Ui.PINK, 24, this));
        card.addView(logo, Ui.lp(Ui.dp(this, 80), Ui.dp(this, 80)));

        TextView badge = Ui.text(this, "● TUTOR MANAGEMENT", 11, 0xFF9898B0, false);
        badge.setLetterSpacing(0.08f);
        badge.setBackground(Ui.roundStroke(Ui.alpha(Ui.ACCENT, 0.15f), Ui.alpha(Ui.ACCENT, 0.3f), 100, this));
        badge.setPadding(Ui.dp(this, 14), Ui.dp(this, 4), Ui.dp(this, 14), Ui.dp(this, 4));
        card.addView(badge, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 16, 0, 10));

        TextView title = Ui.text(this, "টিউটর ম্যানেজমেন্ট", 22, 0xFFE8E8F0, true);
        title.setGravity(Gravity.CENTER);
        card.addView(title);
        TextView sub = Ui.text(this, "আপনার অ্যাকাউন্টে প্রবেশ করুন", 13, 0xFF9898B0, false);
        sub.setGravity(Gravity.CENTER);
        card.addView(sub, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 18));
        TextView divider = Ui.text(this, "— 🔐 সুরক্ষিত লগইন —", 11, 0xFF606078, false);
        divider.setGravity(Gravity.CENTER);
        card.addView(divider, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));

        TextView pwLabel = Ui.text(this, "পাসওয়ার্ড", 13, 0xFF9898B0, false);
        card.addView(pwLabel, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));

        LinearLayout pwRow = Ui.row(this);
        pwRow.setBackground(Ui.roundStroke(0xFF0F0F13, 0xFF2E2E3E, 12, this));
        pwRow.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        EditText pw = new EditText(this);
        pw.setHint("পাসওয়ার্ড লিখুন");
        pw.setHintTextColor(0xFF606078);
        pw.setTextColor(0xFFE8E8F0);
        pw.setTextSize(16);
        pw.setBackgroundColor(Color.TRANSPARENT);
        pw.setSingleLine(true);
        pw.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pw.setImeOptions(EditorInfo.IME_ACTION_DONE);
        pw.setAutofillHints("password");
        pwRow.addView(pw, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView eye = Ui.text(this, "👁️", 18, 0xFF9898B0, false);
        eye.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        eye.setClickable(true);
        final boolean[] showing = {false};
        eye.setOnClickListener(v -> {
            showing[0] = !showing[0];
            pw.setInputType(InputType.TYPE_CLASS_TEXT | (showing[0]
                    ? InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
                    : InputType.TYPE_TEXT_VARIATION_PASSWORD));
            eye.setText(showing[0] ? "🙈" : "👁️");
            pw.setSelection(pw.getText().length());
        });
        pwRow.addView(eye);
        card.addView(pwRow, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        CheckBox remember = new CheckBox(this);
        remember.setText("এই ডিভাইস মনে রাখুন");
        remember.setTextColor(0xFF9898B0);
        remember.setTextSize(13);
        remember.setChecked(true);
        card.addView(remember, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 10, 0, 14));

        TextView err = Ui.text(this, "", 13, Ui.RED, false);
        err.setGravity(Gravity.CENTER);
        err.setBackground(Ui.roundStroke(Ui.alpha(Ui.RED, 0.1f), Ui.alpha(Ui.RED, 0.25f), 10, this));
        err.setPadding(Ui.dp(this, 14), Ui.dp(this, 10), Ui.dp(this, 14), Ui.dp(this, 10));
        err.setVisibility(View.GONE);
        card.addView(err, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));

        TextView btn = Ui.text(this, "প্রবেশ করুন →", 16, Color.WHITE, true);
        btn.setGravity(Gravity.CENTER);
        btn.setBackground(Ui.gradient(Ui.ACCENT, Ui.PURPLE, 12, this));
        btn.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
        btn.setClickable(true);
        card.addView(btn, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        TextView footer = Ui.text(this, "🔒 আপনার ডেটা সম্পূর্ণ সুরক্ষিত", 11, 0xFF606078, false);
        footer.setGravity(Gravity.CENTER);
        card.addView(footer, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 20, 0, 0));

        center.addView(card, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        sv.addView(center);
        bg.addView(sv, Ui.frameLp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));
        root.addView(bg, Ui.frameLp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.CENTER));

        card.setAlpha(0f);
        card.setTranslationY(Ui.dp(this, 32));
        card.animate().alpha(1f).translationY(0).setDuration(450).start();

        Runnable doLogin = () -> {
            String entered = pw.getText().toString().trim();
            if (entered.isEmpty()) {
                err.setText("⚠️ পাসওয়ার্ড লিখুন।");
                err.setVisibility(View.VISIBLE);
                return;
            }
            btn.setText("যাচাই করা হচ্ছে...");
            btn.setEnabled(false);
            Runnable verify = () -> {
                if (entered.equals(store.password())) {
                    btn.setText("✓ সফল!");
                    err.setVisibility(View.GONE);
                    loggedIn = true;
                    sessionOnly = !remember.isChecked();
                    if (remember.isChecked()) store.saveAuth(true);
                    lastActivity = System.currentTimeMillis();
                    ui.postDelayed(() -> {
                        toast("স্বাগতম! 🎉");
                        showApp();
                    }, 300);
                } else {
                    btn.setText("প্রবেশ করুন →");
                    btn.setEnabled(true);
                    err.setText(store.loadedFromServer || store.has(Store.PASSWORD)
                            ? "❌ পাসওয়ার্ড সঠিক নয়। আবার চেষ্টা করুন।"
                            : "❌ সার্ভার থেকে ডেটা আসেনি। ইন্টারনেট চেক করে আবার চেষ্টা করুন।");
                    err.setVisibility(View.VISIBLE);
                    shake(card);
                    pw.setText("");
                    pw.requestFocus();
                }
            };
            if (!store.loadedFromServer && !store.has(Store.PASSWORD)) {
                sync.load((ok, changed) -> ui.postDelayed(verify, 150));
            } else {
                ui.postDelayed(verify, 350);
            }
        };
        btn.setOnClickListener(v -> doLogin.run());
        pw.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE
                    || (event != null && event.getKeyCode() == KeyEvent.KEYCODE_ENTER)) {
                doLogin.run();
                return true;
            }
            return false;
        });
        pw.requestFocus();
    }

    void addOrb(FrameLayout bg, int color, float alpha, int sizeDp, int xDp, int yDp) {
        View orb = new View(this);
        orb.setBackground(Ui.round(Ui.alpha(color, alpha), sizeDp / 2f, this));
        FrameLayout.LayoutParams p = Ui.frameLp(Ui.dp(this, sizeDp), Ui.dp(this, sizeDp),
                Gravity.TOP | Gravity.START);
        p.leftMargin = Ui.dp(this, xDp);
        p.topMargin = Ui.dp(this, yDp);
        bg.addView(orb, p);
    }

    void shake(View v) {
        v.animate().translationX(-Ui.dp(this, 8)).setDuration(60)
                .withEndAction(() -> v.animate().translationX(Ui.dp(this, 8)).setDuration(80)
                        .withEndAction(() -> v.animate().translationX(-Ui.dp(this, 5)).setDuration(80)
                                .withEndAction(() -> v.animate().translationX(0).setDuration(80).start())
                                .start()).start()).start();
    }

    void logout() {
        Ui.confirm(this, "লগ আউট করবেন?", () -> {
            loggedIn = false;
            sessionOnly = false;
            store.clearAuth();
            backStack.clear();
            detailId = null;
            showLock();
        });
    }

    // ================= app shell =================

    void showApp() {
        applySettingsTheme();
        root.removeAllViews();
        LinearLayout shell = Ui.col(this);
        shell.setBackgroundColor(Ui.BG);

        LinearLayout top = Ui.row(this);
        top.setBackgroundColor(Ui.CARD);
        top.setPadding(Ui.dp(this, 16), 0, Ui.dp(this, 16), 0);
        titleView = Ui.text(this, navLabel(page), 17, Ui.TEXT, true);
        top.addView(titleView, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        syncDot = Ui.text(this, "●", 11, syncColor(), false);
        syncDot.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        syncDot.setClickable(true);
        syncDot.setOnClickListener(v -> {
            toast("সিঙ্ক হচ্ছে...");
            sync.poll((ok, changed) -> {
                updateSyncDot();
                if (changed) render();
                toast(ok ? "সিঙ্ক সম্পন্ন ✅" : "সিঙ্ক করা যায়নি — ইন্টারনেট চেক করুন");
            });
        });
        top.addView(syncDot);
        TextView logoutBtn = Ui.iconButton(this, "⎋");
        logoutBtn.setOnClickListener(v -> logout());
        top.addView(logoutBtn);
        shell.addView(top, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 56)));
        shell.addView(Ui.divider(this));

        FrameLayout frame = new FrameLayout(this);
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        contentHost = Ui.col(this);
        contentHost.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 96));
        scroll.addView(contentHost, new ScrollView.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        frame.addView(scroll, Ui.frameLp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP));

        fab = Ui.text(this, "+", 26, Color.WHITE, false);
        fab.setGravity(Gravity.CENTER);
        fab.setBackground(Ui.gradient(Ui.ACCENT, Ui.PURPLE, 100, this));
        fab.setElevation(Ui.dp(this, 6));
        fab.setClickable(true);
        Ui.ripple(fab, 100);
        FrameLayout.LayoutParams fabLp = Ui.frameLp(Ui.dp(this, 52), Ui.dp(this, 52),
                Gravity.BOTTOM | Gravity.END);
        fabLp.rightMargin = Ui.dp(this, 16);
        fabLp.bottomMargin = Ui.dp(this, 16);
        frame.addView(fab, fabLp);
        fab.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            fabAction();
        });

        shell.addView(frame, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));
        shell.addView(Ui.divider(this));
        bottomNav = Ui.row(this);
        bottomNav.setBackgroundColor(Ui.CARD);
        shell.addView(bottomNav, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 64)));

        root.addView(shell, Ui.frameLp(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT, Gravity.TOP));
        buildBottomNav();
        render();
        pushNotifSchedule();
    }

    int syncColor() {
        switch (store.syncState) {
            case "ok": return Ui.GREEN;
            case "error": return Ui.RED;
            case "offline": return Ui.TEXT3;
            default: return Ui.YELLOW;
        }
    }

    void updateSyncDot() {
        if (syncDot == null) return;
        syncDot.setTextColor(syncColor());
        boolean busy = !"ok".equals(store.syncState) && !"error".equals(store.syncState)
                && !"offline".equals(store.syncState);
        syncDot.animate().cancel();
        if (busy) {
            syncDot.setAlpha(1f);
            syncDot.animate().alpha(0.25f).setDuration(500)
                    .withEndAction(() -> {
                        if (syncDot != null) syncDot.animate().alpha(1f)
                                .setDuration(500).start();
                    }).start();
            syncDot.setContentDescription("সিঙ্ক হচ্ছে");
        } else {
            syncDot.setAlpha(1f);
            syncDot.setContentDescription("ok".equals(store.syncState)
                    ? "সিঙ্ক সম্পন্ন" : "সিঙ্ক করুন");
        }
    }

    String navLabel(String id) {
        for (String[] n : NAV) if (n[0].equals(id)) return n[1];
        return "";
    }

    String navIcon(String id) {
        for (String[] n : NAV) if (n[0].equals(id)) return n[2];
        return "";
    }

    void buildBottomNav() {
        if (bottomNav == null) return;
        bottomNav.removeAllViews();
        for (String id : BOTTOM) bottomNav.addView(navItem(id));
        LinearLayout more = Ui.col(this);
        more.setGravity(Gravity.CENTER);
        boolean moreActive = !java.util.Arrays.asList(BOTTOM).contains(page);
        View bar = new View(this);
        bar.setBackgroundColor(moreActive ? Ui.ACCENT : Color.TRANSPARENT);
        more.addView(bar, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 2)));
        TextView ic = Ui.text(this, "⋮", 18, moreActive ? Ui.ACCENT : Ui.TEXT2, true);
        ic.setGravity(Gravity.CENTER);
        more.addView(ic, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 0));
        TextView lb = Ui.text(this, "আরো", 9, moreActive ? Ui.ACCENT : Ui.TEXT2, false);
        lb.setGravity(Gravity.CENTER);
        more.addView(lb);
        more.setClickable(true);
        Ui.ripple(more, 0);
        more.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            showMoreDrawer();
        });
        bottomNav.addView(more, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1));
    }

    View navItem(String id) {
        boolean active = id.equals(page);
        LinearLayout item = Ui.col(this);
        item.setGravity(Gravity.CENTER);
        View bar = new View(this);
        bar.setBackgroundColor(active ? Ui.ACCENT : Color.TRANSPARENT);
        item.addView(bar, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 2)));
        TextView ic = Ui.text(this, navIcon(id), 17, active ? Ui.ACCENT : Ui.TEXT2, false);
        ic.setGravity(Gravity.CENTER);
        item.addView(ic, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 0));
        TextView lb = Ui.text(this, navLabel(id), 9, active ? Ui.ACCENT : Ui.TEXT2, false);
        lb.setGravity(Gravity.CENTER);
        item.addView(lb);
        item.setClickable(true);
        Ui.ripple(item, 0);
        item.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            navigate(id, true);
        });
        item.setLayoutParams(new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.MATCH_PARENT, 1));
        return item;
    }

    void showMoreDrawer() {
        openSheet = Ui.sheet(this, "আরো বিকল্প", (body, dialog) -> {
            String[] extra = {"payments","routine","reminders","reports",
                    "archive","settings","notes","contacts"};
            for (int i = 0; i < extra.length; i += 2) {
                LinearLayout r = Ui.row(this);
                for (int j = i; j < Math.min(i + 2, extra.length); j++) {
                    final String id = extra[j];
                    LinearLayout tile = Ui.col(this);
                    tile.setGravity(Gravity.CENTER);
                    tile.setBackground(Ui.round(Ui.BG2, 12, this));
                    tile.setPadding(Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12));
                    TextView ic = Ui.text(this, navIcon(id), 20, Ui.TEXT, false);
                    ic.setGravity(Gravity.CENTER);
                    ic.setBackground(Ui.round(Ui.CARD, 10, this));
                    tile.addView(ic, Ui.lp(Ui.dp(this, 40), Ui.dp(this, 40)));
                    TextView lb = Ui.text(this, navLabel(id), 11, Ui.TEXT, true);
                    lb.setGravity(Gravity.CENTER);
                    tile.addView(lb, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6, 0, 0));
                    tile.setClickable(true);
                    Ui.ripple(tile, 12);
                    tile.setOnClickListener(v -> {
                        dialog.dismiss();
                        navigate(id, true);
                    });
                    LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 1);
                    p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
                    r.addView(tile, p);
                }
                body.addView(r);
            }
            TextView lo = Ui.text(this, "⎋  লগ আউট", 14, Ui.RED, true);
            lo.setGravity(Gravity.CENTER);
            lo.setBackground(Ui.roundStroke(Ui.alpha(Ui.RED, 0.08f), Ui.alpha(Ui.RED, 0.2f), 14, this));
            lo.setPadding(0, Ui.dp(this, 14), 0, Ui.dp(this, 14));
            lo.setClickable(true);
            lo.setOnClickListener(v -> { dialog.dismiss(); logout(); });
            body.addView(lo, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 14, 0, 0));
        });
    }

    void navigate(String id, boolean pushBack) {
        if (pushBack && !id.equals(page)) {
            if (backStack.isEmpty() || !backStack.get(backStack.size() - 1).equals(page)) {
                backStack.add(page);
                if (backStack.size() > 30) backStack.remove(0);
            }
        }
        page = id;
        detailId = null;
        if (scroll != null) scroll.scrollTo(0, 0);
        render();
    }

    boolean fabVisible() {
        switch (page) {
            case "students": case "payments": case "exams": case "routine":
            case "reminders": case "notes": case "ledger": case "contacts":
                return detailId == null;
            default: return false;
        }
    }

    void fabAction() {
        switch (page) {
            case "students": studentForm(null); break;
            case "payments": paymentForm("", null); break;
            case "exams": examForm("", null); break;
            case "routine": routineForm(null, -1); break;
            case "reminders": reminderForm(null); break;
            case "notes": noteForm(null, ""); break;
            case "ledger": ledgerForm(null, "income"); break;
            case "contacts": contactForm(null, ""); break;
        }
    }

    void render() {
        if (contentHost == null) return;
        lastActivity = System.currentTimeMillis();
        titleView.setText(navLabel(page));
        updateSyncDot();
        buildBottomNav();
        fab.setVisibility(fabVisible() ? View.VISIBLE : View.GONE);
        contentHost.removeAllViews();
        contentHost.setAlpha(0f);
        contentHost.setTranslationY(Ui.dp(this, 6));
        switch (page) {
            case "students": renderStudents(); break;
            case "attendance": renderAttendance(); break;
            case "payments": renderPayments(); break;
            case "exams": renderExams(); break;
            case "routine": renderRoutine(); break;
            case "reminders": renderReminders(); break;
            case "reports": renderReports(); break;
            case "archive": renderArchive(); break;
            case "settings": renderSettings(); break;
            case "notes": renderNotes(); break;
            case "ledger": renderLedger(); break;
            case "contacts": renderContacts(); break;
            default: renderDashboard();
        }
        contentHost.animate().alpha(1f).translationY(0).setDuration(200).start();
    }

    void afterChange() {
        updateSyncDot();
        sync.scheduleSave((ok, changed) -> updateSyncDot());
        pushNotifSchedule();
    }

    void toast(String msg) { Toast.makeText(this, msg, Toast.LENGTH_SHORT).show(); }

    // ================= back stack =================

    @Override
    public void onBackPressed() { handleBack(); }

    void registerPredictiveBack() {
        if (Build.VERSION.SDK_INT >= 33) {
            getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                    android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::handleBack);
        }
    }

    void handleBack() {
        if (openSheet != null && openSheet.isShowing()) {
            openSheet.dismiss();
            openSheet = null;
            return;
        }
        if (!loggedIn) { confirmExit(); return; }
        if (detailId != null) {
            detailId = null;
            render();
            return;
        }
        while (!backStack.isEmpty()) {
            String prev = backStack.remove(backStack.size() - 1);
            if (!prev.equals(page)) {
                page = prev;
                render();
                return;
            }
        }
        if (!"dashboard".equals(page)) {
            page = "dashboard";
            render();
            return;
        }
        confirmExit();
    }

    void confirmExit() {
        Ui.confirm(this, "অ্যাপ থেকে বের হবেন?", this::finish);
    }

    // ================= polling / auto-lock =================

    final Runnable pollRunnable = new Runnable() {
        @Override public void run() {
            if (loggedIn) {
                sync.poll((ok, changed) -> {
                    updateSyncDot();
                    if (changed && contentHost != null) render();
                    pushNotifSchedule();
                });
            }
            ui.postDelayed(this, 30000);
        }
    };

    void startPolling() { ui.postDelayed(pollRunnable, 30000); }

    final Runnable autoLockRunnable = new Runnable() {
        @Override public void run() {
            if (loggedIn && sessionOnly) {
                JSONObject s = store.obj(Store.SETTINGS);
                boolean autoLock = !s.has("autoLock") || s.optBoolean("autoLock", true);
                int mins = s.optInt("autoLockMinutes", 10);
                if (autoLock && System.currentTimeMillis() - lastActivity > mins * 60000L) {
                    toast("নিষ্ক্রিয়তার কারণে লক করা হয়েছে");
                    loggedIn = false;
                    sessionOnly = false;
                    store.clearAuth();
                    showLock();
                }
            }
            ui.postDelayed(this, 60000);
        }
    };

    void startAutoLockWatcher() { ui.postDelayed(autoLockRunnable, 60000); }

    @Override
    protected void onResume() {
        super.onResume();
        lastActivity = System.currentTimeMillis();
        if (loggedIn) {
            sync.poll((ok, changed) -> {
                updateSyncDot();
                if (changed && contentHost != null) render();
            });
        }
    }

    @Override
    public void onUserInteraction() {
        super.onUserInteraction();
        lastActivity = System.currentTimeMillis();
    }

    // ================= data helpers =================

    List<JSONObject> students() { return Store.list(store.arr(Store.STUDENTS)); }
    List<JSONObject> activeStudents() {
        List<JSONObject> out = new ArrayList<>();
        for (JSONObject s : students()) if ("active".equals(s.optString("status"))) out.add(s);
        return out;
    }
    List<JSONObject> archivedStudents() {
        List<JSONObject> out = new ArrayList<>();
        for (JSONObject s : students()) if ("archived".equals(s.optString("status"))) out.add(s);
        return out;
    }
    JSONObject studentById(String id) {
        if (id == null || id.isEmpty()) return null;
        return Store.findById(store.arr(Store.STUDENTS), id);
    }
    String studentName(String id) {
        JSONObject s = studentById(id);
        return s == null ? "" : s.optString("name");
    }
    List<JSONObject> attendanceAll() { return Store.list(store.arr(Store.ATTENDANCE)); }
    List<JSONObject> paymentsAll() { return Store.list(store.arr(Store.PAYMENTS)); }
    List<JSONObject> examsAll() { return Store.list(store.arr(Store.EXAMS)); }
    List<JSONObject> routineAll() { return Store.list(store.arr(Store.ROUTINE)); }
    List<JSONObject> remindersAll() { return Store.list(store.arr(Store.REMINDERS)); }
    List<JSONObject> ledgerAll() { return Store.list(store.arr(Store.LEDGER)); }
    List<JSONObject> notesAll() { return Store.list(store.arr(Store.NOTES)); }
    List<JSONObject> contactsAll() { return Store.list(store.arr(Store.CONTACTS)); }

    void saveList(String key, List<JSONObject> items) {
        store.set(key, Store.toArray(items));
        afterChange();
    }

    void logActivity(String msg) {
        List<JSONObject> logs = Store.list(store.arr(Store.ACTIVITY));
        JSONObject o = new JSONObject();
        try {
            o.put("id", "ACT" + System.currentTimeMillis());
            o.put("message", msg);
            o.put("time", System.currentTimeMillis());
        } catch (Exception ignored) {}
        logs.add(0, o);
        while (logs.size() > 20) logs.remove(logs.size() - 1);
        store.set(Store.ACTIVITY, Store.toArray(logs));
    }

    String newId(String prefix) { return prefix + System.currentTimeMillis(); }

    static String todayStr() {
        Calendar c = Calendar.getInstance();
        return String.format(Locale.US, "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    static String fmtDate(String dateStr) {
        if (dateStr == null || dateStr.length() < 10) return dateStr == null ? "" : dateStr;
        try {
            int y = Integer.parseInt(dateStr.substring(0, 4));
            int m = Integer.parseInt(dateStr.substring(5, 7));
            int d = Integer.parseInt(dateStr.substring(8, 10));
            return d + " " + MONTHS[m - 1] + " " + y;
        } catch (Exception e) { return dateStr; }
    }

    static String fmtDateTime(long ts) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(ts);
        return c.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[c.get(Calendar.MONTH)]
                + ", " + bnDigits(String.format(Locale.US, "%02d:%02d",
                c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE)));
    }

    static String bnDigits(String s) {
        String[] bn = {"০","১","২","৩","৪","৫","৬","৭","৮","৯"};
        StringBuilder out = new StringBuilder();
        for (char ch : s.toCharArray()) {
            if (ch >= '0' && ch <= '9') out.append(bn[ch - '0']);
            else out.append(ch);
        }
        return out.toString();
    }

    static String money(double v) {
        NumberFormat nf = NumberFormat.getNumberInstance(Locale.US);
        nf.setMaximumFractionDigits(v == Math.floor(v) ? 0 : 2);
        return "৳" + nf.format(v);
    }

    static String num(double v) {
        if (v == Math.floor(v)) return String.valueOf((long) v);
        return String.valueOf(v);
    }

    static int avatarColor(String name) {
        int h = 0;
        String n = name == null ? "" : name;
        for (int i = 0; i < n.length(); i++) h = n.charAt(i) + ((h << 5) - h);
        return AVATAR_COLORS[Math.abs(h) % AVATAR_COLORS.length];
    }

    static String normalizePhone(String p) {
        if (p == null) return "";
        StringBuilder out = new StringBuilder();
        for (char ch : p.toCharArray()) {
            if (ch >= '০' && ch <= '৯') out.append((char) ('0' + (ch - '০')));
            else if (Character.isDigit(ch)) out.append(ch);
        }
        return out.toString();
    }

    JSONObject attSummary(String studentId, int year, int month) {
        String prefix = String.format(Locale.US, "%04d-%02d", year, month);
        int present = 0, absent = 0, off = 0;
        for (JSONObject a : attendanceAll()) {
            if (!studentId.equals(a.optString("studentId"))) continue;
            if (!a.optString("date").startsWith(prefix)) continue;
            switch (a.optString("status")) {
                case "present": present++; break;
                case "absent": absent++; break;
                case "off": off++; break;
            }
        }
        JSONObject s = studentById(studentId);
        int scheduled = s == null ? 0 : s.optInt("scheduledDaysPerMonth", 0);
        int total = present + absent;
        JSONObject o = new JSONObject();
        try {
            o.put("present", present); o.put("absent", absent); o.put("off", off);
            o.put("total", total); o.put("scheduled", scheduled);
            o.put("percentage", total > 0 ? Math.round(present * 100f / total) : 0);
            o.put("diff", present - scheduled);
        } catch (Exception ignored) {}
        return o;
    }

    static String grade(int pct) {
        if (pct >= 80) return "A+";
        if (pct >= 70) return "A";
        if (pct >= 60) return "A-";
        if (pct >= 50) return "B";
        if (pct >= 40) return "C";
        if (pct >= 33) return "D";
        return "F";
    }

    static int scoreColor(int pct) {
        if (pct >= 80) return Ui.GREEN;
        if (pct >= 60) return Ui.BLUE;
        if (pct >= 33) return Ui.YELLOW;
        return Ui.RED;
    }

    LinearLayout pageHeader(String title, View... actions) {
        LinearLayout h = Ui.row(this);
        TextView t = Ui.sectionTitle(this, title);
        h.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        for (View a : actions) {
            h.addView(a, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 6, 0, 0, 0));
        }
        contentHost.addView(h, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));
        return h;
    }

    void addCard(View v) {
        contentHost.addView(v, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));
    }

    TextView avatar(String name, int sizeDp, float textSize) {
        TextView a = Ui.text(this, name == null || name.isEmpty() ? "?"
                : String.valueOf(Character.toUpperCase(name.charAt(0))), textSize, Color.WHITE, true);
        a.setGravity(Gravity.CENTER);
        a.setBackground(Ui.round(avatarColor(name), 12, this));
        a.setLayoutParams(Ui.lp(Ui.dp(this, sizeDp), Ui.dp(this, sizeDp)));
        return a;
    }

    interface OnDate { void picked(String yyyyMmDd); }
    interface OnTime { void picked(String hhMm); }

    TextView dateField(String value, OnDate cb) {
        final String[] cur = {value == null || value.isEmpty() ? todayStr() : value};
        TextView t = Ui.picker(this, fmtDate(cur[0]));
        t.setOnClickListener(v -> {
            int y = Integer.parseInt(cur[0].substring(0, 4));
            int m = Integer.parseInt(cur[0].substring(5, 7)) - 1;
            int d = Integer.parseInt(cur[0].substring(8, 10));
            new DatePickerDialog(this, (view, yy, mm, dd) -> {
                cur[0] = String.format(Locale.US, "%04d-%02d-%02d", yy, mm + 1, dd);
                t.setText(fmtDate(cur[0]) + "  ▾");
                cb.picked(cur[0]);
            }, y, m, d).show();
        });
        return t;
    }

    TextView timeField(String value, OnTime cb) {
        final String[] cur = {value == null ? "" : value};
        TextView t = Ui.picker(this, cur[0].isEmpty() ? "সময় বাছুন" : cur[0]);
        t.setOnClickListener(v -> {
            int h = 7, min = 0;
            if (cur[0].contains(":")) {
                try {
                    h = Integer.parseInt(cur[0].split(":")[0]);
                    min = Integer.parseInt(cur[0].split(":")[1]);
                } catch (Exception ignored) {}
            }
            new TimePickerDialog(this, (view, hh, mm) -> {
                cur[0] = String.format(Locale.US, "%02d:%02d", hh, mm);
                t.setText(cur[0] + "  ▾");
                cb.picked(cur[0]);
            }, h, min, false).show();
        });
        return t;
    }

    String[] studentPicker(LinearLayout body, String labelText, String selectedId, boolean includeNone) {
        return studentPicker(body, labelText, selectedId, includeNone, false);
    }

    String[] studentPicker(LinearLayout body, String labelText, String selectedId,
                           boolean includeNone, boolean includeArchived) {
        List<JSONObject> act = includeArchived ? students() : activeStudents();
        List<String> names = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        if (includeNone) { names.add("কোনো স্টুডেন্ট নয়"); ids.add(""); }
        for (JSONObject s : act) {
            String nm = s.optString("name");
            if (includeArchived && "archived".equals(s.optString("status"))) nm += " (আর্কাইভ)";
            names.add(nm);
            ids.add(s.optString("id"));
        }
        final String[] sel = {selectedId == null ? (ids.isEmpty() ? "" : ids.get(0)) : selectedId};
        String curName = "বাছুন";
        for (int i = 0; i < ids.size(); i++) if (ids.get(i).equals(sel[0])) curName = names.get(i);
        TextView field = Ui.picker(this, curName);
        field.setOnClickListener(v -> Ui.pick(this, labelText,
                names.toArray(new String[0]), Math.max(0, ids.indexOf(sel[0])), idx -> {
                    sel[0] = ids.get(idx);
                    field.setText(names.get(idx) + "  ▾");
                }));
        body.addView(Ui.field(this, labelText, field));
        return sel;
    }

    void sheetFooter(LinearLayout body, Dialog dialog, String saveLabel, Runnable onSave) {
        LinearLayout r = Ui.row(this);
        r.setGravity(Gravity.END);
        TextView cancel = Ui.button(this, "বাতিল", "ghost");
        cancel.setOnClickListener(v -> dialog.dismiss());
        TextView save = Ui.button(this, saveLabel, "accent");
        save.setOnClickListener(v -> onSave.run());
        r.addView(cancel, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 10, 0));
        r.addView(save);
        body.addView(r, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8, 0, 0));
    }

    LinearLayout.LayoutParams statLp(int leftDp) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        p.leftMargin = Ui.dp(this, leftDp);
        return p;
    }

    static int parseColor(String hex, int fallback) {
        try { return Color.parseColor(hex); } catch (Exception e) { return fallback; }
    }

    static int priorityColor(String p) {
        if ("high".equals(p)) return Ui.RED;
        if ("low".equals(p)) return Ui.BLUE;
        return Ui.YELLOW;
    }

    void updateReminderStatus(String id, String status) {
        List<JSONObject> all = remindersAll();
        for (JSONObject r : all) {
            if (id.equals(r.optString("id"))) {
                try { r.put("status", status); } catch (Exception ignored) {}
            }
        }
        saveList(Store.REMINDERS, all);
    }

    // ================= dashboard =================

    void renderDashboard() {
        Calendar now = Calendar.getInstance();
        int year = now.get(Calendar.YEAR), month = now.get(Calendar.MONTH) + 1;
        List<JSONObject> act = activeStudents();
        String today = todayStr();
        int todayPresent = 0, monthClasses = 0;
        String prefix = String.format(Locale.US, "%04d-%02d", year, month);
        for (JSONObject a : attendanceAll()) {
            if (today.equals(a.optString("date")) && "present".equals(a.optString("status"))) todayPresent++;
            if (a.optString("date").startsWith(prefix) && "present".equals(a.optString("status"))) monthClasses++;
        }
        String dayName = DAYS[now.get(Calendar.DAY_OF_WEEK) - 1];
        String dateDisplay = now.get(Calendar.DAY_OF_MONTH) + " " + MONTHS[month - 1] + " " + year + ", " + dayName;

        LinearLayout greet = Ui.col(this);
        greet.setBackground(Ui.gradient(Ui.ACCENT, Ui.PURPLE, 14, this));
        greet.setPadding(Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16), Ui.dp(this, 16));
        greet.addView(Ui.text(this, dateDisplay, 12, 0xD9FFFFFF, false));
        greet.addView(Ui.text(this, "আসসালামু আলাইকুম 👋", 20, Color.WHITE, true),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 2));
        greet.addView(Ui.text(this, "আজকের ড্যাশবোর্ড", 13, 0xD9FFFFFF, false));
        addCard(greet);

        LinearLayout stats = Ui.row(this);
        stats.addView(statCard("👨‍🎓", String.valueOf(act.size()), "মোট স্টুডেন্ট",
                Ui.ACCENT, Ui.PURPLE, () -> navigate("students", true)), statLp(0));
        stats.addView(statCard("✅", String.valueOf(todayPresent), "আজ উপস্থিত",
                Ui.GREEN, Ui.TEAL, () -> navigate("attendance", true)), statLp(6));
        contentHost.addView(stats, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        LinearLayout stats2 = Ui.row(this);
        stats2.addView(statCard("📅", String.valueOf(monthClasses), "এই মাসের ক্লাস",
                Ui.ORANGE, Ui.YELLOW, () -> navigate("attendance", true)), statLp(0));
        stats2.addView(new View(this), statLp(6));
        contentHost.addView(stats2, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));

        int todayDay = now.get(Calendar.DAY_OF_WEEK) - 1;
        List<JSONObject> slots = new ArrayList<>();
        for (JSONObject r : routineAll()) {
            if (r.optInt("day", -1) != todayDay) continue;
            JSONObject st = studentById(r.optString("studentId"));
            if (st != null && "archived".equals(st.optString("status"))) continue;
            slots.add(r);
        }
        Collections.sort(slots, (a, b) -> a.optString("startTime").compareTo(b.optString("startTime")));
        LinearLayout routineCard = Ui.card(this);
        LinearLayout rh = Ui.row(this);
        rh.addView(Ui.sectionTitle(this, "📅 আজকের রুটিন — " + dayName),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView all = Ui.smallButton(this, "সব দেখুন", "ghost");
        all.setOnClickListener(v -> navigate("routine", true));
        rh.addView(all);
        routineCard.addView(rh, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        if (slots.isEmpty()) {
            routineCard.addView(Ui.text(this, "আজ কোনো ক্লাস নির্ধারিত নেই", 12, Ui.TEXT2, false));
        } else {
            for (JSONObject slot : slots) {
                int color = parseColor(slot.optString("color"), Ui.ACCENT);
                LinearLayout row = Ui.row(this);
                row.setBackground(Ui.round(Ui.BG2, 12, this));
                row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
                View dot = new View(this);
                dot.setBackground(Ui.round(color, 100, this));
                row.addView(dot, Ui.lp(Ui.dp(this, 14), Ui.dp(this, 14)));
                LinearLayout info = Ui.col(this);
                info.addView(Ui.text(this, slot.optString("subject", "—"), 14, Ui.TEXT, true));
                String meta = "";
                String sn = studentName(slot.optString("studentId"));
                if (!sn.isEmpty()) meta += "👤 " + sn;
                if (!slot.optString("startTime").isEmpty()) {
                    meta += (meta.isEmpty() ? "" : " · ") + "⏰ " + slot.optString("startTime")
                            + (slot.optString("endTime").isEmpty() ? "" : " — " + slot.optString("endTime"));
                }
                info.addView(Ui.text(this, meta, 12, Ui.TEXT2, false));
                LinearLayout.LayoutParams ip = Ui.lpMargin(this, 0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 10, 0, 0, 0);
                ip.weight = 1;
                row.addView(info, ip);
                boolean attended = false;
                for (JSONObject a : attendanceAll()) {
                    if (today.equals(a.optString("date"))
                            && slot.optString("studentId").equals(a.optString("studentId"))
                            && "present".equals(a.optString("status"))) attended = true;
                }
                if (attended && !sn.isEmpty()) row.addView(Ui.text(this, "✅", 18, Ui.GREEN, false));
                routineCard.addView(row, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
            }
        }
        addCard(routineCard);

        List<JSONObject> pending = new ArrayList<>();
        for (JSONObject r : remindersAll()) if ("pending".equals(r.optString("status"))) pending.add(r);
        boolean anyRem = false;
        LinearLayout remCard = Ui.card(this);
        LinearLayout mh = Ui.row(this);
        mh.addView(Ui.sectionTitle(this, "🔔 আসন্ন রিমাইন্ডার (৪ দিন)"),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView allR = Ui.smallButton(this, "সব দেখুন", "ghost");
        allR.setOnClickListener(v -> navigate("reminders", true));
        mh.addView(allR);
        remCard.addView(mh, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));
        for (int i = 0; i < 4; i++) {
            Calendar d = Calendar.getInstance();
            d.add(Calendar.DAY_OF_MONTH, i);
            String ds = String.format(Locale.US, "%04d-%02d-%02d", d.get(Calendar.YEAR),
                    d.get(Calendar.MONTH) + 1, d.get(Calendar.DAY_OF_MONTH));
            List<JSONObject> dayRems = new ArrayList<>();
            for (JSONObject r : pending) if (ds.equals(r.optString("date"))) dayRems.add(r);
            if (dayRems.isEmpty()) continue;
            anyRem = true;
            Collections.sort(dayRems, (a, b) -> a.optString("time").compareTo(b.optString("time")));
            String label = i == 0 ? "আজ" : i == 1 ? "আগামীকাল" : DAYS[d.get(Calendar.DAY_OF_WEEK) - 1];
            LinearLayout dh = Ui.row(this);
            dh.addView(Ui.text(this, label, 13, i == 0 ? Ui.ACCENT : Ui.TEXT, true));
            dh.addView(Ui.text(this, "  " + d.get(Calendar.DAY_OF_MONTH) + " "
                    + MONTHS[d.get(Calendar.MONTH)], 11, Ui.TEXT3, false));
            TextView cnt = Ui.text(this, dayRems.size() + "টি", 11, Ui.TEXT3, false);
            cnt.setGravity(Gravity.END);
            dh.addView(cnt, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            remCard.addView(dh, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
            for (JSONObject r : dayRems) {
                int pc = priorityColor(r.optString("priority"));
                LinearLayout row = Ui.row(this);
                row.setBackground(Ui.round(Ui.BG2, 10, this));
                row.setPadding(Ui.dp(this, 12), Ui.dp(this, 9), Ui.dp(this, 12), Ui.dp(this, 9));
                View bar = new View(this);
                bar.setBackgroundColor(pc);
                row.addView(bar, Ui.lp(Ui.dp(this, 3), Ui.dp(this, 34)));
                LinearLayout info = Ui.col(this);
                info.addView(Ui.text(this, "🔔 " + r.optString("title"), 13, Ui.TEXT, true));
                if (!r.optString("time").isEmpty()) {
                    info.addView(Ui.text(this, "⏰ " + r.optString("time"), 11, Ui.TEXT2, false));
                }
                LinearLayout.LayoutParams ip = Ui.lpMargin(this, 0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 10, 0, 0, 0);
                ip.weight = 1;
                row.addView(info, ip);
                TextView done = Ui.text(this, "☑️", 18, Ui.GREEN, false);
                done.setClickable(true);
                done.setOnClickListener(v -> {
                    updateReminderStatus(r.optString("id"), "done");
                    render();
                });
                row.addView(done);
                remCard.addView(row, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
            }
        }
        if (anyRem) addCard(remCard);

        if (!act.isEmpty()) {
            LinearLayout quick = Ui.card(this);
            quick.addView(Ui.sectionTitle(this, "দ্রুত কাজ"),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
            LinearLayout q1 = Ui.row(this);
            q1.addView(quickBtn("✅", "হাজিরা দিন", () -> navigate("attendance", true)), statLp(0));
            q1.addView(quickBtn("💳", "পেমেন্ট নিন", () -> { navigate("payments", true); paymentForm("", null); }), statLp(5));
            q1.addView(quickBtn("➕", "নতুন স্টুডেন্ট", () -> { navigate("students", true); studentForm(null); }), statLp(5));
            quick.addView(q1, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
            LinearLayout q2 = Ui.row(this);
            q2.addView(quickBtn("🔔", "রিমাইন্ডার", () -> { navigate("reminders", true); reminderForm(null); }), statLp(0));
            q2.addView(quickBtn("📝", "নোটস", () -> navigate("notes", true)), statLp(5));
            q2.addView(new View(this), statLp(5));
            quick.addView(q2);
            addCard(quick);
        }

        List<JSONObject> acts = Store.list(store.arr(Store.ACTIVITY));
        if (!acts.isEmpty()) {
            LinearLayout card = Ui.card(this);
            card.addView(Ui.sectionTitle(this, "সাম্প্রতিক কার্যক্রম"),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
            int n = Math.min(20, acts.size());
            for (int i = 0; i < n; i++) {
                JSONObject a = acts.get(i);
                LinearLayout row = Ui.row(this);
                row.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
                View dot = new View(this);
                dot.setBackground(Ui.round(Ui.ACCENT, 100, this));
                row.addView(dot, Ui.lp(Ui.dp(this, 8), Ui.dp(this, 8)));
                TextView msg = Ui.text(this, a.optString("message"), 13, Ui.TEXT, false);
                LinearLayout.LayoutParams mp = Ui.lpMargin(this, 0,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 10, 0, 8, 0);
                mp.weight = 1;
                row.addView(msg, mp);
                row.addView(Ui.text(this, fmtDateTime(a.optLong("time")), 11, Ui.TEXT2, false));
                card.addView(row);
                if (i < n - 1) card.addView(Ui.divider(this));
            }
            addCard(card);
        }

        if (act.isEmpty()) {
            LinearLayout e = Ui.empty(this, "📚", "শুরু করুন!", "প্রথমে একটি স্টুডেন্ট যোগ করুন");
            TextView b = Ui.button(this, "+ স্টুডেন্ট যোগ করুন", "accent");
            b.setOnClickListener(v -> { navigate("students", true); studentForm(null); });
            e.addView(b, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 16, 0, 0));
            contentHost.addView(e);
        }
    }

    View statCard(String icon, String value, String label, int c1, int c2, Runnable onClick) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 14, this));
        card.setPadding(Ui.dp(this, 16), Ui.dp(this, 13), Ui.dp(this, 16), Ui.dp(this, 16));
        View bar = new View(this);
        bar.setBackground(Ui.gradient(c1, c2, 2, this));
        card.addView(bar, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT, Ui.dp(this, 3), 0, 0, 0, 10));
        card.addView(Ui.text(this, icon, 24, Ui.TEXT, false));
        card.addView(Ui.text(this, value, 24, Ui.TEXT, true),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 2));
        card.addView(Ui.text(this, label, 12, Ui.TEXT2, false));
        if (onClick != null) {
            card.setClickable(true);
            card.setOnClickListener(v -> onClick.run());
        }
        return card;
    }

    View quickBtn(String icon, String label, Runnable onClick) {
        LinearLayout t = Ui.col(this);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 14, this));
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 16), Ui.dp(this, 8), Ui.dp(this, 16));
        TextView ic = Ui.text(this, icon, 24, Ui.TEXT, false);
        ic.setGravity(Gravity.CENTER);
        t.addView(ic);
        TextView lb = Ui.text(this, label, 12, Ui.TEXT2, true);
        lb.setGravity(Gravity.CENTER);
        t.addView(lb, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8, 0, 0));
        t.setClickable(true);
        t.setOnClickListener(v -> onClick.run());
        return t;
    }

    // ================= students =================

    void renderStudents() {
        if (detailId != null) { renderStudentDetail(); return; }
        TextView add = Ui.smallButton(this, "+ যোগ করুন", "accent");
        add.setOnClickListener(v -> studentForm(null));
        pageHeader("স্টুডেন্ট তালিকা", add);

        LinearLayout filter = Ui.row(this);
        EditText search = Ui.input(this, "নাম, ফোন বা বিষয় খুঁজুন...", studentSearch);
        search.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 8, this));
        filter.addView(search, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        List<String> classes = new ArrayList<>();
        classes.add("সব ক্লাস");
        for (JSONObject s : students()) {
            String cl = s.optString("class");
            if (!cl.isEmpty() && !classes.contains(cl)) classes.add(cl);
        }
        TextView classPick = Ui.picker(this, studentClass.isEmpty() ? "সব ক্লাস" : studentClass);
        classPick.setOnClickListener(v -> Ui.pick(this, "ক্লাস",
                classes.toArray(new String[0]), Math.max(0, classes.indexOf(
                        studentClass.isEmpty() ? "সব ক্লাস" : studentClass)), idx -> {
                    studentClass = idx == 0 ? "" : classes.get(idx);
                    render();
                }));
        filter.addView(classPick, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 8, 0, 0, 0));
        contentHost.addView(filter, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(Editable e) {
                String q = e.toString();
                if (!q.equals(studentSearch)) {
                    studentSearch = q;
                    renderStudentListOnly();
                }
            }
        });

        LinearLayout tabs = Ui.row(this);
        tabs.setBackground(Ui.round(Ui.BG2, 8, this));
        tabs.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        TextView t1 = Ui.chip(this, "সক্রিয় (" + activeStudents().size() + ")", true);
        t1.setOnClickListener(v -> render());
        TextView t2 = Ui.chip(this, "আর্কাইভ (" + archivedStudents().size() + ")", false);
        t2.setOnClickListener(v -> navigate("archive", true));
        tabs.addView(t1, statLp(0));
        tabs.addView(t2, statLp(4));
        contentHost.addView(tabs, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));

        LinearLayout listHost = Ui.col(this);
        listHost.setTag("studentList");
        contentHost.addView(listHost);
        fillStudentList(listHost);
    }

    void renderStudentListOnly() {
        // Rebuild list in place so the search field keeps focus/keyboard.
        for (int i = 0; i < contentHost.getChildCount(); i++) {
            View v = contentHost.getChildAt(i);
            if ("studentList".equals(v.getTag()) && v instanceof LinearLayout) {
                fillStudentList((LinearLayout) v);
                return;
            }
        }
        render();
    }

    void fillStudentList(LinearLayout host) {
        host.removeAllViews();
        List<JSONObject> filtered = new ArrayList<>();
        String q = studentSearch.toLowerCase(Locale.ROOT);
        for (JSONObject s : activeStudents()) {
            if (!studentClass.isEmpty() && !studentClass.equals(s.optString("class"))) continue;
            if (!q.isEmpty()
                    && !s.optString("name").toLowerCase(Locale.ROOT).contains(q)
                    && !s.optString("phone").contains(q)
                    && !s.optString("subjects").toLowerCase(Locale.ROOT).contains(q)) continue;
            filtered.add(s);
        }
        if (filtered.isEmpty()) {
            host.addView(Ui.empty(this, "👨‍🎓", "কোনো স্টুডেন্ট নেই", "নতুন স্টুডেন্ট যোগ করুন"));
            return;
        }
        for (JSONObject s : filtered) host.addView(studentCard(s, false));
    }

    View studentCard(JSONObject s, boolean archivedView) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 14, this));
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        card.addView(avatar(s.optString("name"), 44, 18));
        LinearLayout info = Ui.col(this);
        info.addView(Ui.text(this, s.optString("name"), 15, Ui.TEXT, true));
        String meta = "📚 " + (s.optString("class").isEmpty() ? "—" : s.optString("class"));
        if (!s.optString("phone").isEmpty()) meta += "  📞 " + s.optString("phone");
        if (!s.optString("subjects").isEmpty()) meta += "  ✏️ " + s.optString("subjects");
        Calendar now = Calendar.getInstance();
        JSONObject sum = attSummary(s.optString("id"), now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1);
        if (sum.optInt("total") > 0) meta += "  📊 " + sum.optInt("percentage") + "%";
        info.addView(Ui.text(this, meta, 12, Ui.TEXT2, false));
        String feeLine = "";
        if (s.optDouble("monthlyFee", 0) > 0) feeLine += "মাসিক: " + money(s.optDouble("monthlyFee"));
        if (!s.optString("classStartTime").isEmpty() || !s.optString("classEndTime").isEmpty()) {
            feeLine += (feeLine.isEmpty() ? "" : " | ") + "⏰ "
                    + (s.optString("classStartTime").isEmpty() ? "?" : s.optString("classStartTime"))
                    + " — " + (s.optString("classEndTime").isEmpty() ? "?" : s.optString("classEndTime"));
        }
        if (!feeLine.isEmpty()) {
            info.addView(Ui.text(this, feeLine, 12, Ui.TEXT2, false),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 3, 0, 0));
        }
        LinearLayout.LayoutParams ip = Ui.lpMargin(this, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 12, 0, 8, 0);
        ip.weight = 1;
        card.addView(info, ip);
        if (archivedView) {
            TextView restore = Ui.smallButton(this, "♻️ পুনরুদ্ধার", "ghost");
            restore.setOnClickListener(v -> {
                setStudentStatus(s.optString("id"), "active");
                toast("পুনরুদ্ধার করা হয়েছে ✅");
                render();
            });
            card.addView(restore);
        } else {
            TextView edit = Ui.iconButton(this, "✏️");
            edit.setOnClickListener(v -> studentForm(s));
            card.addView(edit, Ui.lpMargin(this, Ui.dp(this, 36), Ui.dp(this, 36), 0, 0, 6, 0));
        }
        TextView del = Ui.iconButton(this, "🗑️");
        del.setOnClickListener(v -> deleteStudent(s));
        card.addView(del);
        card.setClickable(true);
        if (!archivedView) {
            card.setOnClickListener(v -> {
                detailId = s.optString("id");
                detailTab = "summary";
                Calendar n = Calendar.getInstance();
                detailAttYear = n.get(Calendar.YEAR);
                detailAttMonth = n.get(Calendar.MONTH) + 1;
                render();
            });
        }
        card.setLayoutParams(Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
        return card;
    }

    void setStudentStatus(String id, String status) {
        List<JSONObject> all = students();
        for (JSONObject s : all) {
            if (id.equals(s.optString("id"))) {
                try { s.put("status", status); } catch (Exception ignored) {}
            }
        }
        saveList(Store.STUDENTS, all);
    }

    void deleteStudent(JSONObject s) {
        Ui.confirm(this, "\"" + s.optString("name") + "\" কে সব ডেটাসহ মুছে ফেলবেন?", () -> {
            String id = s.optString("id");
            List<JSONObject> all = students();
            all.removeIf(x -> id.equals(x.optString("id")));
            store.set(Store.STUDENTS, Store.toArray(all));
            List<JSONObject> att = attendanceAll();
            att.removeIf(x -> id.equals(x.optString("studentId")));
            store.set(Store.ATTENDANCE, Store.toArray(att));
            List<JSONObject> pay = paymentsAll();
            pay.removeIf(x -> id.equals(x.optString("studentId")));
            store.set(Store.PAYMENTS, Store.toArray(pay));
            List<JSONObject> ex = examsAll();
            ex.removeIf(x -> id.equals(x.optString("studentId")));
            store.set(Store.EXAMS, Store.toArray(ex));
            List<JSONObject> nt = notesAll();
            nt.removeIf(x -> id.equals(x.optString("studentId")));
            store.set(Store.NOTES, Store.toArray(nt));
            List<JSONObject> rt = routineAll();
            rt.removeIf(x -> id.equals(x.optString("studentId")));
            store.set(Store.ROUTINE, Store.toArray(rt));
            List<JSONObject> rm = remindersAll();
            rm.removeIf(x -> id.equals(x.optString("studentId")));
            store.set(Store.REMINDERS, Store.toArray(rm));
            logActivity("স্টুডেন্ট মুছে ফেলা হয়েছে: " + s.optString("name"));
            afterChange();
            detailId = null;
            toast("মুছে ফেলা হয়েছে");
            render();
        });
    }

    void studentForm(JSONObject existing) {
        openSheet = Ui.sheet(this, existing == null ? "নতুন স্টুডেন্ট যোগ করুন" : "স্টুডেন্ট সম্পাদনা",
                (body, dialog) -> {
            EditText name = Ui.input(this, "নাম লিখুন", existing == null ? "" : existing.optString("name"));
            body.addView(Ui.field(this, "পূর্ণ নাম *", name));
            EditText cls = Ui.input(this, "যেমন: ক্লাস ৮, SSC", existing == null ? "" : existing.optString("class"));
            body.addView(Ui.field(this, "ক্লাস", cls));
            EditText phone = Ui.phoneInput(this, "01XXXXXXXXX", existing == null ? "" : existing.optString("phone"));
            body.addView(Ui.field(this, "ফোন নম্বর", phone));
            EditText gName = Ui.input(this, "অভিভাবকের নাম", existing == null ? "" : existing.optString("guardianName"));
            body.addView(Ui.field(this, "অভিভাবকের নাম", gName));
            EditText gPhone = Ui.phoneInput(this, "01XXXXXXXXX", existing == null ? "" : existing.optString("guardianPhone"));
            body.addView(Ui.field(this, "অভিভাবকের ফোন", gPhone));
            EditText subjects = Ui.input(this, "যেমন: গণিত, বিজ্ঞান", existing == null ? "" : existing.optString("subjects"));
            body.addView(Ui.field(this, "বিষয়সমূহ", subjects));
            EditText fee = Ui.numberInput(this, "0",
                    existing == null ? "" : num(existing.optDouble("monthlyFee", 0)));
            body.addView(Ui.field(this, "মাসিক বেতন (৳)", fee));
            EditText scheduled = Ui.numberInput(this, "০",
                    existing == null ? "" : String.valueOf(existing.optInt("scheduledDaysPerMonth", 0)));
            body.addView(Ui.field(this, "সপ্তাহে নির্ধারিত ক্লাস", scheduled));
            final String[] startT = {existing == null ? "" : existing.optString("classStartTime")};
            final String[] endT = {existing == null ? "" : existing.optString("classEndTime")};
            body.addView(Ui.field(this, "ক্লাস শুরুর সময় ⏰", timeField(startT[0], v -> startT[0] = v)));
            body.addView(Ui.field(this, "ক্লাস শেষের সময় ⏰", timeField(endT[0], v -> endT[0] = v)));
            EditText address = Ui.input(this, "ঠিকানা (ঐচ্ছিক)", existing == null ? "" : existing.optString("address"));
            body.addView(Ui.field(this, "ঠিকানা", address));
            final String[] join = {existing == null ? todayStr() : existing.optString("joinDate", todayStr())};
            body.addView(Ui.field(this, "যোগদানের তারিখ", dateField(join[0], v -> join[0] = v)));
            EditText notes = Ui.area(this, "অতিরিক্ত তথ্য...", existing == null ? "" : existing.optString("notes"));
            body.addView(Ui.field(this, "নোট", notes));

            sheetFooter(body, dialog, existing == null ? "সংরক্ষণ করুন" : "আপডেট করুন", () -> {
                String nm = name.getText().toString().trim();
                if (nm.isEmpty()) { toast("নাম আবশ্যক"); return; }
                List<JSONObject> all = students();
                JSONObject s = existing == null ? new JSONObject() : null;
                if (existing != null) {
                    for (JSONObject x : all) if (existing.optString("id").equals(x.optString("id"))) s = x;
                    if (s == null) s = new JSONObject();
                }
                try {
                    if (existing == null) {
                        s.put("id", newId("S"));
                        s.put("status", "active");
                        s.put("createdAt", System.currentTimeMillis());
                    }
                    s.put("name", nm);
                    s.put("class", cls.getText().toString().trim());
                    s.put("phone", phone.getText().toString().trim());
                    s.put("guardianName", gName.getText().toString().trim());
                    s.put("guardianPhone", gPhone.getText().toString().trim());
                    s.put("subjects", subjects.getText().toString().trim());
                    s.put("monthlyFee", parseDouble(fee.getText().toString()));
                    s.put("scheduledDaysPerMonth", (int) parseDouble(scheduled.getText().toString()));
                    s.put("classStartTime", startT[0]);
                    s.put("classEndTime", endT[0]);
                    s.put("address", address.getText().toString().trim());
                    s.put("joinDate", join[0]);
                    s.put("notes", notes.getText().toString().trim());
                } catch (Exception ignored) {}
                if (existing == null) {
                    all.add(s);
                    store.set(Store.STUDENTS, Store.toArray(all));
                    logActivity("নতুন স্টুডেন্ট যোগ: " + nm);
                    afterChange();
                    sync.saveNow(null);
                    toast("স্টুডেন্ট যোগ হয়েছে ✅");
                } else {
                    store.set(Store.STUDENTS, Store.toArray(all));
                    afterChange();
                    toast("আপডেট সম্পন্ন ✅");
                }
                dialog.dismiss();
                render();
            });
        });
    }

    static double parseDouble(String s) {
        try { return Double.parseDouble(s.trim()); } catch (Exception e) { return 0; }
    }

    // ---- student detail ----

    void renderStudentDetail() {
        JSONObject s = studentById(detailId);
        if (s == null) { detailId = null; renderStudents(); return; }
        fab.setVisibility(View.GONE);

        LinearLayout header = Ui.col(this);
        int color = avatarColor(s.optString("name"));
        header.setBackground(Ui.gradient(color, Ui.alpha(color, 0.8f), 14, this));
        header.setPadding(Ui.dp(this, 16), Ui.dp(this, 14), Ui.dp(this, 16), Ui.dp(this, 16));
        TextView back = Ui.text(this, "← ফিরে যান", 13, Color.WHITE, true);
        back.setClickable(true);
        back.setOnClickListener(v -> { detailId = null; render(); });
        header.addView(back, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        LinearLayout hr = Ui.row(this);
        TextView av = Ui.text(this, s.optString("name").isEmpty() ? "?"
                : String.valueOf(Character.toUpperCase(s.optString("name").charAt(0))),
                28, Color.WHITE, true);
        av.setGravity(Gravity.CENTER);
        av.setBackground(Ui.round(0x33FFFFFF, 18, this));
        hr.addView(av, Ui.lp(Ui.dp(this, 64), Ui.dp(this, 64)));
        LinearLayout hi = Ui.col(this);
        hi.addView(Ui.text(this, s.optString("name"), 20, Color.WHITE, true));
        String meta = s.optString("class");
        if (!s.optString("subjects").isEmpty()) meta += (meta.isEmpty() ? "" : " • ") + s.optString("subjects");
        hi.addView(Ui.text(this, meta, 13, 0xD9FFFFFF, false));
        LinearLayout.LayoutParams hip = Ui.lpMargin(this, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 14, 0, 0, 0);
        hip.weight = 1;
        hr.addView(hi, hip);
        header.addView(hr);
        LinearLayout actions = Ui.row(this);
        TextView edit = Ui.smallButton(this, "✏️ সম্পাদনা", "ghost");
        edit.setTextColor(Color.WHITE);
        edit.setBackground(Ui.round(0x33FFFFFF, 8, this));
        edit.setOnClickListener(v -> studentForm(s));
        actions.addView(edit);
        boolean archived = "archived".equals(s.optString("status"));
        TextView arch = Ui.smallButton(this, archived ? "♻️ পুনরুদ্ধার" : "📦 আর্কাইভ", "ghost");
        arch.setTextColor(Color.WHITE);
        arch.setBackground(Ui.round(0x33FFFFFF, 8, this));
        arch.setOnClickListener(v -> {
            setStudentStatus(s.optString("id"), archived ? "active" : "archived");
            toast(archived ? "পুনরুদ্ধার করা হয়েছে ✅" : "আর্কাইভ করা হয়েছে ✅");
            render();
        });
        actions.addView(arch, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 8, 0, 0, 0));
        header.addView(actions, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 14, 0, 0));
        addCard(header);

        String[][] tabs = {{"summary","সারসংক্ষেপ"},{"attendance","হাজিরা"},
                {"payments","পেমেন্ট"},{"exams","পরীক্ষা"}};
        LinearLayout tabBar = Ui.row(this);
        tabBar.setBackground(Ui.round(Ui.BG2, 8, this));
        tabBar.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        for (String[] t : tabs) {
            TextView chip = Ui.chip(this, t[1], t[0].equals(detailTab));
            chip.setOnClickListener(v -> { detailTab = t[0]; render(); });
            tabBar.addView(chip, statLp(2));
        }
        contentHost.addView(tabBar, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));

        switch (detailTab) {
            case "attendance": renderDetailAttendance(s); break;
            case "payments": renderDetailPayments(s); break;
            case "exams": renderDetailExams(s); break;
            default: renderDetailSummary(s);
        }
    }

    void infoTile(LinearLayout parent, String label, String value) {
        LinearLayout tile = Ui.col(this);
        tile.setBackground(Ui.round(Ui.BG2, 8, this));
        tile.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        tile.addView(Ui.text(this, label, 11, Ui.TEXT2, true));
        tile.addView(Ui.text(this, value == null || value.isEmpty() ? "—" : value, 14, Ui.TEXT, true),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 3, 0, 0));
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1);
        p.setMargins(Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3), Ui.dp(this, 3));
        parent.addView(tile, p);
    }

    void renderDetailSummary(JSONObject s) {
        LinearLayout grid = Ui.col(this);
        String[][] tiles = {
                {"ক্লাস", s.optString("class")}, {"ফোন", s.optString("phone")},
                {"বিষয়", s.optString("subjects")},
                {"মাসিক বেতন", s.optDouble("monthlyFee", 0) > 0 ? money(s.optDouble("monthlyFee")) : "—"},
                {"অভিভাবক", s.optString("guardianName")}, {"অভিভাবক ফোন", s.optString("guardianPhone")},
                {"সপ্তাহে নির্ধারিত ক্লাস", s.optInt("scheduledDaysPerMonth", 0) + " দিন/সপ্তাহ"},
                {"ক্লাসের সময়", (s.optString("classStartTime") + " — " + s.optString("classEndTime")).trim()},
                {"যোগদান", fmtDate(s.optString("joinDate"))},
        };
        for (int i = 0; i < tiles.length; i += 2) {
            LinearLayout r = Ui.row(this);
            infoTile(r, tiles[i][0], tiles[i][1]);
            if (i + 1 < tiles.length) infoTile(r, tiles[i + 1][0], tiles[i + 1][1]);
            else r.addView(new View(this), statLp(3));
            grid.addView(r);
        }
        addCard(grid);

        Calendar now = Calendar.getInstance();
        JSONObject sum = attSummary(s.optString("id"), now.get(Calendar.YEAR), now.get(Calendar.MONTH) + 1);
        LinearLayout attCard = Ui.card(this);
        attCard.addView(Ui.sectionTitle(this, "এই মাসের হাজিরা (" + MONTHS[now.get(Calendar.MONTH)] + ")"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
        attCard.addView(Ui.text(this,
                "✅ উপস্থিত: " + sum.optInt("present") + "   ❌ অনুপস্থিত: " + sum.optInt("absent")
                        + "   🔒 বন্ধ: " + sum.optInt("off") + "   📊 হার: " + sum.optInt("percentage") + "%",
                14, Ui.TEXT, false));
        addCard(attCard);

        double totalPaid = 0;
        for (JSONObject p : paymentsAll()) {
            if (s.optString("id").equals(p.optString("studentId"))) totalPaid += p.optDouble("amount", 0);
        }
        LinearLayout payCard = Ui.card(this);
        payCard.addView(Ui.sectionTitle(this, "মোট পেমেন্ট"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        payCard.addView(Ui.text(this, money(totalPaid), 20, Ui.GREEN, true));
        addCard(payCard);

        if (!s.optString("address").isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.sectionTitle(this, "ঠিকানা"),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
            c.addView(Ui.text(this, s.optString("address"), 14, Ui.TEXT, false));
            addCard(c);
        }
        if (!s.optString("notes").isEmpty()) {
            LinearLayout c = Ui.card(this);
            c.addView(Ui.sectionTitle(this, "নোট"),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
            c.addView(Ui.text(this, s.optString("notes"), 14, Ui.TEXT, false));
            addCard(c);
        }
    }

    void renderDetailAttendance(JSONObject s) {
        LinearLayout nav = Ui.row(this);
        TextView prev = Ui.iconButton(this, "◀");
        prev.setOnClickListener(v -> {
            detailAttMonth--;
            if (detailAttMonth < 1) { detailAttMonth = 12; detailAttYear--; }
            render();
        });
        TextView next = Ui.iconButton(this, "▶");
        next.setOnClickListener(v -> {
            detailAttMonth++;
            if (detailAttMonth > 12) { detailAttMonth = 1; detailAttYear++; }
            render();
        });
        TextView label = Ui.text(this, MONTHS[detailAttMonth - 1] + " " + detailAttYear, 15, Ui.TEXT, true);
        label.setGravity(Gravity.CENTER);
        nav.addView(prev);
        nav.addView(label, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        nav.addView(next);
        contentHost.addView(nav, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));

        LinearLayout card = Ui.card(this);
        LinearLayout head = Ui.row(this);
        for (String d : DAYS_SHORT) {
            TextView t = Ui.text(this, d, 10, Ui.TEXT2, true);
            t.setGravity(Gravity.CENTER);
            head.addView(t, statLp(2));
        }
        card.addView(head, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));

        Calendar cal = Calendar.getInstance();
        cal.set(detailAttYear, detailAttMonth - 1, 1);
        int firstDow = cal.get(Calendar.DAY_OF_WEEK) - 1;
        int daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        String today = todayStr();
        Map<String, String> byDate = new LinkedHashMap<>();
        for (JSONObject a : attendanceAll()) {
            if (s.optString("id").equals(a.optString("studentId"))) {
                byDate.put(a.optString("date"), a.optString("status"));
            }
        }
        int cell = 0;
        LinearLayout week = Ui.row(this);
        for (int i = 0; i < firstDow; i++) {
            week.addView(new View(this), statLp(2));
            cell++;
        }
        for (int d = 1; d <= daysInMonth; d++) {
            final String ds = String.format(Locale.US, "%04d-%02d-%02d", detailAttYear, detailAttMonth, d);
            String status = byDate.get(ds);
            int bg = Ui.BG2, fg = Ui.TEXT2;
            if ("present".equals(status)) { bg = Ui.alpha(Ui.GREEN, 0.2f); fg = Ui.GREEN; }
            else if ("absent".equals(status)) { bg = Ui.alpha(Ui.RED, 0.2f); fg = Ui.RED; }
            else if ("off".equals(status)) { bg = Ui.alpha(Ui.YELLOW, 0.2f); fg = Ui.YELLOW; }
            TextView c = Ui.text(this, String.valueOf(d), 11, fg, true);
            c.setGravity(Gravity.CENTER);
            c.setBackground(ds.equals(today)
                    ? Ui.roundStroke(bg, Ui.ACCENT, 6, this) : Ui.round(bg, 6, this));
            c.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 9));
            boolean future = ds.compareTo(today) > 0;
            if (future) c.setAlpha(0.3f);
            else {
                c.setClickable(true);
                c.setOnClickListener(v -> {
                    String cur = byDate.get(ds);
                    String nextStatus = cur == null ? "present"
                            : cur.equals("present") ? "absent"
                            : cur.equals("absent") ? "off" : "clear";
                    setAttendance(s.optString("id"), ds, nextStatus);
                    render();
                });
            }
            LinearLayout.LayoutParams p = statLp(2);
            p.topMargin = Ui.dp(this, 2);
            p.bottomMargin = Ui.dp(this, 2);
            week.addView(c, p);
            cell++;
            if (cell % 7 == 0) {
                card.addView(week);
                week = Ui.row(this);
            }
        }
        if (cell % 7 != 0) {
            while (cell % 7 != 0) { week.addView(new View(this), statLp(2)); cell++; }
            card.addView(week);
        }
        JSONObject sum = attSummary(s.optString("id"), detailAttYear, detailAttMonth);
        card.addView(Ui.text(this,
                "✅ উপস্থিত: " + sum.optInt("present") + "   ❌ অনুপস্থিত: " + sum.optInt("absent")
                        + "   🔒 বন্ধ: " + sum.optInt("off") + "   📊 " + sum.optInt("percentage") + "%",
                13, Ui.TEXT, false),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 12, 0, 0));
        if (sum.optInt("scheduled") > 0) {
            int diff = sum.optInt("diff");
            card.addView(Ui.text(this, diff >= 0
                            ? "✅ নির্ধারিতের " + diff + " দিন বেশি"
                            : "⚠️ নির্ধারিতের " + Math.abs(diff) + " দিন কম",
                    13, diff >= 0 ? Ui.GREEN : Ui.YELLOW, false),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6, 0, 0));
        }
        addCard(card);
    }

    void setAttendance(String studentId, String date, String status) {
        if (date.compareTo(todayStr()) > 0) return;
        List<JSONObject> all = attendanceAll();
        JSONObject found = null;
        for (JSONObject a : all) {
            if (studentId.equals(a.optString("studentId")) && date.equals(a.optString("date"))) found = a;
        }
        if ("clear".equals(status)) {
            if (found != null) all.remove(found);
        } else if (found != null) {
            try {
                found.put("status", status);
                found.put("updatedAt", System.currentTimeMillis());
            } catch (Exception ignored) {}
        } else {
            JSONObject o = new JSONObject();
            try {
                o.put("studentId", studentId);
                o.put("date", date);
                o.put("status", status);
                o.put("updatedAt", System.currentTimeMillis());
            } catch (Exception ignored) {}
            all.add(o);
        }
        saveList(Store.ATTENDANCE, all);
    }

    void renderDetailPayments(JSONObject s) {
        List<JSONObject> mine = new ArrayList<>();
        double total = 0;
        for (JSONObject p : paymentsAll()) {
            if (s.optString("id").equals(p.optString("studentId"))) {
                mine.add(p);
                total += p.optDouble("amount", 0);
            }
        }
        Collections.sort(mine, (a, b) -> Long.compare(b.optLong("createdAt"), a.optLong("createdAt")));
        TextView add = Ui.smallButton(this, "+ যোগ করুন", "accent");
        add.setOnClickListener(v -> paymentForm(s.optString("id"), null));
        pageHeader("পেমেন্ট ইতিহাস", add);
        LinearLayout summary = Ui.card(this);
        summary.addView(Ui.text(this, "মোট পরিশোধিত: " + money(total)
                + "   •   মাসিক বেতন: " + money(s.optDouble("monthlyFee", 0)), 14, Ui.TEXT, true));
        addCard(summary);
        if (mine.isEmpty()) {
            contentHost.addView(Ui.empty(this, "💰", "কোনো পেমেন্ট নেই", ""));
            return;
        }
        for (JSONObject p : mine) contentHost.addView(paymentCard(p, false));
    }

    void renderDetailExams(JSONObject s) {
        List<JSONObject> mine = new ArrayList<>();
        for (JSONObject e : examsAll()) {
            if (s.optString("id").equals(e.optString("studentId"))) mine.add(e);
        }
        Collections.sort(mine, (a, b) -> b.optString("date").compareTo(a.optString("date")));
        TextView add = Ui.smallButton(this, "+ যোগ করুন", "accent");
        add.setOnClickListener(v -> examForm(s.optString("id"), null));
        pageHeader("পরীক্ষার ফলাফল", add);
        if (mine.isEmpty()) {
            contentHost.addView(Ui.empty(this, "📝", "কোনো পরীক্ষা নেই", ""));
            return;
        }
        for (int i = 0; i < mine.size(); i++) contentHost.addView(examCard(mine.get(i), i + 1, false));
    }

    // ================= attendance =================

    void renderAttendance() {
        TextView quick = Ui.smallButton(this, "দ্রুত", "quick".equals(attMode) ? "accent" : "ghost");
        quick.setOnClickListener(v -> { attMode = "quick"; render(); });
        TextView monthly = Ui.smallButton(this, "মাসিক", "monthly".equals(attMode) ? "accent" : "ghost");
        monthly.setOnClickListener(v -> { attMode = "monthly"; render(); });
        pageHeader("হাজিরা", quick, monthly);
        if ("monthly".equals(attMode)) renderMonthlyAttendance();
        else renderQuickAttendance();
    }

    void renderQuickAttendance() {
        LinearLayout dateRow = Ui.row(this);
        final String[] cur = {attDate};
        TextView dateField = dateField(attDate, v -> {
            if (v.compareTo(todayStr()) > 0) {
                toast("ভবিষ্যতের তারিখে হাজিরা দেওয়া যাবে না");
                return;
            }
            attDate = v;
            render();
        });
        dateRow.addView(dateField, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView todayBtn = Ui.smallButton(this, "আজ", "ghost");
        todayBtn.setOnClickListener(v -> { attDate = todayStr(); render(); });
        dateRow.addView(todayBtn, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 8, 0, 0, 0));
        contentHost.addView(dateRow, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));

        LinearLayout bulk = Ui.row(this);
        TextView b1 = Ui.smallButton(this, "✅ সবাই উপস্থিত", "green");
        b1.setOnClickListener(v -> bulkAttendance("present"));
        TextView b2 = Ui.smallButton(this, "❌ সবাই অনুপস্থিত", "red");
        b2.setOnClickListener(v -> bulkAttendance("absent"));
        TextView b3 = Ui.smallButton(this, "🔒 সবাই বন্ধ", "yellow");
        b3.setOnClickListener(v -> bulkAttendance("off"));
        bulk.addView(b1, statLp(0));
        bulk.addView(b2, statLp(6));
        bulk.addView(b3, statLp(6));
        contentHost.addView(bulk, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));

        List<JSONObject> act = activeStudents();
        if (act.isEmpty()) {
            contentHost.addView(Ui.empty(this, "👨‍🎓", "কোনো সক্রিয় স্টুডেন্ট নেই", ""));
            return;
        }
        Map<String, String> byStudent = new LinkedHashMap<>();
        for (JSONObject a : attendanceAll()) {
            if (attDate.equals(a.optString("date"))) byStudent.put(a.optString("studentId"), a.optString("status"));
        }
        int present = 0, absent = 0, off = 0;
        for (String st : byStudent.values()) {
            if ("present".equals(st)) present++;
            else if ("absent".equals(st)) absent++;
            else if ("off".equals(st)) off++;
        }
        for (JSONObject s : act) {
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 8, this));
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            LinearLayout hr = Ui.row(this);
            hr.addView(avatar(s.optString("name"), 38, 15));
            LinearLayout info = Ui.col(this);
            info.addView(Ui.text(this, s.optString("name"), 14, Ui.TEXT, true));
            info.addView(Ui.text(this, s.optString("class"), 12, Ui.TEXT2, false));
            LinearLayout.LayoutParams ip = Ui.lpMargin(this, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 10, 0, 0, 0);
            ip.weight = 1;
            hr.addView(info, ip);
            card.addView(hr, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
            String curStatus = byStudent.get(s.optString("id"));
            LinearLayout btns = Ui.row(this);
            btns.addView(attBtn("উপস্থিত", "present", curStatus, Ui.GREEN, s), statLp(0));
            btns.addView(attBtn("অনুপস্থিত", "absent", curStatus, Ui.RED, s), statLp(6));
            btns.addView(attBtn("বন্ধ", "off", curStatus, Ui.YELLOW, s), statLp(6));
            card.addView(btns);
            contentHost.addView(card, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        }
        int unmarked = act.size() - present - absent - off;
        TextView summary = Ui.text(this, "উপস্থিত: " + present + " | অনুপস্থিত: " + absent
                + " | বন্ধ: " + off + " | মার্ক হয়নি: " + Math.max(0, unmarked), 13, Ui.TEXT2, true);
        summary.setGravity(Gravity.CENTER);
        contentHost.addView(summary, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 10, 0, 0));
    }

    View attBtn(String label, String status, String cur, int color, JSONObject student) {
        boolean active = status.equals(cur);
        TextView b = Ui.text(this, label, 12, active ? (color == Ui.YELLOW ? Color.BLACK : Color.WHITE) : color, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        b.setBackground(active ? Ui.round(color, 8, this)
                : Ui.roundStroke(Ui.alpha(color, 0.15f), Ui.alpha(color, 0.3f), 8, this));
        b.setClickable(true);
        b.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            setAttendance(student.optString("id"), attDate, status);
            render();
        });
        return b;
    }

    void bulkAttendance(String status) {
        if (attDate.compareTo(todayStr()) > 0) {
            toast("ভবিষ্যতের তারিখে হাজিরা দেওয়া যাবে না");
            return;
        }
        List<JSONObject> all = attendanceAll();
        for (JSONObject s : activeStudents()) {
            JSONObject found = null;
            for (JSONObject a : all) {
                if (s.optString("id").equals(a.optString("studentId"))
                        && attDate.equals(a.optString("date"))) found = a;
            }
            if (found != null) {
                try {
                    found.put("status", status);
                    found.put("updatedAt", System.currentTimeMillis());
                } catch (Exception ignored) {}
            } else {
                JSONObject o = new JSONObject();
                try {
                    o.put("studentId", s.optString("id"));
                    o.put("date", attDate);
                    o.put("status", status);
                    o.put("updatedAt", System.currentTimeMillis());
                } catch (Exception ignored) {}
                all.add(o);
            }
        }
        saveList(Store.ATTENDANCE, all);
        render();
    }

    void renderMonthlyAttendance() {
        LinearLayout filter = Ui.row(this);
        TextView monthPick = Ui.picker(this, MONTHS[attMonth - 1]);
        monthPick.setOnClickListener(v -> Ui.pick(this, "মাস", MONTHS, attMonth - 1, idx -> {
            attMonth = idx + 1;
            render();
        }));
        filter.addView(monthPick, statLp(0));
        int curYear = Calendar.getInstance().get(Calendar.YEAR);
        String[] years = new String[7];
        for (int i = 0; i < 7; i++) years[i] = String.valueOf(curYear - 3 + i);
        TextView yearPick = Ui.picker(this, String.valueOf(attYear));
        yearPick.setOnClickListener(v -> Ui.pick(this, "বছর", years,
                Math.max(0, java.util.Arrays.asList(years).indexOf(String.valueOf(attYear))), idx -> {
                    attYear = Integer.parseInt(years[idx]);
                    render();
                }));
        filter.addView(yearPick, statLp(8));
        contentHost.addView(filter, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));

        List<JSONObject> act = activeStudents();
        if (act.isEmpty()) {
            contentHost.addView(Ui.empty(this, "📅", "কোনো স্টুডেন্ট নেই", ""));
            return;
        }
        for (JSONObject s : act) {
            JSONObject sum = attSummary(s.optString("id"), attYear, attMonth);
            LinearLayout card = Ui.row(this);
            card.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 8, this));
            card.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            TextView nm = Ui.text(this, s.optString("name"), 14, Ui.TEXT, true);
            LinearLayout.LayoutParams np = Ui.lpMargin(this, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 8, 0);
            np.weight = 1;
            card.addView(nm, np);
            card.addView(monthStat(String.valueOf(sum.optInt("present")), "উপস্থিত", Ui.GREEN));
            card.addView(monthStat(String.valueOf(sum.optInt("absent")), "অনুপস্থিত", Ui.RED));
            card.addView(monthStat(String.valueOf(sum.optInt("off")), "বন্ধ", Ui.YELLOW));
            card.addView(monthStat(sum.optInt("percentage") + "%", "হার", Ui.ACCENT));
            if (sum.optInt("scheduled") > 0) {
                int diff = sum.optInt("diff");
                card.addView(monthStat((diff >= 0 ? "+" : "") + diff, "পার্থক্য",
                        diff >= 0 ? Ui.GREEN : Ui.RED));
            }
            contentHost.addView(card, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
        }
    }

    View monthStat(String value, String label, int color) {
        LinearLayout l = Ui.col(this);
        l.setGravity(Gravity.CENTER);
        TextView v = Ui.text(this, value, 14, color, true);
        v.setGravity(Gravity.CENTER);
        l.addView(v);
        TextView lb = Ui.text(this, label, 10, Ui.TEXT2, false);
        lb.setGravity(Gravity.CENTER);
        l.addView(lb);
        l.setLayoutParams(Ui.lpMargin(this, Ui.dp(this, 52), ViewGroup.LayoutParams.WRAP_CONTENT, 2, 0, 2, 0));
        return l;
    }

    // ================= payments =================

    View paymentCard(JSONObject p, boolean showName) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 8, this));
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        LinearLayout info = Ui.col(this);
        String name = studentName(p.optString("studentId"));
        info.addView(Ui.text(this, showName ? (name.isEmpty() ? "অজ্ঞাত" : name)
                : MONTHS[Math.max(0, Math.min(11, p.optInt("month", 1) - 1))] + " " + p.optInt("year"),
                14, Ui.TEXT, true));
        String meta = showName
                ? MONTHS[Math.max(0, Math.min(11, p.optInt("month", 1) - 1))] + " " + p.optInt("year")
                        + " • " + fmtDate(p.optString("date"))
                : fmtDate(p.optString("date"));
        if (!p.optString("note").isEmpty()) meta += " • " + p.optString("note");
        info.addView(Ui.text(this, meta, 12, Ui.TEXT2, false));
        LinearLayout.LayoutParams ip = Ui.lpMargin(this, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 8, 0);
        ip.weight = 1;
        card.addView(info, ip);
        String status = p.optString("status", "paid");
        int sc = "paid".equals(status) ? Ui.GREEN : "partial".equals(status) ? Ui.YELLOW : Ui.RED;
        String sl = "paid".equals(status) ? "পরিশোধিত" : "partial".equals(status) ? "আংশিক" : "বকেয়া";
        LinearLayout right = Ui.col(this);
        right.setGravity(Gravity.END);
        right.addView(Ui.text(this, money(p.optDouble("amount", 0)), 20, Ui.GREEN, true));
        right.addView(Ui.badge(this, sl, sc), Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 6));
        TextView del = Ui.smallButton(this, "মুছুন", "ghost");
        del.setOnClickListener(v -> Ui.confirm(this, "এই পেমেন্ট মুছে ফেলবেন?", () -> {
            List<JSONObject> all = paymentsAll();
            all.removeIf(x -> p.optString("id").equals(x.optString("id")));
            saveList(Store.PAYMENTS, all);
            render();
        }));
        right.addView(del);
        card.addView(right);
        card.setLayoutParams(Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        return card;
    }

    void renderPayments() {
        TextView add = Ui.smallButton(this, "+ যোগ করুন", "accent");
        add.setOnClickListener(v -> paymentForm("", null));
        pageHeader("পেমেন্ট", add);

        LinearLayout filter = Ui.row(this);
        List<String> names = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        names.add("সব স্টুডেন্ট"); ids.add("");
        for (JSONObject s : activeStudents()) { names.add(s.optString("name")); ids.add(s.optString("id")); }
        TextView stuPick = Ui.picker(this, payStudent.isEmpty() ? "সব স্টুডেন্ট" : studentName(payStudent));
        stuPick.setOnClickListener(v -> Ui.pick(this, "স্টুডেন্ট", names.toArray(new String[0]),
                Math.max(0, ids.indexOf(payStudent)), idx -> { payStudent = ids.get(idx); render(); }));
        filter.addView(stuPick, statLp(0));
        String[] monthOpts = new String[13];
        monthOpts[0] = "সব মাস";
        System.arraycopy(MONTHS, 0, monthOpts, 1, 12);
        TextView monthPick = Ui.picker(this, payMonthF.isEmpty() ? "সব মাস" : MONTHS[Integer.parseInt(payMonthF) - 1]);
        monthPick.setOnClickListener(v -> Ui.pick(this, "মাস", monthOpts,
                payMonthF.isEmpty() ? 0 : Integer.parseInt(payMonthF), idx -> {
                    payMonthF = idx == 0 ? "" : String.valueOf(idx);
                    render();
                }));
        filter.addView(monthPick, statLp(6));
        int curYear = Calendar.getInstance().get(Calendar.YEAR);
        String[] yearOpts = new String[8];
        yearOpts[0] = "সব বছর";
        for (int i = 0; i < 7; i++) yearOpts[i + 1] = String.valueOf(curYear - 3 + i);
        TextView yearPick = Ui.picker(this, payYearF.isEmpty() ? "সব বছর" : payYearF);
        yearPick.setOnClickListener(v -> Ui.pick(this, "বছর", yearOpts,
                Math.max(0, java.util.Arrays.asList(yearOpts).indexOf(
                        payYearF.isEmpty() ? "সব বছর" : payYearF)), idx -> {
                    payYearF = idx == 0 ? "" : yearOpts[idx];
                    render();
                }));
        filter.addView(yearPick, statLp(6));
        contentHost.addView(filter, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));

        Calendar now = Calendar.getInstance();
        int curM = now.get(Calendar.MONTH) + 1, curY = now.get(Calendar.YEAR);
        int prevM = curM == 1 ? 12 : curM - 1, prevY = curM == 1 ? curY - 1 : curY;
        List<JSONObject> filtered = new ArrayList<>();
        for (JSONObject p : paymentsAll()) {
            if (!payStudent.isEmpty() && !payStudent.equals(p.optString("studentId"))) continue;
            if (payMonthF.isEmpty() && payYearF.isEmpty()) {
                boolean inCur = p.optInt("month") == curM && p.optInt("year") == curY;
                boolean inPrev = p.optInt("month") == prevM && p.optInt("year") == prevY;
                if (!inCur && !inPrev) continue;
            } else {
                if (!payMonthF.isEmpty() && p.optInt("month") != Integer.parseInt(payMonthF)) continue;
                if (!payYearF.isEmpty() && p.optInt("year") != Integer.parseInt(payYearF)) continue;
            }
            filtered.add(p);
        }
        Collections.sort(filtered, (a, b) -> Long.compare(b.optLong("createdAt"), a.optLong("createdAt")));
        if (filtered.isEmpty()) {
            contentHost.addView(Ui.empty(this, "💳", "কোনো পেমেন্ট নেই", ""));
            return;
        }
        double total = 0;
        for (JSONObject p : filtered) total += p.optDouble("amount", 0);
        LinearLayout summary = Ui.row(this);
        summary.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 8, this));
        summary.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
        summary.addView(Ui.text(this, filtered.size() + "টি পেমেন্ট", 13, Ui.TEXT2, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        summary.addView(Ui.text(this, money(total), 16, Ui.GREEN, true));
        contentHost.addView(summary, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        for (JSONObject p : filtered) contentHost.addView(paymentCard(p, true));
    }

    void paymentForm(String preStudentId, JSONObject existing) {
        openSheet = Ui.sheet(this, "পেমেন্ট যোগ করুন", (body, dialog) -> {
            String[] selStudent = studentPicker(body, "স্টুডেন্ট *", preStudentId, false);
            Calendar now = Calendar.getInstance();
            final int[] selMonth = {now.get(Calendar.MONTH) + 1};
            final int[] selYear = {now.get(Calendar.YEAR)};
            TextView monthPick = Ui.picker(this, MONTHS[selMonth[0] - 1]);
            monthPick.setOnClickListener(v -> Ui.pick(this, "মাস", MONTHS, selMonth[0] - 1, idx -> {
                selMonth[0] = idx + 1;
                monthPick.setText(MONTHS[idx] + "  ▾");
            }));
            body.addView(Ui.field(this, "মাস *", monthPick));
            String[] years = new String[7];
            for (int i = 0; i < 7; i++) years[i] = String.valueOf(selYear[0] - 3 + i);
            TextView yearPick = Ui.picker(this, String.valueOf(selYear[0]));
            yearPick.setOnClickListener(v -> Ui.pick(this, "বছর", years, 3, idx -> {
                selYear[0] = Integer.parseInt(years[idx]);
                yearPick.setText(years[idx] + "  ▾");
            }));
            body.addView(Ui.field(this, "বছর *", yearPick));
            EditText amount = Ui.numberInput(this, "0", "");
            body.addView(Ui.field(this, "পরিমাণ (৳) *", amount));
            final String[] date = {todayStr()};
            body.addView(Ui.field(this, "তারিখ", dateField(date[0], v -> date[0] = v)));
            String[] statusOpts = {"পরিশোধিত", "আংশিক", "বকেয়া"};
            String[] statusVals = {"paid", "partial", "due"};
            final int[] selStatus = {0};
            TextView statusPick = Ui.picker(this, statusOpts[0]);
            statusPick.setOnClickListener(v -> Ui.pick(this, "অবস্থা", statusOpts, selStatus[0], idx -> {
                selStatus[0] = idx;
                statusPick.setText(statusOpts[idx] + "  ▾");
            }));
            body.addView(Ui.field(this, "অবস্থা", statusPick));
            EditText note = Ui.input(this, "নোট (ঐচ্ছিক)", "");
            body.addView(Ui.field(this, "নোট", note));

            sheetFooter(body, dialog, "সংরক্ষণ করুন", () -> {
                if (selStudent[0].isEmpty()) { toast("স্টুডেন্ট বেছে নিন"); return; }
                double amt = parseDouble(amount.getText().toString());
                if (amt <= 0) { toast("সঠিক পরিমাণ দিন"); return; }
                JSONObject p = new JSONObject();
                try {
                    p.put("id", newId("P"));
                    p.put("studentId", selStudent[0]);
                    p.put("amount", amt);
                    p.put("month", selMonth[0]);
                    p.put("year", selYear[0]);
                    p.put("date", date[0]);
                    p.put("status", statusVals[selStatus[0]]);
                    p.put("note", note.getText().toString().trim());
                    p.put("createdAt", System.currentTimeMillis());
                } catch (Exception ignored) {}
                List<JSONObject> all = paymentsAll();
                all.add(p);
                store.set(Store.PAYMENTS, Store.toArray(all));
                String sName = studentName(selStudent[0]);
                logActivity("পেমেন্ট: " + sName + " - ৳" + num(amt));
                // auto-ledger income (website parity)
                if (!"due".equals(statusVals[selStatus[0]])) {
                    JSONObject e = new JSONObject();
                    try {
                        e.put("id", newId("L"));
                        e.put("type", "income");
                        e.put("category", "টিউশনি");
                        e.put("amount", amt);
                        e.put("date", date[0]);
                        e.put("year", Integer.parseInt(date[0].substring(0, 4)));
                        e.put("month", Integer.parseInt(date[0].substring(5, 7)));
                        e.put("note", note.getText().toString().trim().isEmpty()
                                ? "পেমেন্ট - " + MONTHS[selMonth[0] - 1] + " " + selYear[0]
                                : note.getText().toString().trim());
                        e.put("source", sName);
                        e.put("carryKey", "");
                        e.put("createdAt", System.currentTimeMillis());
                    } catch (Exception ignored) {}
                    List<JSONObject> led = ledgerAll();
                    led.add(e);
                    store.set(Store.LEDGER, Store.toArray(led));
                    logActivity("আয়: টিউশনি — ৳" + num(amt));
                }
                afterChange();
                sync.saveNow(null);
                toast("পেমেন্ট সংরক্ষিত হয়েছে ও আয়-ব্যয়ে যোগ হয়েছে");
                dialog.dismiss();
                render();
            });
        });
    }

    // ================= exams =================

    View examCard(JSONObject e, int rank, boolean showName) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 8, this));
        card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
        if (rank > 0) {
            TextView r = Ui.text(this, String.valueOf(rank), 12, Ui.TEXT2, true);
            r.setGravity(Gravity.CENTER);
            r.setBackground(Ui.round(Ui.BG2, 100, this));
            card.addView(r, Ui.lpMargin(this, Ui.dp(this, 26), Ui.dp(this, 26), 0, 0, 10, 0));
        }
        int pct = e.optInt("percentage", 0);
        int sc = scoreColor(pct);
        LinearLayout score = Ui.col(this);
        score.setGravity(Gravity.CENTER);
        score.setBackground(Ui.round(Ui.alpha(sc, 0.15f), 12, this));
        TextView pctT = Ui.text(this, pct + "%", 14, sc, true);
        pctT.setGravity(Gravity.CENTER);
        score.addView(pctT);
        TextView gradeT = Ui.text(this, e.optString("grade"), 11, sc, true);
        gradeT.setGravity(Gravity.CENTER);
        score.addView(gradeT);
        card.addView(score, Ui.lpMargin(this, Ui.dp(this, 52), Ui.dp(this, 52), 0, 0, 12, 0));
        LinearLayout info = Ui.col(this);
        String title = e.optString("subject")
                + (e.optString("type").isEmpty() ? "" : " (" + e.optString("type") + ")");
        info.addView(Ui.text(this, title, 14, Ui.TEXT, true));
        String meta = (showName ? studentName(e.optString("studentId")) + " • " : "")
                + num(e.optDouble("obtained", 0)) + "/" + num(e.optDouble("total", 0))
                + " নম্বর • " + fmtDate(e.optString("date"));
        info.addView(Ui.text(this, meta, 12, Ui.TEXT2, false));
        if (!e.optString("remarks").isEmpty()) {
            info.addView(Ui.text(this, e.optString("remarks"), 11, Ui.TEXT3, false));
        }
        LinearLayout.LayoutParams ip = Ui.lpMargin(this, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 8, 0);
        ip.weight = 1;
        card.addView(info, ip);
        TextView del = Ui.iconButton(this, "🗑️");
        del.setOnClickListener(v -> Ui.confirm(this, "এই পরীক্ষার ফলাফল মুছে ফেলবেন?", () -> {
            List<JSONObject> all = examsAll();
            all.removeIf(x -> e.optString("id").equals(x.optString("id")));
            saveList(Store.EXAMS, all);
            render();
        }));
        card.addView(del);
        card.setLayoutParams(Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        return card;
    }

    void renderExams() {
        TextView pdf = Ui.smallButton(this, "PDF রিপোর্ট", "ghost");
        pdf.setOnClickListener(v -> exportExamPdf());
        TextView add = Ui.smallButton(this, "+ যোগ করুন", "accent");
        add.setOnClickListener(v -> examForm("", null));
        pageHeader("পরীক্ষার ফলাফল", pdf, add);

        LinearLayout filter = Ui.row(this);
        String[] monthOpts = new String[13];
        monthOpts[0] = "সব মাস";
        System.arraycopy(MONTHS, 0, monthOpts, 1, 12);
        TextView monthPick = Ui.picker(this, examMonthF.isEmpty() ? "সব মাস" : MONTHS[Integer.parseInt(examMonthF) - 1]);
        monthPick.setOnClickListener(v -> Ui.pick(this, "মাস", monthOpts,
                examMonthF.isEmpty() ? 0 : Integer.parseInt(examMonthF), idx -> {
                    examMonthF = idx == 0 ? "" : String.valueOf(idx);
                    render();
                }));
        filter.addView(monthPick, statLp(0));
        int curYear = Calendar.getInstance().get(Calendar.YEAR);
        String[] yearOpts = new String[6];
        yearOpts[0] = "সব বছর";
        for (int i = 0; i < 5; i++) yearOpts[i + 1] = String.valueOf(curYear - 2 + i);
        TextView yearPick = Ui.picker(this, examYearF.isEmpty() ? "সব বছর" : examYearF);
        yearPick.setOnClickListener(v -> Ui.pick(this, "বছর", yearOpts,
                Math.max(0, java.util.Arrays.asList(yearOpts).indexOf(
                        examYearF.isEmpty() ? "সব বছর" : examYearF)), idx -> {
                    examYearF = idx == 0 ? "" : yearOpts[idx];
                    render();
                }));
        filter.addView(yearPick, statLp(6));
        contentHost.addView(filter, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        LinearLayout filter2 = Ui.row(this);
        List<String> names = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        names.add("সব স্টুডেন্ট"); ids.add("");
        for (JSONObject s : activeStudents()) { names.add(s.optString("name")); ids.add(s.optString("id")); }
        TextView stuPick = Ui.picker(this, examStudentF.isEmpty() ? "সব স্টুডেন্ট" : studentName(examStudentF));
        stuPick.setOnClickListener(v -> Ui.pick(this, "স্টুডেন্ট", names.toArray(new String[0]),
                Math.max(0, ids.indexOf(examStudentF)), idx -> { examStudentF = ids.get(idx); render(); }));
        filter2.addView(stuPick, statLp(0));
        List<String> subjects = new ArrayList<>();
        subjects.add("সব বিষয়");
        for (JSONObject e : examsAll()) {
            String sub = e.optString("subject");
            if (!sub.isEmpty() && !subjects.contains(sub)) subjects.add(sub);
        }
        TextView subPick = Ui.picker(this, examSubjectF.isEmpty() ? "সব বিষয়" : examSubjectF);
        subPick.setOnClickListener(v -> Ui.pick(this, "বিষয়", subjects.toArray(new String[0]),
                Math.max(0, subjects.indexOf(examSubjectF.isEmpty() ? "সব বিষয়" : examSubjectF)), idx -> {
                    examSubjectF = idx == 0 ? "" : subjects.get(idx);
                    render();
                }));
        filter2.addView(subPick, statLp(6));
        contentHost.addView(filter2, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));

        List<JSONObject> filtered = new ArrayList<>();
        for (JSONObject e : examsAll()) {
            if (!examStudentF.isEmpty() && !examStudentF.equals(e.optString("studentId"))) continue;
            if (!examSubjectF.isEmpty() && !examSubjectF.equals(e.optString("subject"))) continue;
            String date = e.optString("date");
            if (date.length() >= 7) {
                if (!examMonthF.isEmpty() && Integer.parseInt(date.substring(5, 7)) != Integer.parseInt(examMonthF)) continue;
                if (!examYearF.isEmpty() && Integer.parseInt(date.substring(0, 4)) != Integer.parseInt(examYearF)) continue;
            }
            filtered.add(e);
        }
        Collections.sort(filtered, (a, b) -> b.optString("date").compareTo(a.optString("date")));
        if (filtered.isEmpty()) {
            contentHost.addView(Ui.empty(this, "📝", "কোনো পরীক্ষা নেই", ""));
            return;
        }
        for (int i = 0; i < filtered.size(); i++) {
            contentHost.addView(examCard(filtered.get(i), i + 1, true));
        }
    }

    void examForm(String preStudentId, JSONObject existing) {
        openSheet = Ui.sheet(this, "পরীক্ষার ফলাফল যোগ করুন", (body, dialog) -> {
            String[] selStudent = studentPicker(body, "স্টুডেন্ট *", preStudentId, false);
            EditText subject = Ui.input(this, "বিষয়ের নাম", "");
            body.addView(Ui.field(this, "বিষয় *", subject));
            EditText type = Ui.input(this, "যেমন: মাসিক, টার্মিনাল", "");
            body.addView(Ui.field(this, "পরীক্ষার ধরন", type));
            EditText obtained = Ui.numberInput(this, "0", "");
            body.addView(Ui.field(this, "প্রাপ্ত নম্বর *", obtained));
            EditText total = Ui.numberInput(this, "100", "100");
            body.addView(Ui.field(this, "মোট নম্বর *", total));
            final String[] date = {todayStr()};
            body.addView(Ui.field(this, "তারিখ", dateField(date[0], v -> date[0] = v)));
            EditText remarks = Ui.input(this, "মন্তব্য (ঐচ্ছিক)", "");
            body.addView(Ui.field(this, "মন্তব্য", remarks));
            sheetFooter(body, dialog, "সংরক্ষণ করুন", () -> {
                if (selStudent[0].isEmpty()) { toast("স্টুডেন্ট বেছে নিন"); return; }
                String sub = subject.getText().toString().trim();
                if (sub.isEmpty()) { toast("বিষয় লিখুন"); return; }
                if (obtained.getText().toString().trim().isEmpty()) { toast("প্রাপ্ত নম্বর দিন"); return; }
                double obt = parseDouble(obtained.getText().toString());
                double tot = parseDouble(total.getText().toString());
                if (tot <= 0) tot = 100;
                int pct = (int) Math.round(obt / tot * 100);
                JSONObject e = new JSONObject();
                try {
                    e.put("id", newId("E"));
                    e.put("studentId", selStudent[0]);
                    e.put("subject", sub);
                    e.put("type", type.getText().toString().trim());
                    e.put("date", date[0]);
                    e.put("obtained", obt);
                    e.put("total", tot);
                    e.put("percentage", pct);
                    e.put("grade", grade(pct));
                    e.put("remarks", remarks.getText().toString().trim());
                    e.put("createdAt", System.currentTimeMillis());
                } catch (Exception ignored) {}
                List<JSONObject> all = examsAll();
                all.add(e);
                store.set(Store.EXAMS, Store.toArray(all));
                logActivity("পরীক্ষা: " + studentName(selStudent[0]) + " - " + sub + " " + pct + "%");
                afterChange();
                toast("পরীক্ষার ফলাফল সংরক্ষিত হয়েছে ✅");
                dialog.dismiss();
                render();
            });
        });
    }

    // ================= routine =================

    void renderRoutine() {
        TextView pdf = Ui.smallButton(this, "PDF", "ghost");
        pdf.setOnClickListener(v -> exportRoutinePdf());
        TextView add = Ui.smallButton(this, "+ যোগ করুন", "accent");
        add.setOnClickListener(v -> routineForm(null, -1));
        pageHeader("সাপ্তাহিক রুটিন", pdf, add);

        List<String> names = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        names.add("সকল স্টুডেন্ট"); ids.add("");
        for (JSONObject s : activeStudents()) { names.add(s.optString("name")); ids.add(s.optString("id")); }
        TextView stuPick = Ui.picker(this, routineStudentF.isEmpty() ? "সকল স্টুডেন্ট" : studentName(routineStudentF));
        stuPick.setOnClickListener(v -> Ui.pick(this, "স্টুডেন্ট", names.toArray(new String[0]),
                Math.max(0, ids.indexOf(routineStudentF)), idx -> { routineStudentF = ids.get(idx); render(); }));
        contentHost.addView(Ui.field(this, "স্টুডেন্ট", stuPick));

        int todayDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1;
        for (int day = 0; day < 7; day++) {
            List<JSONObject> slots = new ArrayList<>();
            for (JSONObject r : routineAll()) {
                if (r.optInt("day", -1) != day) continue;
                JSONObject st = studentById(r.optString("studentId"));
                if (st != null && "archived".equals(st.optString("status"))) continue;
                if (!routineStudentF.isEmpty() && !routineStudentF.equals(r.optString("studentId"))) continue;
                slots.add(r);
            }
            Collections.sort(slots, (a, b) -> a.optString("startTime").compareTo(b.optString("startTime")));
            LinearLayout card = Ui.card(this);
            LinearLayout dh = Ui.row(this);
            dh.addView(Ui.text(this, (day == todayDay ? "📍 " : "") + DAYS[day], 14,
                    day == todayDay ? Ui.ACCENT : Ui.TEXT, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            final int d = day;
            TextView addSlot = Ui.smallButton(this, "+ যোগ", "ghost");
            addSlot.setOnClickListener(v -> routineForm(null, d));
            dh.addView(addSlot);
            card.addView(dh, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
            if (slots.isEmpty()) {
                card.addView(Ui.text(this, "কোনো ক্লাস নেই", 12, Ui.TEXT3, false));
            } else {
                for (JSONObject slot : slots) {
                    int color = parseColor(slot.optString("color"), Ui.ACCENT);
                    LinearLayout row = Ui.col(this);
                    row.setBackground(Ui.round(color, 8, this));
                    row.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
                    row.addView(Ui.text(this, slot.optString("subject"), 13, Color.WHITE, true));
                    String meta = studentName(slot.optString("studentId"));
                    String time = slot.optString("startTime")
                            + (slot.optString("endTime").isEmpty() ? "" : " — " + slot.optString("endTime"));
                    if (!time.isEmpty()) meta += (meta.isEmpty() ? "" : " • ") + time;
                    if (!meta.isEmpty()) row.addView(Ui.text(this, meta, 11, 0xD9FFFFFF, false));
                    row.setClickable(true);
                    row.setOnClickListener(v -> routineOptions(slot));
                    card.addView(row, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
                }
            }
            addCard(card);
        }
    }

    void routineOptions(JSONObject slot) {
        openSheet = Ui.sheet(this, slot.optString("subject"), (body, dialog) -> {
            body.addView(Ui.text(this, DAYS[slot.optInt("day", 0)] + " • "
                    + slot.optString("startTime") + " — " + slot.optString("endTime")
                    + (studentName(slot.optString("studentId")).isEmpty() ? ""
                    : " • " + studentName(slot.optString("studentId"))), 13, Ui.TEXT2, false),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));
            TextView edit = Ui.button(this, "✏️ সম্পাদনা", "accent");
            edit.setOnClickListener(v -> { dialog.dismiss(); routineForm(slot, -1); });
            body.addView(edit, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
            TextView del = Ui.button(this, "🗑️ মুছুন", "red");
            del.setOnClickListener(v -> {
                dialog.dismiss();
                Ui.confirm(this, "এই রুটিন স্লট মুছে ফেলবেন?", () -> {
                    List<JSONObject> all = routineAll();
                    all.removeIf(x -> slot.optString("id").equals(x.optString("id")));
                    saveList(Store.ROUTINE, all);
                    render();
                });
            });
            body.addView(del, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        });
    }

    void routineForm(JSONObject existing, int preDay) {
        openSheet = Ui.sheet(this, existing == null ? "রুটিন যোগ করুন" : "রুটিন সম্পাদনা", (body, dialog) -> {
            final int[] selDay = {existing != null ? existing.optInt("day", 0)
                    : preDay >= 0 ? preDay : Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1};
            TextView dayPick = Ui.picker(this, DAYS[selDay[0]]);
            dayPick.setOnClickListener(v -> Ui.pick(this, "দিন", DAYS, selDay[0], idx -> {
                selDay[0] = idx;
                dayPick.setText(DAYS[idx] + "  ▾");
            }));
            body.addView(Ui.field(this, "দিন *", dayPick));
            final String[] startT = {existing == null ? "" : existing.optString("startTime")};
            final String[] endT = {existing == null ? "" : existing.optString("endTime")};
            body.addView(Ui.field(this, "শুরুর সময় *", timeField(startT[0], v -> startT[0] = v)));
            body.addView(Ui.field(this, "শেষের সময়", timeField(endT[0], v -> endT[0] = v)));
            String[] selStudent = studentPicker(body, "স্টুডেন্ট",
                    existing == null ? "" : existing.optString("studentId"), true);
            EditText subject = Ui.input(this, "বিষয়ের নাম",
                    existing == null ? "" : existing.optString("subject"));
            body.addView(Ui.field(this, "বিষয় *", subject));
            String[] colorNames = {"ইন্ডিগো","বেগুনি","গোলাপি","লাল","কমলা","হলুদ","সবুজ","টিল",
                    "নীল","আকাশি","চুন","গোলাপ","লাভেন্ডার","হালকা নীল","হালকা সবুজ","হালকা হলুদ"};
            String[] colorVals = {"#6366f1","#a855f7","#ec4899","#ef4444","#f97316","#f59e0b",
                    "#22c55e","#14b8a6","#3b82f6","#06b6d4","#84cc16","#fb7185",
                    "#c084fc","#67e8f9","#86efac","#fcd34d"};
            final int[] selColor = {0};
            if (existing != null) {
                for (int i = 0; i < colorVals.length; i++) {
                    if (colorVals[i].equalsIgnoreCase(existing.optString("color"))) selColor[0] = i;
                }
            }
            TextView colorPick = Ui.picker(this, colorNames[selColor[0]]);
            colorPick.setOnClickListener(v -> Ui.pick(this, "রঙ", colorNames, selColor[0], idx -> {
                selColor[0] = idx;
                colorPick.setText(colorNames[idx] + "  ▾");
            }));
            body.addView(Ui.field(this, "রঙ", colorPick));

            sheetFooter(body, dialog, existing == null ? "সংরক্ষণ করুন" : "আপডেট করুন", () -> {
                String sub = subject.getText().toString().trim();
                if (sub.isEmpty()) { toast("বিষয় লিখুন"); return; }
                if (startT[0].isEmpty()) { toast("শুরুর সময় দিন"); return; }
                List<JSONObject> all = routineAll();
                JSONObject slot = existing;
                if (slot == null) {
                    slot = new JSONObject();
                    try {
                        slot.put("id", newId("R"));
                        slot.put("createdAt", System.currentTimeMillis());
                    } catch (Exception ignored) {}
                    all.add(slot);
                } else {
                    for (JSONObject x : all) {
                        if (existing.optString("id").equals(x.optString("id"))) slot = x;
                    }
                }
                try {
                    slot.put("day", selDay[0]);
                    slot.put("startTime", startT[0]);
                    slot.put("endTime", endT[0]);
                    slot.put("studentId", selStudent[0]);
                    slot.put("subject", sub);
                    slot.put("color", colorVals[selColor[0]]);
                } catch (Exception ignored) {}
                saveList(Store.ROUTINE, all);
                toast("রুটিন সংরক্ষিত হয়েছে ✅");
                dialog.dismiss();
                render();
            });
        });
    }

    // ================= reminders =================

    void renderReminders() {
        TextView add = Ui.smallButton(this, "+ যোগ করুন", "accent");
        add.setOnClickListener(v -> reminderForm(null));
        pageHeader("রিমাইন্ডার", add);

        List<JSONObject> all = remindersAll();
        int pendingCount = 0, incompleteCount = 0;
        for (JSONObject r : all) {
            if ("pending".equals(r.optString("status"))) pendingCount++;
            if ("incomplete".equals(r.optString("status"))) incompleteCount++;
        }
        String[][] tabs = {{"pending", "বাকি (" + pendingCount + ")"},
                {"incomplete", "অসম্পূর্ণ (" + incompleteCount + ")"},
                {"done", "সম্পন্ন"}, {"all", "সব"}};
        LinearLayout tabBar = Ui.row(this);
        tabBar.setBackground(Ui.round(Ui.BG2, 8, this));
        tabBar.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        for (String[] t : tabs) {
            TextView chip = Ui.chip(this, t[1], t[0].equals(reminderTab));
            chip.setOnClickListener(v -> { reminderTab = t[0]; render(); });
            tabBar.addView(chip, statLp(2));
        }
        contentHost.addView(tabBar, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));

        List<JSONObject> filtered = new ArrayList<>();
        for (JSONObject r : all) {
            if ("all".equals(reminderTab) || reminderTab.equals(r.optString("status"))) filtered.add(r);
        }
        if ("done".equals(reminderTab) || "incomplete".equals(reminderTab)) {
            Collections.sort(filtered, (a, b) -> {
                int c = b.optString("date").compareTo(a.optString("date"));
                return c != 0 ? c : Long.compare(b.optLong("createdAt"), a.optLong("createdAt"));
            });
        } else {
            Collections.sort(filtered, (a, b) -> a.optString("date").compareTo(b.optString("date")));
        }
        if (filtered.isEmpty()) {
            contentHost.addView(Ui.empty(this, "🔔", "কোনো রিমাইন্ডার নেই", ""));
            return;
        }
        String today = todayStr();
        for (JSONObject r : filtered) {
            String status = r.optString("status");
            boolean done = "done".equals(status);
            LinearLayout card = Ui.row(this);
            card.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 8, this));
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14), Ui.dp(this, 14));
            if (done) card.setAlpha(0.55f);
            View bar = new View(this);
            bar.setBackgroundColor("incomplete".equals(status) ? Ui.ORANGE
                    : priorityColor(r.optString("priority")));
            card.addView(bar, Ui.lpMargin(this, Ui.dp(this, 4), Ui.dp(this, 56), 0, 0, 12, 0));
            LinearLayout info = Ui.col(this);
            TextView title = Ui.text(this, r.optString("title"), 14, Ui.TEXT, true);
            if (done) title.setPaintFlags(title.getPaintFlags()
                    | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            info.addView(title);
            String meta = fmtDate(r.optString("date"));
            if (!r.optString("time").isEmpty()) meta += " " + r.optString("time");
            String sn = studentName(r.optString("studentId"));
            if (!sn.isEmpty()) meta += " • " + sn;
            if (!r.optString("description").isEmpty()) meta += " • " + r.optString("description");
            info.addView(Ui.text(this, meta, 12, Ui.TEXT2, false));
            LinearLayout badges = Ui.row(this);
            if ("pending".equals(status) && r.optString("date").compareTo(today) < 0) {
                badges.addView(Ui.badge(this, "মেয়াদ উত্তীর্ণ", Ui.RED),
                        Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6, 6, 0));
            }
            if ("incomplete".equals(status)) {
                badges.addView(Ui.badge(this, "অসম্পূর্ণ", Ui.YELLOW),
                        Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6, 6, 0));
            }
            String pr = r.optString("priority", "medium");
            badges.addView(Ui.badge(this,
                    "high".equals(pr) ? "জরুরি" : "low".equals(pr) ? "কম" : "মাঝারি",
                    priorityColor(pr)),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6, 0, 0));
            info.addView(badges);
            LinearLayout actions = Ui.row(this);
            if (!done) {
                TextView doneBtn = Ui.smallButton(this, "✓ সম্পন্ন", "green");
                doneBtn.setOnClickListener(v -> { updateReminderStatus(r.optString("id"), "done"); render(); });
                actions.addView(doneBtn, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 6, 0));
            }
            if ("pending".equals(status)) {
                TextView inc = Ui.smallButton(this, "↩ অসম্পূর্ণ", "ghost");
                inc.setTextColor(Ui.ORANGE);
                inc.setOnClickListener(v -> { updateReminderStatus(r.optString("id"), "incomplete"); render(); });
                actions.addView(inc, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 6, 0));
            }
            if ("incomplete".equals(status)) {
                TextView back = Ui.smallButton(this, "↺ বাকিতে", "ghost");
                back.setOnClickListener(v -> { updateReminderStatus(r.optString("id"), "pending"); render(); });
                actions.addView(back, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 6, 0));
            }
            TextView del = Ui.smallButton(this, "🗑️", "ghost");
            del.setOnClickListener(v -> Ui.confirm(this, "এই রিমাইন্ডার মুছে ফেলবেন?", () -> {
                List<JSONObject> allR = remindersAll();
                allR.removeIf(x -> r.optString("id").equals(x.optString("id")));
                saveList(Store.REMINDERS, allR);
                render();
            }));
            actions.addView(del);
            info.addView(actions, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 10, 0, 0));
            LinearLayout.LayoutParams ip = Ui.lp(0, ViewGroup.LayoutParams.WRAP_CONTENT);
            ip.weight = 1;
            card.addView(info, ip);
            contentHost.addView(card, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        }
    }

    void reminderForm(JSONObject existing) {
        openSheet = Ui.sheet(this, "রিমাইন্ডার যোগ করুন", (body, dialog) -> {
            EditText title = Ui.input(this, "শিরোনাম লিখুন", "");
            body.addView(Ui.field(this, "শিরোনাম *", title));
            final String[] date = {todayStr()};
            body.addView(Ui.field(this, "তারিখ", dateField(date[0], v -> date[0] = v)));
            final String[] time = {""};
            body.addView(Ui.field(this, "সময়", timeField("", v -> time[0] = v)));
            String[] prioOpts = {"কম", "মাঝারি", "জরুরি"};
            String[] prioVals = {"low", "medium", "high"};
            final int[] selPrio = {1};
            TextView prioPick = Ui.picker(this, prioOpts[1]);
            prioPick.setOnClickListener(v -> Ui.pick(this, "অগ্রাধিকার", prioOpts, selPrio[0], idx -> {
                selPrio[0] = idx;
                prioPick.setText(prioOpts[idx] + "  ▾");
            }));
            body.addView(Ui.field(this, "অগ্রাধিকার", prioPick));
            String[] selStudent = studentPicker(body, "স্টুডেন্ট", "", true);
            EditText desc = Ui.area(this, "বিবরণ (ঐচ্ছিক)", "");
            body.addView(Ui.field(this, "বিবরণ", desc));
            sheetFooter(body, dialog, "সংরক্ষণ করুন", () -> {
                String t = title.getText().toString().trim();
                if (t.isEmpty()) { toast("শিরোনাম লিখুন"); return; }
                JSONObject r = new JSONObject();
                try {
                    r.put("id", newId("REM"));
                    r.put("title", t);
                    r.put("date", date[0]);
                    r.put("time", time[0]);
                    r.put("studentId", selStudent[0]);
                    r.put("priority", prioVals[selPrio[0]]);
                    r.put("status", "pending");
                    r.put("description", desc.getText().toString().trim());
                    r.put("createdAt", System.currentTimeMillis());
                } catch (Exception ignored) {}
                List<JSONObject> all = remindersAll();
                all.add(r);
                store.set(Store.REMINDERS, Store.toArray(all));
                logActivity("রিমাইন্ডার: " + t);
                afterChange();
                toast("রিমাইন্ডার যোগ হয়েছে ✅");
                dialog.dismiss();
                render();
            });
        });
    }

    // ================= reports =================

    List<int[]> reportRange() {
        List<int[]> out = new ArrayList<>();
        int y = reportFromYear, m = reportFromMonth;
        for (int i = 0; i < 60; i++) {
            out.add(new int[]{y, m});
            if (y == reportToYear && m == reportToMonth) break;
            m++;
            if (m > 12) { m = 1; y++; }
            if (y > reportToYear || (y == reportToYear && m > reportToMonth)) {
                out.clear();
                out.add(new int[]{reportYear, reportMonth});
                break;
            }
        }
        return out;
    }

    String rangeLabel() {
        if (reportFromYear == reportToYear && reportFromMonth == reportToMonth) {
            return MONTHS[reportFromMonth - 1] + " " + reportFromYear;
        }
        return MONTHS[reportFromMonth - 1] + " " + reportFromYear + " — "
                + MONTHS[reportToMonth - 1] + " " + reportToYear;
    }

    View monthYearPickers(int month, int year, java.util.function.BiConsumer<Integer, Integer> cb) {
        LinearLayout row = Ui.row(this);
        final int[] sel = {month, year};
        TextView mp = Ui.picker(this, MONTHS[month - 1]);
        mp.setOnClickListener(v -> Ui.pick(this, "মাস", MONTHS, sel[0] - 1, idx -> {
            sel[0] = idx + 1;
            mp.setText(MONTHS[idx] + "  ▾");
            cb.accept(sel[0], sel[1]);
        }));
        row.addView(mp, statLp(0));
        int curYear = Calendar.getInstance().get(Calendar.YEAR);
        String[] years = new String[9];
        for (int i = 0; i < 9; i++) years[i] = String.valueOf(curYear - 5 + i);
        TextView yp = Ui.picker(this, String.valueOf(year));
        yp.setOnClickListener(v -> Ui.pick(this, "বছর", years,
                Math.max(0, java.util.Arrays.asList(years).indexOf(String.valueOf(sel[1]))), idx -> {
                    sel[1] = Integer.parseInt(years[idx]);
                    yp.setText(years[idx] + "  ▾");
                    cb.accept(sel[0], sel[1]);
                }));
        row.addView(yp, statLp(8));
        return row;
    }

    double paidFor(String studentId, int year, int month) {
        double sum = 0;
        for (JSONObject p : paymentsAll()) {
            if (studentId.equals(p.optString("studentId"))
                    && p.optInt("year") == year && p.optInt("month") == month) {
                sum += p.optDouble("amount", 0);
            }
        }
        return sum;
    }

    void renderReports() {
        pageHeader("রিপোর্ট");
        LinearLayout card = Ui.card(this);
        card.addView(Ui.sectionTitle(this, "📊 মাসিক প্রতিবেদন"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        card.addView(monthYearPickers(reportMonth, reportYear, (m, y) -> {
            reportMonth = m; reportYear = y; render();
        }), Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));
        List<JSONObject> act = activeStudents();
        if (act.isEmpty()) {
            card.addView(Ui.text(this, "কোনো সক্রিয় স্টুডেন্ট নেই", 13, Ui.TEXT2, false));
        }
        for (JSONObject s : act) {
            JSONObject sum = attSummary(s.optString("id"), reportYear, reportMonth);
            double fee = s.optDouble("monthlyFee", 0);
            double paid = paidFor(s.optString("id"), reportYear, reportMonth);
            double due = Math.max(0, fee - paid);
            LinearLayout row = Ui.col(this);
            row.setBackground(Ui.roundStroke(Ui.BG2, Ui.BORDER, 8, this));
            row.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 10));
            LinearLayout hr = Ui.row(this);
            hr.addView(Ui.text(this, s.optString("name"), 14, Ui.TEXT, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            hr.addView(Ui.text(this, sum.optInt("percentage") + "%", 14,
                    sum.optInt("percentage") >= 75 ? Ui.GREEN
                            : sum.optInt("percentage") >= 50 ? Ui.YELLOW : Ui.RED, true));
            row.addView(hr);
            String meta = "সাপ্তাহিক ক্লাস: " + (s.optInt("scheduledDaysPerMonth", 0) > 0
                    ? s.optInt("scheduledDaysPerMonth") : "—")
                    + " • উপস্থিত " + sum.optInt("present")
                    + " • অনুপস্থিত " + sum.optInt("absent")
                    + " • বন্ধ " + sum.optInt("off");
            row.addView(Ui.text(this, meta, 12, Ui.TEXT2, false),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 2));
            LinearLayout pr = Ui.row(this);
            pr.addView(Ui.text(this, "পরিশোধিত: " + money(paid), 12, Ui.GREEN, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            pr.addView(Ui.text(this, "বকেয়া: " + money(due), 12, due > 0 ? Ui.RED : Ui.TEXT2, true));
            row.addView(pr);
            card.addView(row, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        }
        addCard(card);

        LinearLayout pdfCard = Ui.card(this);
        pdfCard.addView(Ui.sectionTitle(this, "📄 PDF রিপোর্ট"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        pdfCard.addView(Ui.label(this, "শুরু"), Ui.lpMargin(this,
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
        pdfCard.addView(monthYearPickers(reportFromMonth, reportFromYear, (m, y) -> {
            reportFromMonth = m; reportFromYear = y; render();
        }), Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
        pdfCard.addView(Ui.label(this, "শেষ"), Ui.lpMargin(this,
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
        pdfCard.addView(monthYearPickers(reportToMonth, reportToYear, (m, y) -> {
            reportToMonth = m; reportToYear = y; render();
        }), Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
        pdfCard.addView(Ui.text(this, "📅 " + rangeLabel(), 13, Ui.ACCENT2, true),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 14));
        String[][] btns = {
                {"✅ হাজিরা প্রতিবেদন (PDF)", "attendance"},
                {"👨‍🎓 একক স্টুডেন্ট হাজিরা (PDF)", "single"},
                {"💳 পেমেন্ট প্রতিবেদন (PDF)", "payment"},
                {"📊 স্টুডেন্ট সারাংশ (PDF)", "summary"},
        };
        for (String[] b : btns) {
            TextView btn = Ui.button(this, b[0], "ghost");
            btn.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            btn.setOnClickListener(v -> {
                if ("single".equals(b[1])) singleAttendancePdfForm();
                else exportRangePdf(b[1]);
            });
            pdfCard.addView(btn, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        }
        addCard(pdfCard);

        LinearLayout backup = Ui.card(this);
        backup.addView(Ui.sectionTitle(this, "💾 ব্যাকআপ / রিস্টোর"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        TextView exp = Ui.button(this, "⬇️ ব্যাকআপ ডাউনলোড (JSON)", "accent");
        exp.setOnClickListener(v -> exportBackup());
        backup.addView(exp, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        TextView imp = Ui.button(this, "⬆️ ব্যাকআপ রিস্টোর (JSON)", "ghost");
        imp.setOnClickListener(v -> importBackup());
        backup.addView(imp, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(backup);
    }

    void singleAttendancePdfForm() {
        openSheet = Ui.sheet(this, "একক স্টুডেন্ট হাজিরা", (body, dialog) -> {
            String[] selStudent = studentPicker(body, "স্টুডেন্ট *", "", false, true);
            final int[] sel = {reportMonth, reportYear};
            body.addView(Ui.field(this, "মাস / বছর",
                    monthYearPickers(sel[0], sel[1], (m, y) -> { sel[0] = m; sel[1] = y; })));
            sheetFooter(body, dialog, "PDF তৈরি করুন", () -> {
                if (selStudent[0].isEmpty()) { toast("স্টুডেন্ট বেছে নিন"); return; }
                dialog.dismiss();
                exportSingleAttendancePdf(selStudent[0], sel[1], sel[0]);
            });
        });
    }

    // ================= archive =================

    void renderArchive() {
        pageHeader("আর্কাইভ");
        List<JSONObject> arch = archivedStudents();
        if (arch.isEmpty()) {
            contentHost.addView(Ui.empty(this, "📦", "আর্কাইভ খালি", "কোনো আর্কাইভ করা স্টুডেন্ট নেই"));
            return;
        }
        for (JSONObject s : arch) contentHost.addView(studentCard(s, true));
    }

    // ================= notes =================

    void renderNotes() {
        TextView add = Ui.smallButton(this, "+ যোগ করুন", "accent");
        add.setOnClickListener(v -> noteForm(null, ""));
        pageHeader("নোটস", add);
        contentHost.addView(monthYearPickers(notesMonth, notesYear, (m, y) -> {
            notesMonth = m; notesYear = y; render();
        }), Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        List<String> names = new ArrayList<>();
        List<String> ids = new ArrayList<>();
        names.add("সব স্টুডেন্ট"); ids.add("");
        for (JSONObject s : activeStudents()) { names.add(s.optString("name")); ids.add(s.optString("id")); }
        TextView stuPick = Ui.picker(this, notesStudentF.isEmpty() ? "সব স্টুডেন্ট" : studentName(notesStudentF));
        stuPick.setOnClickListener(v -> Ui.pick(this, "স্টুডেন্ট", names.toArray(new String[0]),
                Math.max(0, ids.indexOf(notesStudentF)), idx -> { notesStudentF = ids.get(idx); render(); }));
        contentHost.addView(stuPick, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));

        String prefix = String.format(Locale.US, "%04d-%02d", notesYear, notesMonth);
        List<JSONObject> filtered = new ArrayList<>();
        for (JSONObject n : notesAll()) {
            String date = n.optString("date");
            if (!date.isEmpty() && !date.startsWith(prefix)) continue;
            if (!notesStudentF.isEmpty() && !notesStudentF.equals(n.optString("studentId"))) continue;
            filtered.add(n);
        }
        Collections.sort(filtered, (a, b) -> {
            int c = b.optString("date").compareTo(a.optString("date"));
            return c != 0 ? c : Long.compare(b.optLong("createdAt"), a.optLong("createdAt"));
        });
        if (filtered.isEmpty()) {
            contentHost.addView(Ui.empty(this, "🗒️", "কোনো নোট নেই", ""));
            return;
        }
        for (JSONObject n : filtered) {
            LinearLayout card = Ui.card(this);
            LinearLayout hr = Ui.row(this);
            hr.addView(Ui.text(this, n.optString("title").isEmpty() ? "নোট" : n.optString("title"),
                    15, Ui.TEXT, true),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            TextView edit = Ui.iconButton(this, "✏️");
            edit.setOnClickListener(v -> noteForm(n, ""));
            hr.addView(edit, Ui.lpMargin(this, Ui.dp(this, 36), Ui.dp(this, 36), 0, 0, 6, 0));
            TextView del = Ui.iconButton(this, "🗑️");
            del.setOnClickListener(v -> Ui.confirm(this, "এই নোট মুছে ফেলবেন?", () -> {
                List<JSONObject> all = notesAll();
                all.removeIf(x -> n.optString("id").equals(x.optString("id")));
                saveList(Store.NOTES, all);
                render();
            }));
            hr.addView(del, Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)));
            card.addView(hr, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
            card.addView(Ui.text(this, n.optString("content"), 13, Ui.TEXT2, false),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
            LinearLayout meta = Ui.row(this);
            meta.addView(Ui.text(this, fmtDate(n.optString("date")), 12, Ui.TEXT3, false));
            String sn = studentName(n.optString("studentId"));
            if (!sn.isEmpty()) {
                meta.addView(Ui.badge(this, sn, avatarColor(sn)),
                        Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                                ViewGroup.LayoutParams.WRAP_CONTENT, 8, 0, 0, 0));
            }
            card.addView(meta);
            addCard(card);
        }
    }

    void noteForm(JSONObject existing, String preStudentId) {
        openSheet = Ui.sheet(this, existing == null ? "নোট যোগ করুন" : "নোট সম্পাদনা", (body, dialog) -> {
            String[] selStudent = studentPicker(body, "স্টুডেন্ট",
                    existing == null ? preStudentId : existing.optString("studentId"), true);
            EditText title = Ui.input(this, "শিরোনাম (ঐচ্ছিক)",
                    existing == null ? "" : existing.optString("title"));
            body.addView(Ui.field(this, "শিরোনাম", title));
            final String[] date = {existing == null || existing.optString("date").isEmpty()
                    ? todayStr() : existing.optString("date")};
            body.addView(Ui.field(this, "তারিখ *", dateField(date[0], v -> date[0] = v)));
            EditText content = Ui.area(this, "নোট লিখুন...",
                    existing == null ? "" : existing.optString("content"));
            body.addView(Ui.field(this, "নোট *", content));
            sheetFooter(body, dialog, existing == null ? "সংরক্ষণ করুন" : "আপডেট করুন", () -> {
                String text = content.getText().toString().trim();
                if (text.isEmpty()) { toast("নোট লিখুন"); return; }
                List<JSONObject> all = notesAll();
                JSONObject note = existing;
                if (note == null) {
                    note = new JSONObject();
                    try {
                        note.put("id", newId("N"));
                        note.put("createdAt", System.currentTimeMillis());
                    } catch (Exception ignored) {}
                    all.add(note);
                } else {
                    for (JSONObject x : all) {
                        if (existing.optString("id").equals(x.optString("id"))) note = x;
                    }
                }
                try {
                    note.put("studentId", selStudent[0]);
                    note.put("title", title.getText().toString().trim());
                    note.put("content", text);
                    note.put("date", date[0]);
                } catch (Exception ignored) {}
                saveList(Store.NOTES, all);
                toast("নোট সংরক্ষিত হয়েছে ✅");
                dialog.dismiss();
                render();
            });
        });
    }

    // ================= ledger =================

    void ensureCarryOver() {
        if (ledgerMonth < 1) return;
        int prevM = ledgerMonth == 1 ? 12 : ledgerMonth - 1;
        int prevY = ledgerMonth == 1 ? ledgerYear - 1 : ledgerYear;
        String carryKey = "carry_" + prevM + "_" + prevY + "_to_" + ledgerMonth + "_" + ledgerYear;
        List<JSONObject> all = ledgerAll();
        double prevSavings = 0;
        for (JSONObject e : all) {
            if (carryKey.equals(e.optString("carryKey"))) return;
            if (e.optInt("year") == prevY && e.optInt("month") == prevM) {
                if ("income".equals(e.optString("type"))) prevSavings += e.optDouble("amount", 0);
                else prevSavings -= e.optDouble("amount", 0);
            }
        }
        if (prevSavings == 0) return;
        boolean income = prevSavings > 0;
        JSONObject e = new JSONObject();
        try {
            e.put("id", newId("L"));
            e.put("type", income ? "income" : "expense");
            e.put("category", income ? "গত মাসের সাশ্রয়" : "গত মাসের ঘাটতি");
            e.put("amount", Math.abs(prevSavings));
            e.put("date", String.format(Locale.US, "%04d-%02d-01", ledgerYear, ledgerMonth));
            e.put("year", ledgerYear);
            e.put("month", ledgerMonth);
            e.put("note", "গত মাস (" + MONTHS[prevM - 1] + " " + prevY + ") সাশ্রয় ছিলো "
                    + money(Math.abs(prevSavings)));
            e.put("source", MONTHS[prevM - 1] + " " + prevY);
            e.put("carryKey", carryKey);
            e.put("createdAt", System.currentTimeMillis());
        } catch (Exception ignored) {}
        all.add(e);
        store.set(Store.LEDGER, Store.toArray(all));
        logActivity((income ? "আয়: " : "ব্যয়: ") + e.optString("category")
                + " — ৳" + num(Math.abs(prevSavings)));
        afterChange();
    }

    void renderLedger() {
        ensureCarryOver();
        TextView pdf = Ui.smallButton(this, "PDF", "ghost");
        pdf.setOnClickListener(v -> exportLedgerPdf());
        TextView add = Ui.smallButton(this, "+ যোগ করুন", "accent");
        add.setOnClickListener(v -> ledgerForm(null, "income"));
        pageHeader("আয়-ব্যয়", pdf, add);

        LinearLayout filter = Ui.row(this);
        String[] monthOpts = new String[13];
        monthOpts[0] = "সব মাস";
        System.arraycopy(MONTHS, 0, monthOpts, 1, 12);
        TextView monthPick = Ui.picker(this, ledgerMonth == 0 ? "সব মাস" : MONTHS[ledgerMonth - 1]);
        monthPick.setOnClickListener(v -> Ui.pick(this, "মাস", monthOpts, ledgerMonth, idx -> {
            ledgerMonth = idx;
            render();
        }));
        filter.addView(monthPick, statLp(0));
        int curYear = Calendar.getInstance().get(Calendar.YEAR);
        String[] years = new String[5];
        for (int i = 0; i < 5; i++) years[i] = String.valueOf(curYear - 2 + i);
        TextView yearPick = Ui.picker(this, String.valueOf(ledgerYear));
        yearPick.setOnClickListener(v -> Ui.pick(this, "বছর", years,
                Math.max(0, java.util.Arrays.asList(years).indexOf(String.valueOf(ledgerYear))), idx -> {
                    ledgerYear = Integer.parseInt(years[idx]);
                    render();
                }));
        filter.addView(yearPick, statLp(8));
        contentHost.addView(filter, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));

        String[][] typeTabs = {{"all", "সব"}, {"income", "আয়"}, {"expense", "ব্যয়"}};
        LinearLayout tabBar = Ui.row(this);
        tabBar.setBackground(Ui.round(Ui.BG2, 8, this));
        tabBar.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        for (String[] t : typeTabs) {
            TextView chip = Ui.chip(this, t[1], t[0].equals(ledgerType));
            chip.setOnClickListener(v -> { ledgerType = t[0]; render(); });
            tabBar.addView(chip, statLp(2));
        }
        contentHost.addView(tabBar, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));

        List<JSONObject> period = new ArrayList<>();
        for (JSONObject e : ledgerAll()) {
            if (e.optInt("year") != ledgerYear) continue;
            if (ledgerMonth > 0 && e.optInt("month") != ledgerMonth) continue;
            period.add(e);
        }
        double income = 0, expense = 0;
        Map<String, Double> incCats = new LinkedHashMap<>();
        Map<String, Double> expCats = new LinkedHashMap<>();
        for (JSONObject e : period) {
            double amt = e.optDouble("amount", 0);
            if ("income".equals(e.optString("type"))) {
                income += amt;
                incCats.merge(e.optString("category"), amt, Double::sum);
            } else {
                expense += amt;
                expCats.merge(e.optString("category"), amt, Double::sum);
            }
        }
        LinearLayout stats = Ui.row(this);
        stats.addView(statCard("📈", money(income), "মোট আয়", Ui.GREEN, Ui.TEAL, null), statLp(0));
        stats.addView(statCard("📉", money(expense), "মোট ব্যয়", Ui.RED, Ui.ORANGE, null), statLp(8));
        double balance = income - expense;
        stats.addView(statCard("💰", money(balance), "সাশ্রয়",
                balance >= 0 ? Ui.ACCENT : Ui.RED, Ui.PURPLE, null), statLp(8));
        contentHost.addView(stats, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 16));

        if (!incCats.isEmpty() || !expCats.isEmpty()) {
            LinearLayout bd = Ui.card(this);
            bd.addView(Ui.sectionTitle(this, "ক্যাটাগরি অনুযায়ী"),
                    Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
            addBreakdown(bd, incCats, Ui.GREEN, "+");
            addBreakdown(bd, expCats, Ui.RED, "−");
            addCard(bd);
        }

        List<JSONObject> entries = new ArrayList<>();
        for (JSONObject e : period) {
            if ("all".equals(ledgerType) || ledgerType.equals(e.optString("type"))) entries.add(e);
        }
        Collections.sort(entries, (a, b) -> {
            int c = b.optString("date").compareTo(a.optString("date"));
            return c != 0 ? c : Long.compare(b.optLong("createdAt"), a.optLong("createdAt"));
        });
        if (entries.isEmpty()) {
            contentHost.addView(Ui.empty(this, "💰", "কোনো এন্ট্রি নেই", ""));
            return;
        }
        for (JSONObject e : entries) {
            boolean inc = "income".equals(e.optString("type"));
            LinearLayout card = Ui.row(this);
            card.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 8, this));
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            TextView icon = Ui.text(this, inc ? "📈" : "📉", 18, Ui.TEXT, false);
            icon.setGravity(Gravity.CENTER);
            icon.setBackground(Ui.round(Ui.alpha(inc ? Ui.GREEN : Ui.RED, 0.15f), 12, this));
            card.addView(icon, Ui.lpMargin(this, Ui.dp(this, 42), Ui.dp(this, 42), 0, 0, 12, 0));
            LinearLayout info = Ui.col(this);
            info.addView(Ui.text(this, e.optString("category"), 14, Ui.TEXT, true));
            String meta = fmtDate(e.optString("date"));
            String srcNote = !e.optString("source").isEmpty() ? e.optString("source")
                    : e.optString("note");
            if (!srcNote.isEmpty()) meta += " • " + srcNote;
            if (!e.optString("source").isEmpty() && !e.optString("note").isEmpty()) {
                meta += " • " + e.optString("note");
            }
            info.addView(Ui.text(this, meta, 12, Ui.TEXT2, false));
            LinearLayout.LayoutParams ip = Ui.lpMargin(this, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 8, 0);
            ip.weight = 1;
            card.addView(info, ip);
            LinearLayout right = Ui.col(this);
            right.setGravity(Gravity.END);
            right.addView(Ui.text(this, (inc ? "+" : "−") + money(e.optDouble("amount", 0)),
                    15, inc ? Ui.GREEN : Ui.RED, true));
            LinearLayout acts = Ui.row(this);
            TextView edit = Ui.iconButton(this, "✏️");
            edit.setOnClickListener(v -> ledgerForm(e, e.optString("type", "income")));
            acts.addView(edit, Ui.lp(Ui.dp(this, 34), Ui.dp(this, 34)));
            TextView del = Ui.iconButton(this, "🗑️");
            del.setOnClickListener(v -> Ui.confirm(this, "এই এন্ট্রি মুছে ফেলবেন?", () -> {
                List<JSONObject> all = ledgerAll();
                all.removeIf(x -> e.optString("id").equals(x.optString("id")));
                saveList(Store.LEDGER, all);
                render();
            }));
            acts.addView(del, Ui.lp(Ui.dp(this, 34), Ui.dp(this, 34)));
            right.addView(acts, Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 0));
            card.addView(right);
            contentHost.addView(card, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        }
    }

    void addBreakdown(LinearLayout parent, Map<String, Double> cats, int color, String sign) {
        List<Map.Entry<String, Double>> list = new ArrayList<>(cats.entrySet());
        list.sort((a, b) -> Double.compare(b.getValue(), a.getValue()));
        for (Map.Entry<String, Double> en : list) {
            LinearLayout row = Ui.row(this);
            row.addView(Ui.text(this, en.getKey(), 13, Ui.TEXT2, false),
                    new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
            row.addView(Ui.text(this, sign + money(en.getValue()), 13, color, true));
            parent.addView(row, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
        }
    }

    void ledgerForm(JSONObject existing, String preType) {
        openSheet = Ui.sheet(this, existing == null ? "এন্ট্রি যোগ করুন" : "এন্ট্রি সম্পাদনা", (body, dialog) -> {
            final String[] selType = {existing == null ? preType : existing.optString("type", "income")};
            final String[] selCat = {existing == null ? "" : existing.optString("category")};
            LinearLayout typeRow = Ui.row(this);
            TextView incBtn = Ui.chip(this, "📈 আয়", "income".equals(selType[0]));
            TextView expBtn = Ui.chip(this, "📉 ব্যয়", "expense".equals(selType[0]));
            TextView catPick = Ui.picker(this, selCat[0].isEmpty() ? "বাছুন" : selCat[0]);
            Runnable refreshCats = () -> {
                String[] cats = "income".equals(selType[0]) ? INCOME_CATS : EXPENSE_CATS;
                boolean found = false;
                for (String c : cats) if (c.equals(selCat[0])) found = true;
                if (!found) selCat[0] = cats[0];
                catPick.setText(selCat[0] + "  ▾");
            };
            incBtn.setOnClickListener(v -> {
                selType[0] = "income";
                incBtn.setBackground(Ui.round(Ui.ACCENT, 8, this));
                incBtn.setTextColor(Color.WHITE);
                expBtn.setBackground(Ui.round(Ui.BG3, 8, this));
                expBtn.setTextColor(Ui.TEXT2);
                refreshCats.run();
            });
            expBtn.setOnClickListener(v -> {
                selType[0] = "expense";
                expBtn.setBackground(Ui.round(Ui.ACCENT, 8, this));
                expBtn.setTextColor(Color.WHITE);
                incBtn.setBackground(Ui.round(Ui.BG3, 8, this));
                incBtn.setTextColor(Ui.TEXT2);
                refreshCats.run();
            });
            typeRow.addView(incBtn, statLp(0));
            typeRow.addView(expBtn, statLp(8));
            body.addView(Ui.field(this, "ধরন *", typeRow));
            catPick.setOnClickListener(v -> {
                String[] base = "income".equals(selType[0]) ? INCOME_CATS : EXPENSE_CATS;
                List<String> opts = new ArrayList<>(java.util.Arrays.asList(base));
                if (!selCat[0].isEmpty() && !opts.contains(selCat[0])) opts.add(0, selCat[0]);
                Ui.pick(this, "ক্যাটাগরি", opts.toArray(new String[0]),
                        Math.max(0, opts.indexOf(selCat[0])), idx -> {
                            selCat[0] = opts.get(idx);
                            catPick.setText(selCat[0] + "  ▾");
                        });
            });
            body.addView(Ui.field(this, "ক্যাটাগরি *", catPick));
            refreshCats.run();
            EditText amount = Ui.numberInput(this, "0",
                    existing == null ? "" : num(existing.optDouble("amount", 0)));
            body.addView(Ui.field(this, "পরিমাণ (৳) *", amount));
            final String[] date = {existing == null || existing.optString("date").isEmpty()
                    ? todayStr() : existing.optString("date")};
            body.addView(Ui.field(this, "তারিখ *", dateField(date[0], v -> date[0] = v)));
            EditText source = Ui.input(this, "উৎস / খাত",
                    existing == null ? "" : existing.optString("source"));
            body.addView(Ui.field(this, "উৎস / খাত", source));
            EditText note = Ui.input(this, "নোট (ঐচ্ছিক)",
                    existing == null ? "" : existing.optString("note"));
            body.addView(Ui.field(this, "নোট", note));
            sheetFooter(body, dialog, existing == null ? "সংরক্ষণ করুন" : "আপডেট করুন", () -> {
                double amt = parseDouble(amount.getText().toString());
                if (selCat[0].isEmpty()) { toast("ক্যাটাগরি বেছে নিন"); return; }
                if (amt <= 0) { toast("সঠিক পরিমাণ দিন"); return; }
                List<JSONObject> all = ledgerAll();
                JSONObject e = existing;
                if (e == null) {
                    e = new JSONObject();
                    try {
                        e.put("id", newId("L"));
                        e.put("carryKey", "");
                        e.put("createdAt", System.currentTimeMillis());
                    } catch (Exception ignored) {}
                    all.add(e);
                } else {
                    for (JSONObject x : all) {
                        if (existing.optString("id").equals(x.optString("id"))) e = x;
                    }
                }
                try {
                    e.put("type", selType[0]);
                    e.put("category", selCat[0]);
                    e.put("amount", amt);
                    e.put("date", date[0]);
                    e.put("year", Integer.parseInt(date[0].substring(0, 4)));
                    e.put("month", Integer.parseInt(date[0].substring(5, 7)));
                    e.put("source", source.getText().toString().trim());
                    e.put("note", note.getText().toString().trim());
                } catch (Exception ignored) {}
                store.set(Store.LEDGER, Store.toArray(all));
                if (existing == null) {
                    logActivity(("income".equals(selType[0]) ? "আয়: " : "ব্যয়: ")
                            + selCat[0] + " — ৳" + num(amt));
                }
                afterChange();
                toast("সংরক্ষিত হয়েছে ✅");
                dialog.dismiss();
                render();
            });
        });
    }

    // ================= contacts =================

    void renderContacts() {
        TextView add = Ui.smallButton(this, "+ যোগ করুন", "accent");
        add.setOnClickListener(v -> contactForm(null, ""));
        pageHeader("নম্বর ডাইরেক্টরি", add);
        EditText search = Ui.input(this, "নাম বা নম্বর খুঁজুন...", contactSearch);
        search.setInputType(InputType.TYPE_CLASS_TEXT);
        contentHost.addView(search, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        LinearLayout listHost = Ui.col(this);
        contentHost.addView(listHost);
        Runnable fill = () -> fillContacts(listHost);
        fill.run();
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                contactSearch = s.toString();
                fill.run();
            }
            @Override public void afterTextChanged(Editable s) {}
        });
    }

    void fillContacts(LinearLayout host) {
        host.removeAllViews();
        String q = contactSearch.trim().toLowerCase(Locale.ROOT);
        String qDigits = normalizePhone(contactSearch);
        List<JSONObject> filtered = new ArrayList<>();
        for (JSONObject c : contactsAll()) {
            if (q.isEmpty()
                    || (!qDigits.isEmpty() && normalizePhone(c.optString("phone")).contains(qDigits))
                    || c.optString("name").toLowerCase(Locale.ROOT).contains(q)
                    || c.optString("note").toLowerCase(Locale.ROOT).contains(q)) {
                filtered.add(c);
            }
        }
        Collections.sort(filtered, (a, b) -> {
            int cmp = a.optString("name").compareTo(b.optString("name"));
            return cmp != 0 ? cmp : Long.compare(b.optLong("createdAt"), a.optLong("createdAt"));
        });
        host.addView(Ui.text(this, q.isEmpty()
                ? "মোট " + filtered.size() + " টি নম্বর"
                : filtered.size() + " টি ফলাফল", 12, Ui.TEXT2, false),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 10));
        if (filtered.isEmpty()) {
            host.addView(Ui.empty(this, "📇", "কোনো নম্বর পাওয়া যায়নি", ""));
            if (!qDigits.isEmpty() && qDigits.length() >= 6) {
                TextView addNew = Ui.button(this, "+ " + contactSearch.trim() + " নম্বরটি যোগ করুন", "accent");
                addNew.setOnClickListener(v -> contactForm(null, contactSearch.trim()));
                host.addView(addNew, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 12, 0, 0));
            }
            return;
        }
        for (JSONObject c : filtered) {
            LinearLayout card = Ui.row(this);
            card.setBackground(Ui.roundStroke(Ui.CARD, Ui.BORDER, 14, this));
            card.setPadding(Ui.dp(this, 14), Ui.dp(this, 12), Ui.dp(this, 14), Ui.dp(this, 12));
            card.addView(avatar(c.optString("name").isEmpty() ? "?" : c.optString("name"), 44, 18));
            LinearLayout info = Ui.col(this);
            info.addView(Ui.text(this, c.optString("name").isEmpty() ? c.optString("phone")
                    : c.optString("name"), 15, Ui.TEXT, true));
            String meta = "📞 " + c.optString("phone");
            if (!c.optString("note").isEmpty()) meta += " • " + c.optString("note");
            info.addView(Ui.text(this, meta, 12, Ui.TEXT2, false));
            LinearLayout.LayoutParams ip = Ui.lpMargin(this, 0, ViewGroup.LayoutParams.WRAP_CONTENT, 12, 0, 8, 0);
            ip.weight = 1;
            card.addView(info, ip);
            TextView call = Ui.iconButton(this, "📞");
            call.setOnClickListener(v -> {
                try {
                    startActivity(new Intent(Intent.ACTION_DIAL,
                            Uri.parse("tel:" + c.optString("phone"))));
                } catch (ActivityNotFoundException e) {
                    toast("কল করা যায়নি");
                }
            });
            card.addView(call, Ui.lpMargin(this, Ui.dp(this, 38), Ui.dp(this, 38), 0, 0, 6, 0));
            TextView edit = Ui.iconButton(this, "✏️");
            edit.setOnClickListener(v -> contactForm(c, ""));
            card.addView(edit, Ui.lpMargin(this, Ui.dp(this, 38), Ui.dp(this, 38), 0, 0, 6, 0));
            TextView del = Ui.iconButton(this, "🗑️");
            del.setOnClickListener(v -> Ui.confirm(this,
                    "\"" + (c.optString("name").isEmpty() ? c.optString("phone") : c.optString("name"))
                            + "\" মুছে ফেলবেন?", () -> {
                        List<JSONObject> all = contactsAll();
                        all.removeIf(x -> c.optString("id").equals(x.optString("id")));
                        saveList(Store.CONTACTS, all);
                        render();
                    }));
            card.addView(del, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 38)));
            card.setClickable(true);
            card.setOnClickListener(v -> contactForm(c, ""));
            host.addView(card, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        }
    }

    void contactForm(JSONObject existing, String prePhone) {
        openSheet = Ui.sheet(this, existing == null ? "নম্বর যোগ করুন" : "নম্বর সম্পাদনা", (body, dialog) -> {
            EditText phone = Ui.phoneInput(this, "01XXXXXXXXX",
                    existing == null ? prePhone : existing.optString("phone"));
            EditText name = Ui.input(this, "নাম (ঐচ্ছিক)",
                    existing == null ? "" : existing.optString("name"));
            EditText note = Ui.input(this, "নোট (ঐচ্ছিক)",
                    existing == null ? "" : existing.optString("note"));
            final String[] selStudent = {existing == null ? "" : existing.optString("studentId")};
            if (existing == null) {
                List<JSONObject> allS = students();
                List<String> names = new ArrayList<>();
                List<String> ids = new ArrayList<>();
                names.add("কোনো স্টুডেন্ট নয়"); ids.add("");
                for (JSONObject s : allS) {
                    String nm = s.optString("name");
                    if ("archived".equals(s.optString("status"))) nm += " (আর্কাইভ)";
                    names.add(nm);
                    ids.add(s.optString("id"));
                }
                TextView stuPick = Ui.picker(this, "কোনো স্টুডেন্ট নয়");
                stuPick.setOnClickListener(v -> Ui.pick(this, "স্টুডেন্ট",
                        names.toArray(new String[0]), Math.max(0, ids.indexOf(selStudent[0])), idx -> {
                            selStudent[0] = ids.get(idx);
                            stuPick.setText(names.get(idx) + "  ▾");
                            JSONObject s = studentById(selStudent[0]);
                            if (s != null) {
                                name.setText(s.optString("name"));
                                String ph = !s.optString("phone").trim().isEmpty()
                                        ? s.optString("phone") : s.optString("guardianPhone");
                                phone.setText(ph.replaceAll("[\\s-]", ""));
                            }
                        }));
                body.addView(Ui.field(this, "স্টুডেন্ট (ঐচ্ছিক)", stuPick));
            }
            body.addView(Ui.field(this, "মোবাইল নম্বর *", phone));
            body.addView(Ui.field(this, "নাম", name));
            body.addView(Ui.field(this, "নোট", note));
            sheetFooter(body, dialog, existing == null ? "সংরক্ষণ করুন" : "আপডেট করুন", () -> {
                String ph = phone.getText().toString().replaceAll("[\\s-]", "").trim();
                if (ph.isEmpty() || normalizePhone(ph).isEmpty()) {
                    toast("সঠিক মোবাইল নম্বর দিন");
                    return;
                }
                String norm = normalizePhone(ph);
                List<JSONObject> all = contactsAll();
                JSONObject duplicate = null;
                for (JSONObject c : all) {
                    if (existing != null && existing.optString("id").equals(c.optString("id"))) continue;
                    if (norm.equals(normalizePhone(c.optString("phone")))) duplicate = c;
                }
                if (duplicate != null && existing != null) {
                    toast("এই নম্বর ইতিমধ্যে আছে");
                    return;
                }
                if (duplicate != null) {
                    final JSONObject dup = duplicate;
                    Ui.confirm(this, "এই নম্বর ইতিমধ্যে আছে ("
                            + (dup.optString("name").isEmpty() ? dup.optString("phone") : dup.optString("name"))
                            + ")। তথ্য আপডেট করবেন?", () -> {
                        try {
                            if (!name.getText().toString().trim().isEmpty()) {
                                dup.put("name", name.getText().toString().trim());
                            }
                            dup.put("note", note.getText().toString().trim());
                            if (!selStudent[0].isEmpty()) dup.put("studentId", selStudent[0]);
                            dup.put("updatedAt", System.currentTimeMillis());
                        } catch (Exception ignored) {}
                        saveList(Store.CONTACTS, all);
                        toast("আপডেট হয়েছে ✅");
                        dialog.dismiss();
                        render();
                    });
                    return;
                }
                JSONObject c = existing;
                if (c == null) {
                    c = new JSONObject();
                    try {
                        c.put("id", newId("C"));
                        c.put("createdAt", System.currentTimeMillis());
                    } catch (Exception ignored) {}
                    all.add(c);
                } else {
                    for (JSONObject x : all) {
                        if (existing.optString("id").equals(x.optString("id"))) c = x;
                    }
                }
                try {
                    c.put("phone", ph);
                    c.put("name", name.getText().toString().trim());
                    c.put("note", note.getText().toString().trim());
                    if (existing == null) c.put("studentId", selStudent[0]);
                    c.put("updatedAt", System.currentTimeMillis());
                } catch (Exception ignored) {}
                saveList(Store.CONTACTS, all);
                toast("সংরক্ষিত হয়েছে ✅");
                dialog.dismiss();
                render();
            });
        });
    }

    // ================= settings =================

    /** Stored settings with website defaults merged in (missing key = default).
     *  Mirrors the fixed website DB.settings.get() so app and site agree. */
    JSONObject settings() {
        JSONObject s = store.obj(Store.SETTINGS);
        try {
            if (!s.has("theme")) s.put("theme", "dark");
            if (!s.has("autoLock")) s.put("autoLock", true);
            if (!s.has("autoLockMinutes")) s.put("autoLockMinutes", 10);
            if (!s.has("notifEnabled")) s.put("notifEnabled", true);
            if (!s.has("notifMorning")) s.put("notifMorning", true);
            if (NotifScheduler.parseTime(s.optString("notifMorningTime")) == null)
                s.put("notifMorningTime", "00:05");
            if (!s.has("notifEvening")) s.put("notifEvening", true);
            if (NotifScheduler.parseTime(s.optString("notifEveningTime")) == null)
                s.put("notifEveningTime", "22:00");
        } catch (Exception ignored) {}
        return s;
    }

    void saveSettings(JSONObject s) {
        store.set(Store.SETTINGS, s);
        afterChange();
    }

    View toggleRow(String label, boolean checked, java.util.function.Consumer<Boolean> cb) {
        LinearLayout row = Ui.row(this);
        row.addView(Ui.text(this, label, 14, Ui.TEXT, false),
                new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        Switch sw = new Switch(this);
        sw.setChecked(checked);
        sw.setOnCheckedChangeListener((b, isChecked) -> cb.accept(isChecked));
        row.addView(sw);
        row.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
        return row;
    }

    void renderSettings() {
        pageHeader("সেটিংস");
        JSONObject s = settings();
        // cronSecret auto-generate on first settings view (website parity)
        if (s.optString("cronSecret").isEmpty()) {
            try {
                byte[] bytes = new byte[12];
                new java.security.SecureRandom().nextBytes(bytes);
                StringBuilder hex = new StringBuilder();
                for (byte b : bytes) hex.append(String.format(Locale.US, "%02x", b));
                s.put("cronSecret", hex.toString());
                saveSettings(s);
            } catch (Exception ignored) {}
        }

        LinearLayout general = Ui.card(this);
        general.addView(Ui.sectionTitle(this, "🎨 থিম ও নিরাপত্তা"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        general.addView(toggleRow("☀️ লাইট থিম", "light".equals(s.optString("theme", "dark")), on -> {
            JSONObject cur = settings();
            try { cur.put("theme", on ? "light" : "dark"); } catch (Exception ignored) {}
            saveSettings(cur);
            applySettingsTheme();
            showApp();
        }));
        general.addView(toggleRow("🔒 অটো লক", !s.has("autoLock") || s.optBoolean("autoLock", true), on -> {
            JSONObject cur = settings();
            try { cur.put("autoLock", on); } catch (Exception ignored) {}
            saveSettings(cur);
            toast("সংরক্ষিত হয়েছে ✅");
        }));
        TextView syncBtn = Ui.button(this, "🔄 এখনই সিঙ্ক করুন", "ghost");
        syncBtn.setOnClickListener(v -> {
            toast("সিঙ্ক হচ্ছে...");
            sync.poll((ok, changed) -> {
                updateSyncDot();
                toast(ok ? "সিঙ্ক সম্পন্ন ✅" : "সিঙ্ক করা যায়নি — ইন্টারনেট চেক করুন");
                if (changed) render();
            });
        });
        general.addView(syncBtn, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 10, 0, 0));
        addCard(general);

        LinearLayout notif = Ui.card(this);
        notif.addView(Ui.sectionTitle(this, "🔔 নোটিফিকেশন"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        boolean permGranted = Build.VERSION.SDK_INT < 33
                || checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                == PackageManager.PERMISSION_GRANTED;
        notif.addView(Ui.text(this, permGranted
                ? "✅ নোটিফিকেশন অনুমতি দেওয়া আছে" : "⚠️ নোটিফিকেশন অনুমতি দেওয়া নেই",
                12, permGranted ? Ui.GREEN : Ui.YELLOW, false),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        notif.addView(toggleRow("নোটিফিকেশন চালু",
                !s.has("notifEnabled") || s.optBoolean("notifEnabled", true), on -> {
                    JSONObject cur = settings();
                    try { cur.put("notifEnabled", on); } catch (Exception ignored) {}
                    saveSettings(cur);
                    if (on && Build.VERSION.SDK_INT >= 33
                            && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)
                            != PackageManager.PERMISSION_GRANTED) {
                        requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4102);
                    }
                    toast("সংরক্ষিত হয়েছে ✅");
                }));
        notif.addView(toggleRow("📚 সকালের রুটিন",
                !s.has("notifMorning") || s.optBoolean("notifMorning", true), on -> {
                    JSONObject cur = settings();
                    try { cur.put("notifMorning", on); } catch (Exception ignored) {}
                    saveSettings(cur);
                    toast("সংরক্ষিত হয়েছে ✅");
                }));
        final String[] morningT = {s.optString("notifMorningTime", "00:05")};
        notif.addView(Ui.field(this, "সময় (রাত ১২টার পর)", timeField(morningT[0], v -> {
            morningT[0] = v;
            JSONObject cur = settings();
            try { cur.put("notifMorningTime", v); } catch (Exception ignored) {}
            saveSettings(cur);
            toast("সংরক্ষিত হয়েছে ✅");
        })));
        notif.addView(toggleRow("✅ সন্ধ্যার হাজিরা",
                !s.has("notifEvening") || s.optBoolean("notifEvening", true), on -> {
                    JSONObject cur = settings();
                    try { cur.put("notifEvening", on); } catch (Exception ignored) {}
                    saveSettings(cur);
                    toast("সংরক্ষিত হয়েছে ✅");
                }));
        final String[] eveningT = {s.optString("notifEveningTime", "22:00")};
        notif.addView(Ui.field(this, "সময়", timeField(eveningT[0], v -> {
            eveningT[0] = v;
            JSONObject cur = settings();
            try { cur.put("notifEveningTime", v); } catch (Exception ignored) {}
            saveSettings(cur);
            toast("সংরক্ষিত হয়েছে ✅");
        })));
        // Exact-alarm status (Android 12+): reminders/class alerts are exact;
        // without it they still arrive, just possibly a few minutes late.
        android.app.AlarmManager am =
                (android.app.AlarmManager) getSystemService(ALARM_SERVICE);
        boolean exactOk = Build.VERSION.SDK_INT < 31 || am == null
                || am.canScheduleExactAlarms();
        notif.addView(Ui.text(this, exactOk
                ? "✅ সঠিক সময়ে নোটিফিকেশন যাবে (exact alarm চালু)"
                : "⚠️ Exact alarm বন্ধ — নোটিফিকেশন কিছুটা দেরিতে আসতে পারে",
                12, exactOk ? Ui.GREEN : Ui.YELLOW, false),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 4));
        notif.addView(Ui.text(this,
                "অ্যাপ বন্ধ থাকলেও নোটিফিকেশন আসবে। ফোনের ব্যাটারি সেভার অ্যাপটিকে "
                + "বন্ধ করে দিলে দেরি হতে পারে — Settings → Apps → টিউটর ম্যানেজমেন্ট "
                + "→ Battery → Unrestricted করে রাখুন।",
                11, Ui.TEXT2, false),
                Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        if (!permGranted || !exactOk) {
            TextView fixBtn = Ui.button(this, "⚙️ নোটিফিকেশন সেটিংস খুলুন", "ghost");
            fixBtn.setOnClickListener(v -> {
                try {
                    if (!exactOk && Build.VERSION.SDK_INT >= 31) {
                        Intent i = new Intent(
                                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                Uri.parse("package:" + getPackageName()));
                        startActivity(i);
                    } else if (Build.VERSION.SDK_INT >= 26) {
                        Intent i = new Intent(
                                android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS);
                        i.putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,
                                getPackageName());
                        startActivity(i);
                    }
                } catch (Exception e) {
                    toast("সেটিংস খোলা যায়নি");
                }
            });
            notif.addView(fixBtn, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        }
        TextView testNotif = Ui.button(this, "🔔 পরীক্ষা করুন", "ghost");
        testNotif.setOnClickListener(v -> {
            v.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            if (!AlarmReceiver.canPost(this)) {
                if (Build.VERSION.SDK_INT >= 33) {
                    requestPermissions(new String[]{
                            Manifest.permission.POST_NOTIFICATIONS}, 4102);
                }
                toast("আগে নোটিফিকেশন অনুমতি দিন, তারপর পরীক্ষা করুন");
                return;
            }
            pushNotifSchedule();
            AlarmReceiver.show(this, 9001, "📚 আজকের ক্লাস রুটিন (পরীক্ষা)",
                    "এটি একটি পরীক্ষামূলক নোটিফিকেশন।", NotifScheduler.CH_ROUTINE);
            ui.postDelayed(() -> AlarmReceiver.show(this, 9002,
                    "✅ হাজিরা ইনপুট রিমাইন্ডার (পরীক্ষা)",
                    "আজকের হাজিরা এখনো ইনপুট করা হয়নি। এখনই ইনপুট করুন।",
                    NotifScheduler.CH_ATTENDANCE), 2500);
            toast("টেস্ট নোটিফিকেশন পাঠানো হয়েছে");
        });
        notif.addView(testNotif, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8, 0, 0));
        addCard(notif);

        renderEmailSettings(s);

        LinearLayout account = Ui.card(this);
        account.addView(Ui.sectionTitle(this, "🔐 অ্যাকাউন্ট"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        TextView pwBtn = Ui.button(this, "🔑 পাসওয়ার্ড পরিবর্তন", "ghost");
        pwBtn.setOnClickListener(v -> changePasswordForm());
        account.addView(pwBtn, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        TextView logoutBtn = Ui.button(this, "⎋ লগ আউট", "ghost");
        logoutBtn.setTextColor(Ui.RED);
        logoutBtn.setOnClickListener(v -> logout());
        account.addView(logoutBtn, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(account);

        LinearLayout data = Ui.card(this);
        data.addView(Ui.sectionTitle(this, "💾 ব্যাকআপ / রিস্টোর"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        TextView exp = Ui.button(this, "⬇️ ব্যাকআপ ডাউনলোড (JSON)", "accent");
        exp.setOnClickListener(v -> exportBackup());
        data.addView(exp, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        TextView imp = Ui.button(this, "⬆️ ব্যাকআপ রিস্টোর (JSON)", "ghost");
        imp.setOnClickListener(v -> importBackup());
        data.addView(imp, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        TextView reset = Ui.button(this, "🗑️ সব ডেটা মুছুন", "red");
        reset.setOnClickListener(v -> Ui.confirm(this,
                "সব ডেটা (অ্যাপ + ওয়েবসাইট) মুছে ফেলবেন? এটি ফেরানো যাবে না।", () -> {
                    sync.wipeServer((ok, changed) -> {
                        store.wipeLocal();
                        store.clearAuth();
                        loggedIn = false;
                        sessionOnly = false;
                        toast(ok ? "সব ডেটা মুছে ফেলা হয়েছে" : "লোকাল ডেটা মুছেছে; সার্ভার মুছতে ইন্টারনেট লাগবে");
                        showLock();
                    });
                }));
        data.addView(reset, Ui.lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        addCard(data);

        TextView stats = Ui.text(this, "মোট স্টুডেন্ট: " + students().size()
                + "  |  মোট হাজিরা: " + attendanceAll().size()
                + "  |  মোট পেমেন্ট: " + paymentsAll().size(), 12, Ui.TEXT2, false);
        stats.setGravity(Gravity.CENTER);
        contentHost.addView(stats, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 4, 0, 0));
        TextView ver = Ui.text(this, "টিউটর ম্যানেজমেন্ট v3.1 • ওয়েবসাইটের সাথে সিঙ্ক", 11, Ui.TEXT3, false);
        ver.setGravity(Gravity.CENTER);
        contentHost.addView(ver, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 6, 0, 0));
    }

    void renderEmailSettings(JSONObject s) {
        LinearLayout email = Ui.card(this);
        email.addView(Ui.sectionTitle(this, "✉️ ইমেইল নোটিফিকেশন"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        final boolean[] emailOn = {s.optBoolean("emailNotifEnabled", false)};
        email.addView(toggleRow("ইমেইল নোটিফিকেশন চালু", emailOn[0], on -> emailOn[0] = on));
        EditText host = Ui.input(this, "smtp.example.com", s.optString("smtpHost"));
        email.addView(Ui.field(this, "SMTP হোস্ট", host));
        EditText port = Ui.numberInput(this, "587", s.optString("smtpPort", "587"));
        email.addView(Ui.field(this, "পোর্ট", port));
        String[] encOpts = {"tls", "ssl", "none"};
        final int[] selEnc = {Math.max(0, java.util.Arrays.asList(encOpts)
                .indexOf(s.optString("smtpEncryption", "tls")))};
        TextView encPick = Ui.picker(this, encOpts[selEnc[0]]);
        encPick.setOnClickListener(v -> Ui.pick(this, "এনক্রিপশন", encOpts, selEnc[0], idx -> {
            selEnc[0] = idx;
            encPick.setText(encOpts[idx] + "  ▾");
        }));
        email.addView(Ui.field(this, "এনক্রিপশন", encPick));
        EditText user = Ui.input(this, "SMTP ইউজারনেম", s.optString("smtpUser"));
        email.addView(Ui.field(this, "SMTP ইউজারনেম", user));
        EditText pass = Ui.input(this, "SMTP পাসওয়ার্ড", s.optString("smtpPass"));
        pass.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        email.addView(Ui.field(this, "SMTP পাসওয়ার্ড", pass));
        EditText fromName = Ui.input(this, "প্রেরকের নাম", s.optString("smtpFromName"));
        email.addView(Ui.field(this, "প্রেরকের নাম", fromName));
        EditText fromEmail = Ui.input(this, "প্রেরকের ইমেইল", s.optString("smtpFromEmail"));
        fromEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        email.addView(Ui.field(this, "প্রেরকের ইমেইল", fromEmail));
        EditText toEmail = Ui.input(this, "নোটিফিকেশন যাবে যে ইমেইলে", s.optString("notifyToEmail"));
        toEmail.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        email.addView(Ui.field(this, "নোটিফিকেশন যাবে যে ইমেইলে", toEmail));
        final boolean[] routineMail = {s.optBoolean("emailRoutineEnabled", false)};
        email.addView(toggleRow("📚 দৈনিক রুটিন ইমেইল", routineMail[0], on -> routineMail[0] = on));
        final String[] routineT = {s.optString("emailRoutineTime", "08:00")};
        email.addView(Ui.field(this, "সময়", timeField(routineT[0], v -> routineT[0] = v)));
        final boolean[] attMail = {s.optBoolean("emailAttendanceEnabled", false)};
        email.addView(toggleRow("✅ রাতের হাজিরা রিপোর্ট", attMail[0], on -> attMail[0] = on));
        final String[] attT = {s.optString("emailAttendanceTime", "23:00")};
        email.addView(Ui.field(this, "সময়", timeField(attT[0], v -> attT[0] = v)));

        java.util.function.Supplier<JSONObject> collect = () -> {
            JSONObject cur = settings();
            try {
                cur.put("emailNotifEnabled", emailOn[0]);
                cur.put("smtpHost", host.getText().toString().trim());
                cur.put("smtpPort", port.getText().toString().trim().isEmpty()
                        ? "587" : port.getText().toString().trim());
                cur.put("smtpEncryption", encOpts[selEnc[0]]);
                cur.put("smtpUser", user.getText().toString().trim());
                cur.put("smtpPass", pass.getText().toString());
                cur.put("smtpFromName", fromName.getText().toString().trim());
                cur.put("smtpFromEmail", fromEmail.getText().toString().trim());
                cur.put("notifyToEmail", toEmail.getText().toString().trim());
                cur.put("emailRoutineEnabled", routineMail[0]);
                cur.put("emailRoutineTime", routineT[0]);
                cur.put("emailAttendanceEnabled", attMail[0]);
                cur.put("emailAttendanceTime", attT[0]);
            } catch (Exception ignored) {}
            return cur;
        };
        TextView save = Ui.button(this, "💾 ইমেইল সেটিংস সংরক্ষণ", "accent");
        save.setOnClickListener(v -> {
            saveSettings(collect.get());
            toast("ইমেইল সেটিংস সংরক্ষিত হয়েছে ✅");
        });
        email.addView(save, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 10, 0, 8));
        TextView testMail = Ui.button(this, "✉️ টেস্ট মেইল পাঠান", "ghost");
        testMail.setOnClickListener(v -> {
            JSONObject cur = collect.get();
            if (cur.optString("smtpHost").isEmpty() || cur.optString("notifyToEmail").isEmpty()) {
                toast("SMTP হোস্ট ও প্রাপকের ইমেইল দিন");
                return;
            }
            toast("টেস্ট মেইল পাঠানো হচ্ছে...");
            sync.apiCall("api/send_test_email.php", cur.toString(), (ok, body) -> {
                boolean success = false;
                String error = "";
                try {
                    JSONObject j = new JSONObject(body == null ? "{}" : body);
                    success = j.optBoolean("success");
                    error = j.optString("error");
                } catch (Exception ignored) {}
                toast(success ? "টেস্ট মেইল পাঠানো হয়েছে ✅"
                        : "টেস্ট মেইল ব্যর্থ" + (error.isEmpty() ? "" : ": " + error));
            });
        });
        email.addView(testMail, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 14));

        String cronUrl = "https://retest.unaux.com/b/api/cron.php?key="
                + settings().optString("cronSecret");
        email.addView(Ui.label(this, "Cron URL (প্রতি মিনিটে হিট করতে হবে)"),
                Ui.lpMargin(this, ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 6));
        TextView urlView = Ui.text(this, cronUrl, 11, Ui.ACCENT2, false);
        urlView.setBackground(Ui.roundStroke(Ui.BG2, Ui.BORDER, 8, this));
        urlView.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        email.addView(urlView, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
        LinearLayout cronBtns = Ui.row(this);
        TextView copy = Ui.smallButton(this, "📋 কপি", "ghost");
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager cm =
                    (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText("cron", cronUrl));
                toast("Cron URL কপি হয়েছে ✅");
            }
        });
        cronBtns.addView(copy, statLp(0));
        TextView regen = Ui.smallButton(this, "🔄 নতুন সিক্রেট", "ghost");
        regen.setOnClickListener(v -> Ui.confirm(this, "নতুন cron সিক্রেট তৈরি করবেন? পুরনো URL কাজ করবে না।", () -> {
            try {
                byte[] bytes = new byte[12];
                new java.security.SecureRandom().nextBytes(bytes);
                StringBuilder hex = new StringBuilder();
                for (byte b : bytes) hex.append(String.format(Locale.US, "%02x", b));
                JSONObject cur = settings();
                cur.put("cronSecret", hex.toString());
                saveSettings(cur);
                toast("নতুন সিক্রেট তৈরি হয়েছে ✅");
                render();
            } catch (Exception ignored) {}
        }));
        cronBtns.addView(regen, statLp(8));
        TextView run = Ui.smallButton(this, "▶️ টেস্ট রান", "ghost");
        run.setOnClickListener(v -> {
            toast("Cron চালানো হচ্ছে...");
            sync.apiCall("api/cron.php?key=" + settings().optString("cronSecret"), null,
                    (ok, body) -> toast(ok ? "Cron রান সম্পন্ন ✅" : "Cron রান ব্যর্থ — ইন্টারনেট চেক করুন"));
        });
        cronBtns.addView(run, statLp(8));
        email.addView(cronBtns, Ui.lpMargin(this, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 0));
        addCard(email);
    }

    void changePasswordForm() {
        openSheet = Ui.sheet(this, "পাসওয়ার্ড পরিবর্তন", (body, dialog) -> {
            EditText current = Ui.input(this, "বর্তমান পাসওয়ার্ড", "");
            current.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            body.addView(Ui.field(this, "বর্তমান পাসওয়ার্ড *", current));
            EditText next = Ui.input(this, "নতুন পাসওয়ার্ড (কমপক্ষে ৪ অক্ষর)", "");
            next.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            body.addView(Ui.field(this, "নতুন পাসওয়ার্ড *", next));
            EditText confirm = Ui.input(this, "নতুন পাসওয়ার্ড আবার লিখুন", "");
            confirm.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
            body.addView(Ui.field(this, "নিশ্চিত করুন *", confirm));
            sheetFooter(body, dialog, "পরিবর্তন করুন", () -> {
                if (!current.getText().toString().equals(store.password())) {
                    toast("বর্তমান পাসওয়ার্ড সঠিক নয়");
                    return;
                }
                String np = next.getText().toString();
                if (np.length() < 4) { toast("নতুন পাসওয়ার্ড কমপক্ষে ৪ অক্ষর হতে হবে"); return; }
                if (!np.equals(confirm.getText().toString())) {
                    toast("নতুন পাসওয়ার্ড মিলছে না");
                    return;
                }
                store.set(Store.PASSWORD, np);
                afterChange();
                toast("পাসওয়ার্ড পরিবর্তন হয়েছে ✅ (ওয়েবসাইটেও প্রযোজ্য)");
                dialog.dismiss();
            });
        });
    }

    // ================= notifications payload =================

    void pushNotifSchedule() {
        try {
            JSONObject payload = new JSONObject();
            payload.put("settings", settings());
            payload.put("students", store.arr(Store.STUDENTS));
            payload.put("routine", store.arr(Store.ROUTINE));
            payload.put("reminders", store.arr(Store.REMINDERS));
            String today = todayStr();
            boolean attToday = false;
            for (JSONObject a : attendanceAll()) {
                if (today.equals(a.optString("date"))) { attToday = true; break; }
            }
            payload.put("attendanceToday", attToday);
            payload.put("attendanceDate", today);
            Calendar now = Calendar.getInstance();
            int m = now.get(Calendar.MONTH) + 1, y = now.get(Calendar.YEAR);
            JSONArray unpaid = new JSONArray();
            for (JSONObject s : activeStudents()) {
                double fee = s.optDouble("monthlyFee", 0);
                if (fee > 0 && paidFor(s.optString("id"), y, m) < fee) {
                    unpaid.put(s.optString("name"));
                }
            }
            payload.put("unpaidThisMonth", unpaid);
            NotifScheduler.update(this, payload.toString());
        } catch (Exception ignored) {}
    }

    // ================= backup export / import =================

    static final int REQ_EXPORT = 5001;
    static final int REQ_IMPORT = 5002;

    void exportBackup() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "tutor_backup_" + todayStr() + ".json");
        try {
            startActivityForResult(intent, REQ_EXPORT);
        } catch (ActivityNotFoundException e) {
            toast("ফাইল সেভ করা যায়নি");
        }
    }

    void importBackup() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        try {
            startActivityForResult(intent, REQ_IMPORT);
        } catch (ActivityNotFoundException e) {
            toast("ফাইল খোলা যায়নি");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (requestCode == REQ_EXPORT) {
            try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                out.write(store.exportBackup().getBytes(StandardCharsets.UTF_8));
                toast("ব্যাকআপ সংরক্ষিত হয়েছে ✅");
            } catch (Exception e) {
                toast("ব্যাকআপ সংরক্ষণ ব্যর্থ");
            }
        } else if (requestCode == REQ_IMPORT) {
            try {
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(
                        getContentResolver().openInputStream(uri), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line).append('\n');
                }
                String json = sb.toString();
                Ui.confirm(this, "বর্তমান সব ডেটা রিপ্লেস হবে। নিশ্চিত?", () -> {
                    if (store.importBackup(json)) {
                        afterChange();
                        applySettingsTheme();
                        toast("ব্যাকআপ রিস্টোর হয়েছে ✅");
                        showApp();
                    } else {
                        toast("ব্যাকআপ ফাইলটি সঠিক নয়");
                    }
                });
            } catch (Exception e) {
                toast("ফাইল পড়া যায়নি");
            }
        }
    }

    // ================= PDF export =================

    void writePdf(String fileName, String title, List<String> lines) {
        new Thread(() -> {
            try {
                android.graphics.pdf.PdfDocument doc = new android.graphics.pdf.PdfDocument();
                android.graphics.Paint titlePaint = new android.graphics.Paint();
                titlePaint.setColor(Color.WHITE);
                titlePaint.setTextSize(20);
                titlePaint.setFakeBoldText(true);
                titlePaint.setAntiAlias(true);
                titlePaint.setTypeface(Ui.font(this, true));
                android.graphics.Paint headPaint = new android.graphics.Paint();
                headPaint.setShader(new android.graphics.LinearGradient(0, 0, 595, 0,
                        0xFF6366F1, 0xFFA855F7, android.graphics.Shader.TileMode.CLAMP));
                android.graphics.Paint bodyPaint = new android.graphics.Paint();
                bodyPaint.setColor(0xFF1A1A2E);
                bodyPaint.setTextSize(12.5f);
                bodyPaint.setAntiAlias(true);
                bodyPaint.setTypeface(Ui.font(this, false));
                android.graphics.Paint boldPaint = new android.graphics.Paint(bodyPaint);
                boldPaint.setFakeBoldText(true);
                boldPaint.setTypeface(Ui.font(this, true));
                android.graphics.Paint footPaint = new android.graphics.Paint();
                footPaint.setColor(0xFF606078);
                footPaint.setTextSize(10);
                footPaint.setAntiAlias(true);

                int pageNum = 1;
                int idx = 0;
                while (true) {
                    android.graphics.pdf.PdfDocument.PageInfo info =
                            new android.graphics.pdf.PdfDocument.PageInfo.Builder(595, 842, pageNum).create();
                    android.graphics.pdf.PdfDocument.Page page = doc.startPage(info);
                    android.graphics.Canvas canvas = page.getCanvas();
                    canvas.drawColor(Color.WHITE);
                    canvas.drawRect(0, 0, 595, 74, headPaint);
                    canvas.drawText(title, 36, 34, titlePaint);
                    android.graphics.Paint subPaint = new android.graphics.Paint();
                    subPaint.setColor(0xD9FFFFFF);
                    subPaint.setTextSize(11);
                    subPaint.setAntiAlias(true);
                    subPaint.setTypeface(Ui.font(this, false));
                    canvas.drawText("টিউটর ম্যানেজমেন্ট • " + fmtDate(todayStr()), 36, 56, subPaint);
                    float y = 104;
                    android.graphics.Paint rowPaint = new android.graphics.Paint();
                    rowPaint.setColor(0xFFF0F0F5);
                    int rowIdx = 0;
                    while (idx < lines.size() && y < 790) {
                        String line = lines.get(idx++);
                        if (line.startsWith("##")) {
                            canvas.drawText(line.substring(2).trim(), 36, y + 8, boldPaint);
                            y += 28;
                            rowIdx = 0;
                        } else if (line.isEmpty()) {
                            y += 12;
                        } else {
                            // wrap long lines to page width, shade alternate rows
                            java.util.List<String> wrapped = new ArrayList<>();
                            String rest = line;
                            while (bodyPaint.measureText(rest) > 523 && rest.length() > 10) {
                                int cut = rest.length();
                                while (cut > 10 && bodyPaint.measureText(
                                        rest.substring(0, cut)) > 523) cut--;
                                int sp = rest.lastIndexOf(' ', cut);
                                if (sp > 10) cut = sp;
                                wrapped.add(rest.substring(0, cut).trim());
                                rest = rest.substring(cut).trim();
                            }
                            wrapped.add(rest);
                            if (rowIdx % 2 == 1) {
                                canvas.drawRect(28, y - 15, 567,
                                        y + 20 * wrapped.size() - 13, rowPaint);
                            }
                            rowIdx++;
                            for (String wl : wrapped) {
                                if (y >= 790) break;
                                canvas.drawText(wl, 36, y, bodyPaint);
                                y += 20;
                            }
                        }
                    }
                    canvas.drawText("পৃষ্ঠা " + pageNum, 36, 818, footPaint);
                    doc.finishPage(page);
                    pageNum++;
                    if (idx >= lines.size()) break;
                }
                Uri uri = saveToDownloads(fileName, "application/pdf", out -> doc.writeTo(out));
                doc.close();
                ui.post(() -> {
                    if (uri != null) {
                        toast("PDF ডাউনলোডে সংরক্ষিত হয়েছে ✅");
                        shareFile(uri, "application/pdf");
                    } else {
                        toast("PDF সংরক্ষণ ব্যর্থ");
                    }
                });
            } catch (Exception e) {
                ui.post(() -> toast("PDF তৈরি ব্যর্থ"));
            }
        }).start();
    }

    interface StreamWriter { void write(OutputStream out) throws Exception; }

    Uri saveToDownloads(String fileName, String mime, StreamWriter writer) {
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                ContentValues values = new ContentValues();
                values.put(MediaStore.Downloads.DISPLAY_NAME, fileName);
                values.put(MediaStore.Downloads.MIME_TYPE, mime);
                values.put(MediaStore.Downloads.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS);
                Uri uri = getContentResolver().insert(
                        MediaStore.Downloads.EXTERNAL_CONTENT_URI, values);
                if (uri == null) return null;
                try (OutputStream out = getContentResolver().openOutputStream(uri)) {
                    writer.write(out);
                }
                return uri;
            }
            java.io.File dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS);
            java.io.File file = new java.io.File(dir, fileName);
            try (OutputStream out = new java.io.FileOutputStream(file)) {
                writer.write(out);
            }
            return Uri.fromFile(file);
        } catch (Exception e) {
            return null;
        }
    }

    void shareFile(Uri uri, String mime) {
        try {
            Intent intent = new Intent(Intent.ACTION_SEND);
            intent.setType(mime);
            intent.putExtra(Intent.EXTRA_STREAM, uri);
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(intent, "শেয়ার করুন"));
        } catch (Exception ignored) {}
    }

    void exportExamPdf() {
        List<JSONObject> filtered = new ArrayList<>();
        for (JSONObject e : examsAll()) {
            if (!examStudentF.isEmpty() && !examStudentF.equals(e.optString("studentId"))) continue;
            if (!examSubjectF.isEmpty() && !examSubjectF.equals(e.optString("subject"))) continue;
            String date = e.optString("date");
            if (date.length() >= 7) {
                if (!examMonthF.isEmpty()
                        && Integer.parseInt(date.substring(5, 7)) != Integer.parseInt(examMonthF)) continue;
                if (!examYearF.isEmpty()
                        && Integer.parseInt(date.substring(0, 4)) != Integer.parseInt(examYearF)) continue;
            }
            filtered.add(e);
        }
        if (filtered.isEmpty()) { toast("কোনো পরীক্ষা নেই"); return; }
        Collections.sort(filtered, (a, b) -> b.optInt("percentage") - a.optInt("percentage"));
        List<String> lines = new ArrayList<>();
        double pctSum = 0;
        int rank = 1;
        for (JSONObject e : filtered) {
            pctSum += e.optInt("percentage");
            lines.add(rank++ + ". " + studentName(e.optString("studentId")) + " — "
                    + e.optString("subject")
                    + (e.optString("type").isEmpty() ? "" : " (" + e.optString("type") + ")")
                    + " : " + num(e.optDouble("obtained", 0)) + "/" + num(e.optDouble("total", 0))
                    + " (" + e.optInt("percentage") + "%, " + e.optString("grade") + ") • "
                    + fmtDate(e.optString("date")));
        }
        lines.add("");
        lines.add("## গড়: " + Math.round(pctSum / filtered.size()) + "%  •  মোট পরীক্ষা: " + filtered.size());
        writePdf("tutor-exam-report-" + todayStr() + ".pdf", "📝 পরীক্ষার ফলাফল", lines);
    }

    void exportRoutinePdf() {
        List<String> lines = new ArrayList<>();
        for (int day = 0; day < 7; day++) {
            List<JSONObject> slots = new ArrayList<>();
            for (JSONObject r : routineAll()) {
                if (r.optInt("day", -1) != day) continue;
                JSONObject st = studentById(r.optString("studentId"));
                if (st != null && "archived".equals(st.optString("status"))) continue;
                slots.add(r);
            }
            Collections.sort(slots, (a, b) -> a.optString("startTime").compareTo(b.optString("startTime")));
            lines.add("## " + DAYS[day]);
            if (slots.isEmpty()) lines.add("কোনো ক্লাস নেই");
            for (JSONObject slot : slots) {
                lines.add("• " + slot.optString("startTime")
                        + (slot.optString("endTime").isEmpty() ? "" : " — " + slot.optString("endTime"))
                        + "  " + slot.optString("subject")
                        + (studentName(slot.optString("studentId")).isEmpty() ? ""
                        : " (" + studentName(slot.optString("studentId")) + ")"));
            }
            lines.add("");
        }
        writePdf("tutor-routine-" + todayStr() + ".pdf", "📅 সাপ্তাহিক রুটিন", lines);
    }

    void exportRangePdf(String kind) {
        List<int[]> range = reportRange();
        List<JSONObject> act = activeStudents();
        if (act.isEmpty()) { toast("কোনো সক্রিয় স্টুডেন্ট নেই"); return; }
        List<String> lines = new ArrayList<>();
        lines.add("## 📅 " + rangeLabel());
        lines.add("");
        if ("attendance".equals(kind)) {
            for (JSONObject s : act) {
                int present = 0, absent = 0, off = 0;
                for (int[] ym : range) {
                    JSONObject sum = attSummary(s.optString("id"), ym[0], ym[1]);
                    present += sum.optInt("present");
                    absent += sum.optInt("absent");
                    off += sum.optInt("off");
                }
                int total = present + absent;
                int pct = total > 0 ? Math.round(present * 100f / total) : 0;
                lines.add(s.optString("name") + " — উপস্থিত " + present + ", অনুপস্থিত " + absent
                        + ", বন্ধ " + off + "  (" + pct + "%)");
            }
            writePdf("tutor-attendance-report-" + todayStr() + ".pdf", "✅ হাজিরা প্রতিবেদন", lines);
        } else if ("payment".equals(kind)) {
            double grandPaid = 0;
            for (JSONObject s : act) {
                double expected = s.optDouble("monthlyFee", 0) * range.size();
                double paid = 0;
                for (int[] ym : range) paid += paidFor(s.optString("id"), ym[0], ym[1]);
                double due = Math.max(0, expected - paid);
                grandPaid += paid;
                String status = due == 0 && expected > 0 ? "✅ পরিশোধিত"
                        : paid > 0 && due > 0 ? "⚠️ আংশিক" : "❌ বকেয়া";
                lines.add(s.optString("name") + " — প্রত্যাশিত " + money(expected)
                        + ", পরিশোধিত " + money(paid) + ", বকেয়া " + money(due) + "  " + status);
            }
            lines.add("");
            lines.add("## মোট পরিশোধিত: " + money(grandPaid));
            writePdf("tutor-payment-report-" + todayStr() + ".pdf", "💳 পেমেন্ট প্রতিবেদন", lines);
        } else {
            for (JSONObject s : act) {
                int present = 0, absent = 0, off = 0;
                double paid = 0;
                for (int[] ym : range) {
                    JSONObject sum = attSummary(s.optString("id"), ym[0], ym[1]);
                    present += sum.optInt("present");
                    absent += sum.optInt("absent");
                    off += sum.optInt("off");
                    paid += paidFor(s.optString("id"), ym[0], ym[1]);
                }
                int total = present + absent;
                int pct = total > 0 ? Math.round(present * 100f / total) : 0;
                lines.add("## " + s.optString("name") + " (" + s.optString("class") + ")");
                lines.add("হাজিরা: উপস্থিত " + present + ", অনুপস্থিত " + absent
                        + ", বন্ধ " + off + " (" + pct + "%)");
                lines.add("মাসিক ফি: " + money(s.optDouble("monthlyFee", 0))
                        + " • মোট পরিশোধিত: " + money(paid));
                lines.add("");
            }
            writePdf("tutor-student-summary-" + todayStr() + ".pdf", "📊 স্টুডেন্ট সারাংশ", lines);
        }
    }

    void exportSingleAttendancePdf(String studentId, int year, int month) {
        JSONObject s = studentById(studentId);
        if (s == null) { toast("স্টুডেন্ট পাওয়া যায়নি"); return; }
        Map<String, String> byDate = new LinkedHashMap<>();
        for (JSONObject a : attendanceAll()) {
            if (studentId.equals(a.optString("studentId"))) {
                byDate.put(a.optString("date"), a.optString("status"));
            }
        }
        Calendar cal = Calendar.getInstance();
        cal.set(year, month - 1, 1);
        int days = cal.getActualMaximum(Calendar.DAY_OF_MONTH);
        List<String> lines = new ArrayList<>();
        lines.add("## " + s.optString("name") + " — " + MONTHS[month - 1] + " " + year);
        lines.add("");
        int present = 0, absent = 0, off = 0;
        for (int d = 1; d <= days; d++) {
            cal.set(year, month - 1, d);
            String date = String.format(Locale.US, "%04d-%02d-%02d", year, month, d);
            String status = byDate.get(date);
            String label;
            if ("present".equals(status)) { label = "✅ উপস্থিত"; present++; }
            else if ("absent".equals(status)) { label = "❌ অনুপস্থিত"; absent++; }
            else if ("off".equals(status)) { label = "🔒 বন্ধ"; off++; }
            else label = "— মার্ক হয়নি";
            lines.add(d + " " + MONTHS[month - 1] + " (" + DAYS[cal.get(Calendar.DAY_OF_WEEK) - 1]
                    + ") — " + label);
        }
        int total = present + absent;
        int pct = total > 0 ? Math.round(present * 100f / total) : 0;
        lines.add("");
        lines.add("## উপস্থিত " + present + " • অনুপস্থিত " + absent + " • বন্ধ " + off
                + " • হার " + pct + "%");
        writePdf("tutor-attendance-" + todayStr() + ".pdf", "✅ হাজিরা বিবরণ", lines);
    }

    void exportLedgerPdf() {
        List<JSONObject> entries = new ArrayList<>();
        for (JSONObject e : ledgerAll()) {
            if (e.optInt("year") != ledgerYear) continue;
            if (ledgerMonth > 0 && e.optInt("month") != ledgerMonth) continue;
            if (!"all".equals(ledgerType) && !ledgerType.equals(e.optString("type"))) continue;
            entries.add(e);
        }
        if (entries.isEmpty()) { toast("এই সময়ের কোনো এন্ট্রি নেই"); return; }
        Collections.sort(entries, (a, b) -> {
            int c = a.optString("date").compareTo(b.optString("date"));
            return c != 0 ? c : Long.compare(a.optLong("createdAt"), b.optLong("createdAt"));
        });
        double income = 0, expense = 0;
        Map<String, Double> incCats = new LinkedHashMap<>();
        Map<String, Double> expCats = new LinkedHashMap<>();
        List<String> lines = new ArrayList<>();
        lines.add("## " + (ledgerMonth > 0 ? MONTHS[ledgerMonth - 1] + " " : "") + ledgerYear);
        lines.add("");
        for (JSONObject e : entries) {
            boolean inc = "income".equals(e.optString("type"));
            double amt = e.optDouble("amount", 0);
            if (inc) { income += amt; incCats.merge(e.optString("category"), amt, Double::sum); }
            else { expense += amt; expCats.merge(e.optString("category"), amt, Double::sum); }
            lines.add(fmtDate(e.optString("date")) + " — " + e.optString("category")
                    + (e.optString("source").isEmpty() ? "" : " (" + e.optString("source") + ")")
                    + " : " + (inc ? "+" : "−") + money(amt));
        }
        lines.add("");
        lines.add("## মোট আয়: " + money(income));
        lines.add("## মোট ব্যয়: " + money(expense));
        lines.add("## সাশ্রয়: " + money(income - expense));
        if (!incCats.isEmpty()) {
            lines.add("");
            lines.add("## আয়ের ক্যাটাগরি");
            for (Map.Entry<String, Double> en : incCats.entrySet()) {
                lines.add(en.getKey() + " : " + money(en.getValue()));
            }
        }
        if (!expCats.isEmpty()) {
            lines.add("");
            lines.add("## ব্যয়ের ক্যাটাগরি");
            for (Map.Entry<String, Double> en : expCats.entrySet()) {
                lines.add(en.getKey() + " : " + money(en.getValue()));
            }
        }
        writePdf("tutor-ledger-report-" + todayStr() + ".pdf", "💰 আয়-ব্যয় প্রতিবেদন", lines);
    }

}
