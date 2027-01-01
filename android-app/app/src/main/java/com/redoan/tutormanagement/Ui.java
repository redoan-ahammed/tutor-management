package com.redoan.tutormanagement;

import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Native UI helpers reproducing the website design tokens exactly. */
public final class Ui {
    // Dark theme tokens (website :root)
    public static int BG = 0xFF0F0F13, BG2 = 0xFF18181F, BG3 = 0xFF22222C,
            CARD = 0xFF1E1E28, CARD2 = 0xFF252530, BORDER = 0xFF2E2E3E,
            TEXT = 0xFFE8E8F0, TEXT2 = 0xFF9898B0, TEXT3 = 0xFF606078;
    public static final int ACCENT = 0xFF6366F1, ACCENT2 = 0xFF818CF8,
            GREEN = 0xFF22C55E, RED = 0xFFEF4444, YELLOW = 0xFFF59E0B,
            BLUE = 0xFF3B82F6, PURPLE = 0xFFA855F7, ORANGE = 0xFFF97316,
            PINK = 0xFFEC4899, TEAL = 0xFF14B8A6;
    public static boolean light = false;

    public static void applyTheme(boolean lightTheme) {
        light = lightTheme;
        if (lightTheme) {
            BG = 0xFFF0F0F5; BG2 = 0xFFE8E8F0; BG3 = 0xFFDCDCE8;
            CARD = 0xFFFFFFFF; CARD2 = 0xFFF5F5FA; BORDER = 0xFFD0D0E0;
            TEXT = 0xFF1A1A2E; TEXT2 = 0xFF505068; TEXT3 = 0xFF8080A0;
        } else {
            BG = 0xFF0F0F13; BG2 = 0xFF18181F; BG3 = 0xFF22222C;
            CARD = 0xFF1E1E28; CARD2 = 0xFF252530; BORDER = 0xFF2E2E3E;
            TEXT = 0xFFE8E8F0; TEXT2 = 0xFF9898B0; TEXT3 = 0xFF606078;
        }
    }

    private Ui() {}

    // Hind Siliguri (OFL) — same font as the website
    private static Typeface fontRegular, fontMedium, fontSemi, fontBold;
    private static boolean fontTried;
    public static Typeface font(Context c, boolean bold) {
        if (!fontTried) {
            fontTried = true;
            try {
                fontRegular = Typeface.createFromAsset(c.getAssets(), "fonts/HindSiliguri-Regular.ttf");
                fontMedium = Typeface.createFromAsset(c.getAssets(), "fonts/HindSiliguri-Medium.ttf");
                fontSemi = Typeface.createFromAsset(c.getAssets(), "fonts/HindSiliguri-SemiBold.ttf");
                fontBold = Typeface.createFromAsset(c.getAssets(), "fonts/HindSiliguri-Bold.ttf");
            } catch (Exception ignored) {}
        }
        Typeface f = bold ? fontBold : fontRegular;
        return f != null ? f : (bold ? Typeface.DEFAULT_BOLD : Typeface.DEFAULT);
    }
    public static Typeface fontSemi(Context c) {
        font(c, false);
        return fontSemi != null ? fontSemi : Typeface.DEFAULT_BOLD;
    }

    /** Ripple foreground over an existing rounded background (API 23+). */
    public static void ripple(View v, float radiusDp) {
        if (android.os.Build.VERSION.SDK_INT < 23) return;
        GradientDrawable mask = new GradientDrawable();
        mask.setColor(Color.WHITE);
        mask.setCornerRadius(dp(v.getContext(), radiusDp));
        v.setForeground(new RippleDrawable(
                ColorStateList.valueOf(alpha(ACCENT2, 0.35f)), null, mask));
    }

    public static int dp(Context c, float v) {
        return (int) (v * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static GradientDrawable round(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static GradientDrawable roundStroke(int color, int stroke, float radiusDp, Context c) {
        GradientDrawable g = round(color, radiusDp, c);
        g.setStroke(dp(c, 1), stroke);
        return g;
    }

    public static GradientDrawable gradient(int c1, int c2, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR, new int[]{c1, c2});
        g.setCornerRadius(dp(c, radiusDp));
        return g;
    }

    public static int alpha(int color, float a) {
        return Color.argb((int) (255 * a), Color.red(color), Color.green(color), Color.blue(color));
    }

    public static TextView text(Context c, String s, float size, int color, boolean bold) {
        TextView t = new TextView(c);
        t.setText(s == null ? "" : s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setTypeface(font(c, bold));
        t.setLineSpacing(0, 1.15f);
        return t;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lpMargin(Context c, int w, int h,
                                                     float l, float t, float r, float b) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.setMargins(dp(c, l), dp(c, t), dp(c, r), dp(c, b));
        return p;
    }

    /** Website .card */
    public static LinearLayout card(Context c) {
        LinearLayout l = col(c);
        l.setBackground(roundStroke(CARD, BORDER, 14, c));
        l.setPadding(dp(c, 16), dp(c, 16), dp(c, 16), dp(c, 16));
        l.setElevation(dp(c, 2));
        return l;
    }

    public static TextView sectionTitle(Context c, String s) {
        return text(c, s, 16, TEXT, true);
    }

    public static TextView label(Context c, String s) {
        TextView t = text(c, s, 12, TEXT2, true);
        t.setAllCaps(false);
        return t;
    }

    /** Buttons: kind accent|green|red|yellow|ghost|gradient */
    public static TextView button(Context c, String s, String kind) {
        TextView b = text(c, s, 13, Color.WHITE, true);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(c, 16), dp(c, 9), dp(c, 16), dp(c, 9));
        b.setClickable(true);
        b.setFocusable(true);
        switch (kind) {
            case "green": b.setBackground(round(GREEN, 8, c)); break;
            case "red": b.setBackground(round(RED, 8, c)); break;
            case "yellow": b.setBackground(round(YELLOW, 8, c)); b.setTextColor(Color.BLACK); break;
            case "ghost":
                b.setBackground(roundStroke(BG2, BORDER, 8, c));
                b.setTextColor(TEXT2);
                break;
            case "gradient": b.setBackground(gradient(ACCENT, PURPLE, 8, c)); break;
            default: b.setBackground(round(ACCENT, 8, c));
        }
        ripple(b, 8);
        return b;
    }

    public static TextView smallButton(Context c, String s, String kind) {
        TextView b = button(c, s, kind);
        b.setTextSize(12);
        b.setPadding(dp(c, 12), dp(c, 6), dp(c, 12), dp(c, 6));
        return b;
    }

    public static TextView iconButton(Context c, String glyph) {
        TextView b = text(c, glyph, 15, TEXT2, false);
        b.setGravity(Gravity.CENTER);
        b.setBackground(roundStroke(BG2, BORDER, 8, c));
        b.setClickable(true);
        ripple(b, 8);
        LinearLayout.LayoutParams p = lp(dp(c, 36), dp(c, 36));
        b.setLayoutParams(p);
        return b;
    }

    public static EditText input(Context c, String hint, String value) {
        EditText e = new EditText(c);
        e.setHint(hint);
        e.setHintTextColor(TEXT3);
        e.setText(value == null ? "" : value);
        e.setTextSize(14);
        e.setTypeface(font(c, false));
        e.setTextColor(TEXT);
        e.setBackground(roundStroke(BG2, BORDER, 8, c));
        e.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        e.setSingleLine(true);
        return e;
    }

    public static EditText numberInput(Context c, String hint, String value) {
        EditText e = input(c, hint, value);
        e.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        return e;
    }

    public static EditText phoneInput(Context c, String hint, String value) {
        EditText e = input(c, hint, value);
        e.setInputType(InputType.TYPE_CLASS_PHONE);
        return e;
    }

    public static EditText area(Context c, String hint, String value) {
        EditText e = input(c, hint, value);
        e.setSingleLine(false);
        e.setMinLines(3);
        e.setGravity(Gravity.TOP);
        e.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        return e;
    }

    /** Labeled field block (label above input), website .field */
    public static LinearLayout field(Context c, String labelText, View input) {
        LinearLayout l = col(c);
        TextView t = label(c, labelText);
        l.addView(t, lpMargin(c, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 5));
        l.addView(input, lp(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        l.setLayoutParams(lpMargin(c, ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 12));
        return l;
    }

    /** Picker field that looks like a select; click opens a sheet. */
    public static TextView picker(Context c, String value) {
        TextView t = text(c, (value == null || value.isEmpty() ? "বাছুন" : value) + "  ▾", 14, TEXT, false);
        t.setBackground(roundStroke(BG2, BORDER, 8, c));
        t.setPadding(dp(c, 12), dp(c, 10), dp(c, 12), dp(c, 10));
        t.setClickable(true);
        ripple(t, 8);
        return t;
    }

    public static TextView badge(Context c, String s, int color) {
        TextView t = text(c, s, 11, color, true);
        t.setBackground(round(alpha(color, 0.15f), 100, c));
        t.setPadding(dp(c, 10), dp(c, 3), dp(c, 10), dp(c, 3));
        t.setGravity(Gravity.CENTER);
        return t;
    }

    public static TextView chip(Context c, String s, boolean active) {
        TextView t = text(c, s, 13, active ? Color.WHITE : TEXT2, active);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 14), dp(c, 8), dp(c, 14), dp(c, 8));
        if (active) t.setBackground(round(ACCENT, 6, c));
        t.setClickable(true);
        ripple(t, 6);
        return t;
    }

    public static View spacer(Context c, float h) {
        View v = new View(c);
        v.setLayoutParams(lp(1, dp(c, h)));
        return v;
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(BORDER);
        v.setLayoutParams(lp(ViewGroup.LayoutParams.MATCH_PARENT, Math.max(1, dp(c, 1))));
        return v;
    }

    public static void toast(Context c, String msg) {
        Toast.makeText(c, msg, Toast.LENGTH_SHORT).show();
    }

    public interface SheetBody { void build(LinearLayout body, Dialog dialog); }

    /** Bottom sheet like the website modal (slide-up, rounded top, close ✕). */
    public static Dialog sheet(Context c, String title, SheetBody builder) {
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = col(c);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(CARD);
        float r = dp(c, 20);
        bg.setCornerRadii(new float[]{r, r, r, r, 0, 0, 0, 0});
        root.setBackground(bg);

        LinearLayout header = row(c);
        header.setPadding(dp(c, 20), dp(c, 16), dp(c, 20), dp(c, 16));
        TextView t = text(c, title, 16, TEXT, true);
        header.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView close = text(c, "✕", 16, TEXT2, false);
        close.setGravity(Gravity.CENTER);
        close.setBackground(round(BG2, 8, c));
        close.setLayoutParams(lp(dp(c, 34), dp(c, 34)));
        close.setClickable(true);
        ripple(close, 8);
        close.setOnClickListener(v -> d.dismiss());
        header.addView(close);
        root.addView(header);
        root.addView(divider(c));

        ScrollView scroll = new ScrollView(c);
        LinearLayout body = col(c);
        body.setPadding(dp(c, 20), dp(c, 16), dp(c, 20), dp(c, 24));
        scroll.addView(body);
        root.addView(scroll, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        // drag handle
        View handle = new View(c);
        handle.setBackground(round(BORDER, 100, c));
        LinearLayout.LayoutParams hLp = lp(dp(c, 44), dp(c, 4));
        hLp.gravity = Gravity.CENTER_HORIZONTAL;
        hLp.topMargin = dp(c, 10);
        root.addView(handle, 0, hLp);

        builder.build(body, d);

        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT,
                    (int) (c.getResources().getDisplayMetrics().heightPixels * 0.92));
            w.setGravity(Gravity.BOTTOM);
            w.setBackgroundDrawableResource(android.R.color.transparent);
            w.setWindowAnimations(android.R.style.Animation_InputMethod);
        }
        d.show();
        return d;
    }

    /** Confirm dialog like the website showConfirm. */
    public static void confirm(Context c, String msg, Runnable onYes) {
        Dialog d = new Dialog(c);
        d.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout root = col(c);
        root.setBackground(round(CARD, 20, c));
        root.setPadding(dp(c, 24), dp(c, 24), dp(c, 24), dp(c, 24));
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView icon = text(c, "❓", 36, TEXT, false);
        icon.setGravity(Gravity.CENTER);
        root.addView(icon);
        TextView title = text(c, "নিশ্চিত করুন", 17, TEXT, true);
        title.setGravity(Gravity.CENTER);
        root.addView(title, lpMargin(c, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 8, 0, 6));
        TextView m = text(c, msg, 13, TEXT2, false);
        m.setGravity(Gravity.CENTER);
        root.addView(m, lpMargin(c, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 18));
        LinearLayout btns = row(c);
        btns.setGravity(Gravity.CENTER);
        TextView no = button(c, "না, বাদ দিন", "ghost");
        no.setOnClickListener(v -> d.dismiss());
        TextView yes = button(c, "হ্যাঁ, নিশ্চিত", "red");
        yes.setOnClickListener(v -> { d.dismiss(); onYes.run(); });
        btns.addView(no, lpMargin(c, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 10, 0));
        btns.addView(yes);
        root.addView(btns);
        d.setContentView(root);
        Window w = d.getWindow();
        if (w != null) {
            w.setLayout((int) (c.getResources().getDisplayMetrics().widthPixels * 0.88),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            w.setBackgroundDrawableResource(android.R.color.transparent);
        }
        d.show();
    }

    /** Option picker sheet. */
    public interface OnPick { void pick(int index); }

    public static void pick(Context c, String title, String[] options, int selected, OnPick cb) {
        sheet(c, title, (body, dialog) -> {
            for (int i = 0; i < options.length; i++) {
                final int idx = i;
                LinearLayout r = row(c);
                r.setPadding(dp(c, 14), dp(c, 13), dp(c, 14), dp(c, 13));
                r.setBackground(round(idx == selected ? alpha(ACCENT, 0.15f) : BG2, 8, c));
                r.setClickable(true);
                ripple(r, 8);
                TextView t = text(c, options[i], 14, idx == selected ? ACCENT2 : TEXT, idx == selected);
                r.addView(t, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
                if (idx == selected) r.addView(text(c, "✓", 15, ACCENT, true));
                r.setOnClickListener(v -> { dialog.dismiss(); cb.pick(idx); });
                body.addView(r, lpMargin(c, ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT, 0, 0, 0, 8));
            }
        });
    }

    public static LinearLayout empty(Context c, String icon, String title, String sub) {
        LinearLayout l = col(c);
        l.setGravity(Gravity.CENTER_HORIZONTAL);
        l.setPadding(dp(c, 24), dp(c, 48), dp(c, 24), dp(c, 48));
        TextView i = text(c, icon, 44, TEXT2, false);
        i.setGravity(Gravity.CENTER);
        l.addView(i);
        TextView t = text(c, title, 15, TEXT, true);
        t.setGravity(Gravity.CENTER);
        l.addView(t, lpMargin(c, ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, 0, 10, 0, 4));
        TextView s = text(c, sub, 13, TEXT2, false);
        s.setGravity(Gravity.CENTER);
        l.addView(s);
        return l;
    }

    public static FrameLayout.LayoutParams frameLp(int w, int h, int gravity) {
        FrameLayout.LayoutParams p = new FrameLayout.LayoutParams(w, h);
        p.gravity = gravity;
        return p;
    }
}
