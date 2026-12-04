package com.gathin.tvhome;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.NetworkRequest;
import android.widget.ImageView;
import android.widget.Toast;

/** Opens the internal TV VPN module when included in this launcher APK. */
final class TvVpnEntry {
    static final String CLIENT = "org.cleantv.clash";
    static final String QUICK = "com.github.kr328.clash.TvQuickActivity";
    private final Activity activity;
    private final ImageView button;
    private final ConnectivityManager connectivity;
    private final String vpnPackage;
    private final boolean embedded;
    private boolean registered, closed, up;
    private final ConnectivityManager.NetworkCallback callback = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network network) { refresh(); }
        @Override public void onLost(Network network) { refresh(); }
        @Override public void onCapabilitiesChanged(Network network, NetworkCapabilities capabilities) { refresh(); }
    };

    TvVpnEntry(Activity activity) {
        this.activity = activity;
        embedded = activity.getResources().getBoolean(R.bool.ts_vpn_embedded);
        vpnPackage = embedded ? activity.getPackageName() : CLIENT;
        connectivity = (ConnectivityManager) activity.getSystemService(Activity.CONNECTIVITY_SERVICE);
        button = new ImageView(activity);
        button.setId(R.id.ts_vpn_button);
        button.setFocusable(true);
        button.setPadding(dp(7), dp(7), dp(7), dp(7));
        button.setOnClickListener(v -> {
            try {
                activity.startActivity(new Intent().setComponent(new ComponentName(vpnPackage, QUICK)));
            } catch (android.content.ActivityNotFoundException | SecurityException e) {
                Toast.makeText(activity, R.string.ts_network_client_missing, Toast.LENGTH_LONG).show();
            }
        });
        button.setOnFocusChangeListener((v, focused) -> {
            GradientDrawable background = new GradientDrawable();
            background.setColor(focused ? 0xff303540 : 0);
            background.setCornerRadius(dp(22)); button.setBackground(background); draw();
        });
        if (connectivity != null) try {
            connectivity.registerNetworkCallback(new NetworkRequest.Builder()
                    .addTransportType(NetworkCapabilities.TRANSPORT_VPN)
                    .removeCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN).build(), callback);
            registered = true;
        } catch (RuntimeException ignored) { }
        refresh();
    }

    ImageView view() { return button; }

    void resume() {
        refresh();
        if (embedded) {
            android.content.SharedPreferences hint = activity.getSharedPreferences("tv_vpn_wake", Activity.MODE_PRIVATE);
            if (!hint.getBoolean("wanted", false)
                    || hint.getInt("boot", -1) != android.provider.Settings.Global.getInt(activity.getContentResolver(), "boot_count", -2)) return;
        }
        try {
            activity.getPackageManager().getPackageInfo(vpnPackage, 0);
            activity.sendBroadcast(new Intent(vpnPackage + ".TV_WAKE")
                    .setComponent(new ComponentName(vpnPackage, "com.github.kr328.clash.TvWakeReceiver")));
        } catch (PackageManager.NameNotFoundException | SecurityException ignored) { }
    }

    private void refresh() {
        if (closed) return;
        boolean vpn = false;
        if (connectivity != null) try {
            for (Network network : connectivity.getAllNetworks()) {
                NetworkCapabilities capabilities = connectivity.getNetworkCapabilities(network);
                if (capabilities != null && capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) { vpn = true; break; }
            }
        } catch (RuntimeException ignored) { }
        final boolean value = vpn;
        activity.runOnUiThread(() -> { if (!closed) { up = value; draw(); } });
    }

    private void draw() {
        button.setImageDrawable(new Shield(button.hasFocus() ? 0xfff1f3f4 : 0xffa1a5ab, up));
        button.setContentDescription(activity.getString(up ? R.string.ts_network_connected : R.string.ts_network_disconnected));
    }

    void close() {
        closed = true;
        if (registered && connectivity != null) try { connectivity.unregisterNetworkCallback(callback); }
        catch (RuntimeException ignored) { }
        registered = false;
    }

    private int dp(int value) { return Math.round(value * activity.getResources().getDisplayMetrics().density); }

    private static final class Shield extends Drawable {
        final int color; final boolean connected;
        final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Shield(int color, boolean connected) { this.color = color; this.connected = connected; }
        @Override public void draw(Canvas canvas) {
            int saved = canvas.save();
            canvas.translate(getBounds().left, getBounds().top);
            canvas.scale(getBounds().width() / 24f, getBounds().height() / 24f);
            paint.setColor(color); paint.setStrokeWidth(1.5f); paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeCap(Paint.Cap.ROUND); paint.setStrokeJoin(Paint.Join.ROUND);
            Path shield = new Path(); shield.moveTo(11, 2); shield.lineTo(20, 6); shield.lineTo(19, 14);
            shield.quadTo(17, 19, 11, 22); shield.quadTo(5, 19, 3, 14); shield.lineTo(2, 6); shield.close();
            canvas.drawPath(shield, paint);
            paint.setColor(connected ? 0xff59d986 : color);
            canvas.drawLine(7, 12, 10, 15, paint); canvas.drawLine(10, 15, 15, 9, paint);
            canvas.restoreToCount(saved);
        }
        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter colorFilter) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
