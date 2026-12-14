package org.grasscutter.launcher;

import android.app.Activity;
import android.app.Dialog;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import org.json.JSONObject;

/**
 * Our window before the game starts: server with online check, every AnimeGamesProxy setting,
 * and the window language. Styled after the game's menus with our own shapes and colours only.
 */
final class LauncherDialog {
    private static final int PANEL = 0xFFECE5D8;
    private static final int PANEL_FRAME = 0xFFD3BC8E;
    private static final int FIELD = 0xFFF6F2EA;
    private static final int TEXT = 0xFF3B4255;
    private static final int HINT = 0xFF9C9284;
    private static final int ERROR = 0xFFB5523B;
    private static final int OK = 0xFF4E7A3A;
    private static final int BUTTON_TOP = 0xFFFFD780;
    private static final int BUTTON_BOTTOM = 0xFFF2B134;
    private static final int BUTTON_DARK = 0xFF4A5366;

    /** What the player sees and edits; kept when the window is rebuilt. */
    private static final class State {
        String host;
        String port;
        boolean https;
        boolean[] switches = new boolean[Options.SWITCHES.length];
        int rule;
        int listMode;
        String blackList;
        String whiteList;
    }

    private static State state;
    private static String agpName;
    private static Dialog current;
    private static Activity owner;
    private static boolean done;
    private static boolean childOpen;
    private static boolean raising;
    private static String statusText;
    private static int statusColor = HINT;

    private LauncherDialog() {}

    /** The splash screen closed before the player pressed Start: show again on the next one. */
    static boolean needsNewOwner(Activity activity) {
        return !done && activity != owner && (owner == null || owner.isFinishing()
                || current == null || !current.isShowing());
    }

    static void onDestroyed(Activity activity) {
        if (activity == owner) {
            current = null;
            owner = null;
        }
    }

    static boolean show(Activity activity) {
        if (done || activity == null || activity.isFinishing()) return false;
        try {
            if (current != null) current.dismiss();
        } catch (Throwable ignored) {
        }
        try {
            if (state == null) state = load(activity);
            owner = activity;
            current = build(activity);
            Log.i(Launcher.TAG, "window on " + activity.getClass().getName()
                    + ", AGP settings in " + agpName);
            return true;
        } catch (Throwable t) {
            current = null;
            LoginHold.release();
            Gate.open(activity);
            Log.e(Launcher.TAG, "window failed on " + activity.getClass().getName(), t);
            return false;
        }
    }

    // ---- state ----

    private static State load(Activity activity) {
        SharedPreferences own = Launcher.prefs();
        agpName = AgpPrefs.find(activity);
        if (agpName == null) {
            Log.w(Launcher.TAG, "AGP settings not found; files: " + AgpPrefs.list(activity));
        }
        Map<String, ?> agp = agpName == null ? java.util.Collections.emptyMap()
                : AgpPrefs.open(activity, agpName).getAll();
        boolean first = !own.getBoolean("init", false);

        State s = new State();
        // IP and port come only from our own settings: empty on a fresh install.
        s.https = own.getBoolean("https", false);
        s.host = own.getString("host", "");
        s.port = own.contains("port") ? String.valueOf(own.getInt("port", 0)) : "";
        for (int i = 0; i < Options.SWITCHES.length; i++) {
            Options.Switch o = Options.SWITCHES[i];
            Object v = agp.get(o.key);
            s.switches[i] = first || !(v instanceof Boolean) ? o.recommended : (Boolean) v;
        }
        if (!first && own.getInt("rev", 0) < 2) {
            // Older versions recommended AGP's own server test; our window already checks.
            for (int i = 0; i < Options.SWITCHES.length; i++) {
                if ("shouldTestServerReachable".equals(Options.SWITCHES[i].key)) {
                    s.switches[i] = false;
                }
            }
        }
        s.rule = Options.indexOf(Options.RULE_VALUES,
                first ? Options.RECOMMENDED_RULE : String.valueOf(agp.get(Options.RULE)), 0);
        s.listMode = Options.indexOf(Options.LIST_VALUES,
                first ? Options.RECOMMENDED_LIST_MODE : String.valueOf(agp.get(Options.LIST_MODE)),
                0);
        s.blackList = join(setOf(agp.get(Options.BLACK_LIST), Options.DEFAULT_BLACK_LIST));
        s.whiteList = join(setOf(agp.get(Options.WHITE_LIST), new String[0]));
        return s;
    }

    private static void recommended() {
        for (int i = 0; i < Options.SWITCHES.length; i++) {
            state.switches[i] = Options.SWITCHES[i].recommended;
        }
        state.rule = Options.indexOf(Options.RULE_VALUES, Options.RECOMMENDED_RULE, 0);
        state.listMode = Options.indexOf(Options.LIST_VALUES, Options.RECOMMENDED_LIST_MODE, 0);
        state.blackList = join(new LinkedHashSet<>(Arrays.asList(Options.DEFAULT_BLACK_LIST)));
    }

    /** Writes AGP's settings; returns true if anything differs from what AGP started with. */
    private static boolean save(Activity activity, String base, String host, int port) {
        Launcher.prefs().edit()
                .putString("host", host)
                .putInt("port", port)
                .putBoolean("https", state.https)
                .putInt("lang", Texts.current())
                .putBoolean("init", true)
                .putInt("rev", 2)
                .commit();
        if (agpName == null) agpName = AgpPrefs.find(activity);
        if (agpName == null) {
            Log.i(Launcher.TAG, "no AGP settings yet, writing " + AgpPrefs.DEFAULT);
            agpName = AgpPrefs.DEFAULT;
        }
        SharedPreferences agp = AgpPrefs.open(activity, agpName);
        Map<String, ?> before = agp.getAll();
        SharedPreferences.Editor edit = agp.edit();
        boolean changed = false;
        changed |= put(edit, before, Options.SERVER, base);
        for (int i = 0; i < Options.SWITCHES.length; i++) {
            changed |= put(edit, before, Options.SWITCHES[i].key, state.switches[i]);
        }
        changed |= put(edit, before, Options.RULE, Options.RULE_VALUES[state.rule]);
        changed |= put(edit, before, Options.LIST_MODE, Options.LIST_VALUES[state.listMode]);
        changed |= putSet(edit, before, Options.BLACK_LIST, lines(state.blackList),
                new LinkedHashSet<>(Arrays.asList(Options.DEFAULT_BLACK_LIST)));
        changed |= putSet(edit, before, Options.WHITE_LIST, lines(state.whiteList),
                new LinkedHashSet<>());
        edit.commit();
        Log.i(Launcher.TAG, "AGP settings saved to " + agpName + ", changed=" + changed);
        return changed;
    }

    private static boolean put(SharedPreferences.Editor e, Map<String, ?> before, String key,
            Object value) {
        if (value instanceof Boolean) e.putBoolean(key, (Boolean) value);
        else e.putString(key, (String) value);
        return !value.equals(before.get(key));
    }

    private static boolean putSet(SharedPreferences.Editor e, Map<String, ?> before, String key,
            Set<String> value, Set<String> fallback) {
        Object old = before.get(key);
        Set<String> oldSet = old instanceof Set ? toStrings((Set<?>) old) : fallback;
        if (new HashSet<>(value).equals(new HashSet<>(oldSet))) return false;
        e.putStringSet(key, value);
        return true;
    }

    // ---- window ----

    private static Dialog build(final Activity activity) {
        final float dp = activity.getResources().getDisplayMetrics().density;
        final Handler main = new Handler(Looper.getMainLooper());

        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.HORIZONTAL);
        panel.setPadding(px(dp, 22), px(dp, 16), px(dp, 22), px(dp, 16));
        panel.setBackground(rounded(PANEL, PANEL_FRAME, dp, 18, 2));

        // Left: server, language, buttons.
        LinearLayout left = new LinearLayout(activity);
        left.setOrientation(LinearLayout.VERTICAL);
        panel.addView(left, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT,
                0.42f));

        TextView title = text(activity, Texts.get(Texts.TITLE), 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        left.addView(title);

        final TextView language = choice(activity, dp,
                Texts.get(Texts.LANGUAGE) + ": " + Texts.NAMES[Texts.current()]);
        left.addView(language, params(dp, 8));

        final TextView status = text(activity,
                statusText != null ? statusText : Texts.get(Texts.HINT), 13, statusColor);
        left.addView(status, params(dp, 8));

        final EditText host = field(activity, dp, Texts.get(Texts.HOST),
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        host.setText(state.host);
        left.addView(host, params(dp, 8));

        LinearLayout portRow = new LinearLayout(activity);
        portRow.setOrientation(LinearLayout.HORIZONTAL);
        portRow.setGravity(Gravity.CENTER_VERTICAL);
        final EditText port = field(activity, dp, Texts.get(Texts.PORT),
                InputType.TYPE_CLASS_NUMBER);
        port.setText(state.port);
        portRow.addView(port, new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f));
        final CheckBox https = check(activity, Texts.get(Texts.HTTPS), state.https);
        LinearLayout.LayoutParams httpsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        httpsParams.leftMargin = px(dp, 10);
        portRow.addView(https, httpsParams);
        left.addView(portRow, params(dp, 8));

        View spacer = new View(activity);
        left.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        final TextView reset = button(activity, dp, Texts.get(Texts.RECOMMENDED), false);
        left.addView(reset, buttonParams(dp, 8, 42));
        final TextView start = button(activity, dp, Texts.get(Texts.START), true);
        left.addView(start, buttonParams(dp, 8, 50));

        View divider = new View(activity);
        divider.setBackgroundColor(PANEL_FRAME);
        LinearLayout.LayoutParams dividerParams = new LinearLayout.LayoutParams(px(dp, 1),
                ViewGroup.LayoutParams.MATCH_PARENT);
        dividerParams.setMargins(px(dp, 16), 0, px(dp, 16), 0);
        panel.addView(divider, dividerParams);

        // Right: AnimeGamesProxy settings.
        ScrollView scroll = new ScrollView(activity);
        LinearLayout right = new LinearLayout(activity);
        right.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(right);
        panel.addView(scroll, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT,
                0.58f));

        right.addView(heading(activity, Texts.get(Texts.PROXY) + " (AnimeGamesProxy)"));
        final CheckBox[] boxes = new CheckBox[Options.SWITCHES.length];
        addSwitches(activity, dp, right, boxes, false);

        final TextView rule = choice(activity, dp, ruleLabel());
        right.addView(rule, params(dp, 6));
        final TextView listMode = choice(activity, dp, listLabel());
        right.addView(listMode, params(dp, 6));
        final TextView hostsTitle = text(activity, Texts.get(Texts.HOSTS), 13, HINT);
        right.addView(hostsTitle, params(dp, 6));
        final EditText hosts = field(activity, dp, "", InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE | InputType.TYPE_TEXT_VARIATION_URI);
        hosts.setSingleLine(false);
        hosts.setMinLines(3);
        hosts.setMaxLines(8);
        hosts.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        right.addView(hosts, params(dp, 4));
        showHosts(hosts, hostsTitle);

        right.addView(heading(activity, Texts.get(Texts.OTHER)));
        addSwitches(activity, dp, right, boxes, true);
        TextView legend = text(activity, Texts.get(Texts.LEGEND), 12, HINT);
        right.addView(legend, params(dp, 8));

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(panel);
        dialog.setCancelable(false);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.65f);
            window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);
            int w = activity.getResources().getDisplayMetrics().widthPixels;
            int h = activity.getResources().getDisplayMetrics().heightPixels;
            window.setLayout(Math.min(px(dp, 920), (int) (w * 0.94f)), (int) (h * 0.92f));
        }

        // Keeps the edits when the window is rebuilt (language change, next screen).
        final Runnable remember = () -> {
            state.host = host.getText().toString();
            state.port = port.getText().toString();
            state.https = https.isChecked();
            for (int i = 0; i < boxes.length; i++) state.switches[i] = boxes[i].isChecked();
            storeHosts(hosts.getText().toString());
        };

        language.setOnClickListener(v -> chooseLanguage(activity, dp, () -> {
            remember.run();
            Launcher.prefs().edit().putInt("lang", Texts.current()).apply();
            statusText = null;
            statusColor = HINT;
            show(activity);
        }));
        rule.setOnClickListener(v -> {
            state.rule = (state.rule + 1) % Options.RULE_VALUES.length;
            rule.setText(ruleLabel());
        });
        listMode.setOnClickListener(v -> {
            storeHosts(hosts.getText().toString());
            state.listMode = (state.listMode + 1) % Options.LIST_VALUES.length;
            listMode.setText(listLabel());
            showHosts(hosts, hostsTitle);
        });
        reset.setOnClickListener(v -> {
            remember.run();
            recommended();
            for (int i = 0; i < boxes.length; i++) boxes[i].setChecked(state.switches[i]);
            rule.setText(ruleLabel());
            listMode.setText(listLabel());
            showHosts(hosts, hostsTitle);
        });
        start.setOnClickListener(v -> {
            remember.run();
            final String h = state.host.trim().replaceFirst("^https?://", "")
                    .replaceAll("/.*$", "");
            final int p = parse(state.port.trim(), -1);
            if (p <= 0 || p > 65535) {
                setStatus(status, Texts.get(Texts.PORT_NUMBER), ERROR);
                return;
            }
            if (h.isEmpty()) {
                setStatus(status, Texts.get(Texts.NO_HOST), ERROR);
                return;
            }
            final String base = (state.https ? "https://" : "http://") + h + ":" + p;
            start.setEnabled(false);
            start.setAlpha(0.6f);
            setStatus(status, Texts.format(Texts.CHECKING, base), TEXT);
            new Thread(() -> {
                final String[] result = check(base);
                Log.i(Launcher.TAG, "server check " + base + ": " + Arrays.toString(result));
                activity.runOnUiThread(() -> {
                    start.setEnabled(true);
                    start.setAlpha(1f);
                    if (result[0] == null) {
                        setStatus(status, Texts.format(Texts.OFFLINE, result[1]), ERROR);
                        return;
                    }
                    setStatus(status, Texts.format(Texts.ONLINE, result[0],
                            parse(result[1], 0)), OK);
                    boolean changed = save(activity, base, h, p);
                    done = true;
                    raising = true;
                    dialog.dismiss();
                    current = null;
                    if (changed) {
                        Toast.makeText(activity, Texts.get(Texts.RESTART), Toast.LENGTH_LONG)
                                .show();
                        main.postDelayed(() -> Launcher.restart(activity), 800);
                    } else {
                        LoginHold.release();
                        Gate.open(activity);
                        Toast.makeText(activity, Texts.format(Texts.ONLINE, result[0],
                                parse(result[1], 0)), Toast.LENGTH_LONG).show();
                    }
                });
            }, "gc-server-check").start();
        });

        dialog.show();
        raising = false;
        // AnimeGamesProxy opens its own window at start; keep ours in front of it.
        for (long delay : new long[] {1200, 2500, 4000, 6000}) {
            main.postDelayed(() -> raise(dialog), delay);
        }
        return dialog;
    }

    private static void raise(Dialog dialog) {
        if (done || raising || childOpen || dialog != current || !dialog.isShowing()) return;
        Window window = dialog.getWindow();
        if (window == null || window.getDecorView().hasWindowFocus()) return;
        Log.i(Launcher.TAG, "another window is in front, raising ours");
        dialog.dismiss();
        dialog.show();
    }

    private static void addSwitches(Activity activity, float dp, LinearLayout parent,
            CheckBox[] boxes, boolean other) {
        for (int i = 0; i < Options.SWITCHES.length; i++) {
            Options.Switch o = Options.SWITCHES[i];
            if (o.other != other) continue;
            String label = (o.recommended ? "★ " : "") + Texts.get(o.text);
            boxes[i] = check(activity, label, state.switches[i]);
            parent.addView(boxes[i], params(dp, 2));
        }
    }

    private static void chooseLanguage(Activity activity, float dp, Runnable chosen) {
        final Dialog list = new Dialog(activity);
        list.requestWindowFeature(Window.FEATURE_NO_TITLE);
        ScrollView scroll = new ScrollView(activity);
        LinearLayout box = new LinearLayout(activity);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(px(dp, 18), px(dp, 12), px(dp, 18), px(dp, 12));
        box.setBackground(rounded(PANEL, PANEL_FRAME, dp, 14, 2));
        scroll.addView(box);
        for (int i = 0; i < Texts.NAMES.length; i++) {
            final int index = i;
            TextView item = text(activity, (i == Texts.current() ? "● " : "○ ") + Texts.NAMES[i],
                    17, TEXT);
            item.setPadding(px(dp, 8), px(dp, 9), px(dp, 8), px(dp, 9));
            item.setOnClickListener(v -> {
                Texts.set(index);
                list.dismiss();
                chosen.run();
            });
            box.addView(item);
        }
        list.setContentView(scroll);
        list.setOnDismissListener(d -> childOpen = false);
        Window window = list.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            int h = activity.getResources().getDisplayMetrics().heightPixels;
            window.setLayout(px(dp, 300), (int) (h * 0.85f));
        }
        childOpen = true;
        list.show();
    }

    private static String ruleLabel() {
        return Texts.get(Texts.RULE) + ": " + (state.rule == 0 ? "★ " : "")
                + Texts.get(Options.RULE_TEXTS[state.rule]);
    }

    private static String listLabel() {
        return Texts.get(Texts.LIST_MODE) + ": " + (state.listMode == 0 ? "★ " : "")
                + Texts.get(Options.LIST_TEXTS[state.listMode]);
    }

    private static void showHosts(EditText hosts, TextView title) {
        boolean visible = state.listMode != 2;
        hosts.setVisibility(visible ? View.VISIBLE : View.GONE);
        title.setVisibility(visible ? View.VISIBLE : View.GONE);
        hosts.setText(state.listMode == 1 ? state.whiteList : state.blackList);
    }

    private static void storeHosts(String text) {
        if (state.listMode == 0) state.blackList = text;
        else if (state.listMode == 1) state.whiteList = text;
    }

    // ---- small helpers ----

    private static TextView heading(Activity activity, String value) {
        TextView view = text(activity, value, 16, TEXT);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setPadding(0, Math.round(10 * activity.getResources().getDisplayMetrics().density),
                0, 0);
        return view;
    }

    private static TextView text(Activity activity, String value, int sp, int color) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        return view;
    }

    private static TextView choice(Activity activity, float dp, String value) {
        TextView view = text(activity, value + "  ▸", 15, TEXT);
        view.setPadding(px(dp, 14), px(dp, 9), px(dp, 14), px(dp, 9));
        view.setBackground(rounded(FIELD, PANEL_FRAME, dp, 10, 1));
        view.setClickable(true);
        return view;
    }

    private static CheckBox check(Activity activity, String label, boolean checked) {
        CheckBox box = new CheckBox(activity);
        box.setText(label);
        box.setTextColor(TEXT);
        box.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        box.setButtonTintList(ColorStateList.valueOf(BUTTON_BOTTOM));
        box.setChecked(checked);
        return box;
    }

    private static TextView button(Activity activity, float dp, String label, boolean primary) {
        TextView view = text(activity, label, primary ? 18 : 15, primary ? TEXT : Color.WHITE);
        view.setTypeface(Typeface.DEFAULT_BOLD);
        view.setGravity(Gravity.CENTER);
        GradientDrawable shape = primary
                ? new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                        new int[] {BUTTON_TOP, BUTTON_BOTTOM})
                : new GradientDrawable();
        if (!primary) shape.setColor(BUTTON_DARK);
        shape.setCornerRadius(px(dp, 26));
        if (primary) shape.setStroke(px(dp, 1), 0xFFC9A55C);
        view.setBackground(shape);
        view.setClickable(true);
        return view;
    }

    private static EditText field(Activity activity, float dp, String hint, int inputType) {
        EditText field = new EditText(activity);
        field.setHint(hint);
        field.setHintTextColor(HINT);
        field.setTextColor(TEXT);
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        field.setSingleLine(true);
        field.setInputType(inputType);
        field.setPadding(px(dp, 14), px(dp, 8), px(dp, 14), px(dp, 8));
        field.setBackground(rounded(FIELD, PANEL_FRAME, dp, 10, 1));
        return field;
    }

    private static LinearLayout.LayoutParams params(float dp, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.topMargin = px(dp, top);
        return params;
    }

    private static LinearLayout.LayoutParams buttonParams(float dp, int top, int height) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, px(dp, height));
        params.topMargin = px(dp, top);
        return params;
    }

    private static GradientDrawable rounded(int fill, int stroke, float dp, int radius, int width) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(fill);
        shape.setCornerRadius(px(dp, radius));
        shape.setStroke(px(dp, width), stroke);
        return shape;
    }

    private static void setStatus(TextView status, String message, int color) {
        statusText = message;
        statusColor = color;
        status.setText(message);
        status.setTextColor(color);
    }

    private static int px(float dp, int value) {
        return Math.round(value * dp);
    }

    static int parse(String value, int fallback) {
        try {
            return Integer.parseInt(value);
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    static Set<String> lines(String text) {
        Set<String> set = new LinkedHashSet<>();
        for (String line : text.split("[\\r\\n,]+")) {
            String t = line.trim();
            if (!t.isEmpty()) set.add(t);
        }
        return set;
    }

    private static Set<String> setOf(Object value, String[] fallback) {
        if (value instanceof Set) return toStrings((Set<?>) value);
        return new LinkedHashSet<>(Arrays.asList(fallback));
    }

    private static Set<String> toStrings(Set<?> set) {
        Set<String> out = new LinkedHashSet<>();
        for (Object o : set) out.add(String.valueOf(o));
        return out;
    }

    private static String join(Set<String> set) {
        String[] sorted = set.toArray(new String[0]);
        Arrays.sort(sorted);
        return String.join("\n", sorted);
    }

    /** Asks the server's /status/server: {version, players} when online, {null, error} if not. */
    private static String[] check(String base) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(base + "/status/server").openConnection();
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            int code = conn.getResponseCode();
            if (code != 200) return new String[] {null, "HTTP " + code};
            JSONObject status = new JSONObject(read(conn.getInputStream())).getJSONObject("status");
            return new String[] {status.optString("version", "?"),
                String.valueOf(status.optInt("playerCount", 0))};
        } catch (Throwable t) {
            return new String[] {null, t.getClass().getSimpleName()
                    + (t.getMessage() == null ? "" : " (" + t.getMessage() + ")")};
        } finally {
            if (conn != null) conn.disconnect();
        }
    }

    private static String read(InputStream in) throws java.io.IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toString("UTF-8");
    }
}
