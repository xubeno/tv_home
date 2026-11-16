package com.gathin.tvhome;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.os.Looper;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.accessibility.AccessibilityEvent;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.Robolectric;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;
import org.robolectric.shadows.ShadowAccessibilityService;
import static org.robolectric.Shadows.shadowOf;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28, shadows=CleanHomeControllerTest.BoundServiceShadow.class)
public class CleanHomeControllerTest {
    // A real bound service gets its info through AccessibilityManager's Binder connection.
    @Implements(AccessibilityService.class)
    public static class BoundServiceShadow extends ShadowAccessibilityService {
        private AccessibilityServiceInfo info;
        @Implementation protected AccessibilityServiceInfo getServiceInfo() { return info; }
        @Implementation protected void setServiceInfo(AccessibilityServiceInfo value) { info = value; }
    }
    private HomeKeyService service;
    private CleanHomeController controller;

    @Before public void enterExternalApp() {
        service = Robolectric.buildService(HomeKeyService.class).create().get();
        CleanHomeMode.prefs(service).edit().clear().putBoolean("enabled", true).commit();
        service.setServiceInfo(new AccessibilityServiceInfo());
        controller = new CleanHomeController(service);
        controller.connect();
        ActivityInfo app = new ActivityInfo();
        app.packageName = "example.video";
        app.name = "example.video.PlayerActivity";
        shadowOf(service.getPackageManager()).addOrUpdateActivity(app);
        AccessibilityEvent event = AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED);
        event.setPackageName(app.packageName);
        event.setClassName(app.name);
        controller.window(event);
        event.recycle();
    }

    @After public void disconnect() {
        CleanHomeController.resumed(service, false);
        controller.destroy();
    }

    @Test public void homeRemainsFilteredInsideAppsAndOpensCleanDirectly() {
        assertTrue((service.getServiceInfo().flags
                & AccessibilityServiceInfo.FLAG_REQUEST_FILTER_KEY_EVENTS) != 0);
        long now = SystemClock.uptimeMillis();
        assertTrue(controller.key(key(now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_HOME)));
        assertTrue(controller.key(key(now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_HOME)));
        shadowOf(Looper.getMainLooper()).idle();
        Intent opened = shadowOf(service).getNextStartedActivity();
        assertNotNull(opened);
        assertEquals(MainActivity.class.getName(), opened.getComponent().getClassName());
        assertTrue(shadowOf(service).getGlobalActionsPerformed().isEmpty());
    }

    @Test public void appNavigationBackVolumeAndMediaPassThrough() {
        long now = SystemClock.uptimeMillis();
        for (int code : new int[]{KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
                KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER,
                KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE}) {
            assertFalse(controller.key(key(now, KeyEvent.ACTION_DOWN, code)));
            assertFalse(controller.key(key(now, KeyEvent.ACTION_UP, code)));
        }
        assertTrue(shadowOf(service).getGlobalActionsPerformed().isEmpty());
        assertNull(shadowOf(service).getNextStartedActivity());
    }

    private KeyEvent key(long now, int action, int code) {
        return new KeyEvent(now, now, action, code, 0, 0, 1, 0);
    }
}
