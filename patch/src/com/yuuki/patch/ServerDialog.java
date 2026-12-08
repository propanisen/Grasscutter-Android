package com.yuuki.patch;

import android.app.Activity;
import android.app.Dialog;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import org.json.JSONObject;

/**
 * Asks for the server at every start and checks that it is online. The last server is filled
 * in, so a tap on Connect is enough, or another address can be entered.
 *
 * <p>Styled after the game's menus with our own shapes and colours only: a cream panel with a
 * gold frame, dark blue text and a rounded yellow button. No artwork from the game is used.
 */
final class ServerDialog {
    private static final int PANEL = 0xFFECE5D8;
    private static final int PANEL_FRAME = 0xFFD3BC8E;
    private static final int FIELD = 0xFFF6F2EA;
    private static final int TEXT = 0xFF3B4255;
    private static final int HINT = 0xFF9C9284;
    private static final int ERROR = 0xFFB5523B;
    private static final int BUTTON_TOP = 0xFFFFD780;
    private static final int BUTTON_BOTTOM = 0xFFF2B134;

    private static Dialog current;
    private static Activity owner;

    private ServerDialog() {}

    /**
     * Shows the dialog on this activity unless it is already up. The game starts with a short
     * splash activity that closes again; the dialog then moves to the next activity.
     */
    static void show(final Activity activity) {
        if (ServerConfig.isConfirmed() || activity == null || activity.isFinishing()) return;
        if (current != null && current.isShowing() && owner != null && !owner.isFinishing()) return;
        try {
            if (current != null) current.dismiss();
        } catch (Throwable ignored) {
        }
        try {
            owner = activity;
            current = build(activity);
            Loader.log("server dialog on " + activity.getClass().getName());
        } catch (Throwable t) {
            current = null;
            Loader.log("dialog failed on " + activity.getClass().getName() + ": " + t);
        }
    }

    /** The activity is going away: forget its dialog so the next activity shows a new one. */
    static void onDestroyed(Activity activity) {
        if (activity == owner) {
            current = null;
            owner = null;
        }
    }

    private static Dialog build(final Activity activity) {
        final float dp = activity.getResources().getDisplayMetrics().density;

        LinearLayout panel = new LinearLayout(activity);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(px(dp, 28), px(dp, 20), px(dp, 28), px(dp, 22));
        panel.setBackground(rounded(PANEL, PANEL_FRAME, dp, 18, 2));

        TextView title = text(activity, "Grasscutter Server", 22, TEXT);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        panel.addView(title);

        View line = new View(activity);
        line.setBackgroundColor(PANEL_FRAME);
        LinearLayout.LayoutParams lineParams =
                new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, px(dp, 1));
        lineParams.setMargins(px(dp, 24), px(dp, 10), px(dp, 24), px(dp, 14));
        panel.addView(line, lineParams);

        final TextView status = text(activity, "Connect to the last server or enter another one.",
                14, HINT);
        status.setGravity(Gravity.CENTER);
        panel.addView(status);

        final EditText host = field(activity, dp, "Server address or IP",
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_URI);
        host.setText(ServerConfig.host());
        panel.addView(host, fieldParams(dp, 14));

        final EditText port = field(activity, dp, "Port", InputType.TYPE_CLASS_NUMBER);
        port.setText(String.valueOf(ServerConfig.port()));
        panel.addView(port, fieldParams(dp, 10));

        final CheckBox https = new CheckBox(activity);
        https.setText("HTTPS");
        https.setTextColor(TEXT);
        https.setButtonTintList(ColorStateList.valueOf(BUTTON_BOTTOM));
        https.setChecked(ServerConfig.https());
        LinearLayout.LayoutParams httpsParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        httpsParams.topMargin = px(dp, 6);
        panel.addView(https, httpsParams);

        final TextView connect = text(activity, "Connect", 18, TEXT);
        connect.setTypeface(Typeface.DEFAULT_BOLD);
        connect.setGravity(Gravity.CENTER);
        GradientDrawable button = new GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM, new int[] {BUTTON_TOP, BUTTON_BOTTOM});
        button.setCornerRadius(px(dp, 26));
        button.setStroke(px(dp, 1), 0xFFC9A55C);
        connect.setBackground(button);
        connect.setClickable(true);
        LinearLayout.LayoutParams connectParams =
                new LinearLayout.LayoutParams(px(dp, 260), px(dp, 52));
        connectParams.gravity = Gravity.CENTER_HORIZONTAL;
        connectParams.topMargin = px(dp, 14);
        panel.addView(connect, connectParams);

        final Dialog dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setContentView(panel);
        dialog.setCancelable(false);
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            window.setDimAmount(0.65f);
            int screen = activity.getResources().getDisplayMetrics().widthPixels;
            window.setLayout(Math.min(px(dp, 520), (int) (screen * 0.9f)),
                    ViewGroup.LayoutParams.WRAP_CONTENT);
        }

        connect.setOnClickListener(v -> {
            final String h = host.getText().toString().trim()
                    .replaceFirst("^https?://", "").replaceAll("/.*$", "");
            final int p;
            try {
                p = Integer.parseInt(port.getText().toString().trim());
            } catch (NumberFormatException e) {
                setStatus(status, "The port must be a number, e.g. 8088.", ERROR);
                return;
            }
            if (h.isEmpty()) {
                setStatus(status, "Please enter the server address or IP.", ERROR);
                return;
            }
            final boolean tls = https.isChecked();
            final String base = ServerConfig.build(h, p, tls);
            connect.setEnabled(false);
            connect.setAlpha(0.6f);
            setStatus(status, "Checking " + base + " ...", TEXT);
            new Thread(() -> {
                final String result = check(base);
                Loader.log("server check " + base + ": " + result);
                activity.runOnUiThread(() -> {
                    connect.setEnabled(true);
                    connect.setAlpha(1f);
                    if (result.startsWith("OK")) {
                        ServerConfig.confirm(h, p, tls);
                        dialog.dismiss();
                        current = null;
                        Toast.makeText(activity, "Grasscutter online: " + result.substring(3),
                                Toast.LENGTH_LONG).show();
                    } else {
                        setStatus(status, "Server not reachable: " + result
                                + "\nCheck the address and that the server is running.", ERROR);
                    }
                });
            }, "gc-server-check").start();
        });

        dialog.show();
        return dialog;
    }

    private static TextView text(Activity activity, String value, int sp, int color) {
        TextView view = new TextView(activity);
        view.setText(value);
        view.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        view.setTextColor(color);
        return view;
    }

    private static EditText field(Activity activity, float dp, String hint, int inputType) {
        EditText field = new EditText(activity);
        field.setHint(hint);
        field.setHintTextColor(HINT);
        field.setTextColor(TEXT);
        field.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        field.setSingleLine(true);
        field.setInputType(inputType);
        field.setPadding(px(dp, 16), px(dp, 10), px(dp, 16), px(dp, 10));
        field.setBackground(rounded(FIELD, PANEL_FRAME, dp, 10, 1));
        return field;
    }

    private static LinearLayout.LayoutParams fieldParams(float dp, int top) {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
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
        status.setText(message);
        status.setTextColor(color);
    }

    private static int px(float dp, int value) {
        return Math.round(value * dp);
    }

    /** Asks the server's /status/server; returns "OK <details>" or the error. */
    private static String check(String base) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(base + "/status/server").openConnection();
            conn.setConnectTimeout(4000);
            conn.setReadTimeout(4000);
            int code = conn.getResponseCode();
            if (code != 200) return "HTTP " + code;
            JSONObject status = new JSONObject(read(conn.getInputStream())).getJSONObject("status");
            return "OK version " + status.optString("version", "?") + ", "
                    + status.optInt("playerCount", 0) + " players online";
        } catch (Throwable t) {
            return t.getClass().getSimpleName()
                    + (t.getMessage() == null ? "" : " (" + t.getMessage() + ")");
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
