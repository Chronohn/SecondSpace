package app.secondspace;

import android.app.admin.DeviceAdminReceiver;
import android.app.admin.DevicePolicyManager;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;

public class AdminReceiver extends DeviceAdminReceiver {
    static final String ACTION_CLONE = "app.secondspace.CLONE";

    @Override
    public void onProfileProvisioningComplete(Context context, Intent intent) {
        setUpProfile(context);
    }

    /** Runs inside the work profile only. Safe to call more than once. */
    static void setUpProfile(Context context) {
        DevicePolicyManager dpm = context.getSystemService(DevicePolicyManager.class);
        if (!dpm.isProfileOwnerApp(context.getPackageName())) return;
        ComponentName admin = new ComponentName(context, AdminReceiver.class);
        dpm.setProfileName(admin, "Second Space");
        dpm.setProfileEnabled(admin);
        context.getPackageManager().setComponentEnabledSetting(
                new ComponentName(context, CloneActivity.class),
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP);
        IntentFilter filter = new IntentFilter(ACTION_CLONE);
        filter.addCategory(Intent.CATEGORY_DEFAULT);
        dpm.addCrossProfileIntentFilter(admin, filter, DevicePolicyManager.FLAG_PARENT_CAN_ACCESS_MANAGED);
    }
}
