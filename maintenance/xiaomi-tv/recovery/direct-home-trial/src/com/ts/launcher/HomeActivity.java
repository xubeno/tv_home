package com.ts.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.TextView;

/** Local Home bridge: forwards to the existing installation without migrating its data. */
public final class HomeActivity extends Activity {
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setWindowAnimations(0);
    }
    @Override public void onResume() {
        super.onResume();
        try {
            startActivity(new Intent(Intent.ACTION_MAIN)
                    .setComponent(new ComponentName("com.gathin.tvhome", "com.gathin.tvhome.MainActivity"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED));
            overridePendingTransition(0, 0);
        } catch (RuntimeException failure) {
            TextView message = new TextView(this);
            message.setGravity(Gravity.CENTER);
            message.setTextSize(24);
            message.setText("客厅桌面暂时无法打开，请在电脑运行恢复脚本。");
            setContentView(message);
        }
    }
    @Override public void onBackPressed() { /* Home stays available if its target is unavailable. */ }
}
