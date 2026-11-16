package com.gathin.tvhome;

import android.Manifest;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.RuntimeEnvironment;
import org.robolectric.Shadows;
import org.robolectric.annotation.Config;
import static org.junit.Assert.*;

@RunWith(RobolectricTestRunner.class)
@Config(sdk=28)
public class PermissionProbeTest {
    @Test public void reportsPermissionRevocationAfterGrant() throws Exception {
        android.app.Application app = RuntimeEnvironment.getApplication();
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.WRITE_SECURE_SETTINGS);
        assertTrue(CleanReceiver.permissionState(app).getBoolean(Manifest.permission.WRITE_SECURE_SETTINGS));
        Shadows.shadowOf(app).denyPermissions(Manifest.permission.WRITE_SECURE_SETTINGS);
        assertFalse(CleanReceiver.permissionState(app).getBoolean(Manifest.permission.WRITE_SECURE_SETTINGS));
    }
}
