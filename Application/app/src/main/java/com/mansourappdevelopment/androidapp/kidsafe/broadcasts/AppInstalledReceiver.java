package com.mansourappdevelopment.androidapp.kidsafe.broadcasts;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.util.Log;

import androidx.annotation.NonNull;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.mansourappdevelopment.androidapp.kidsafe.models.App;
import com.mansourappdevelopment.androidapp.kidsafe.models.AppApprovalRequest;
import com.mansourappdevelopment.androidapp.kidsafe.models.Policy;
import com.mansourappdevelopment.androidapp.kidsafe.utils.AppFilterUtils;
import com.mansourappdevelopment.androidapp.kidsafe.utils.Constant;

import java.util.ArrayList;

public class AppInstalledReceiver extends BroadcastReceiver {
    private static final String TAG = "AppInstalledReceiver";
    private final FirebaseUser user;
    private final DatabaseReference childRef;
    private final String uid;

    public AppInstalledReceiver(FirebaseUser user) {
        this.user = user;
        uid = user.getUid();
        childRef = FirebaseDatabase.getInstance().getReference("users")
                .child(Constant.DB_CHILDS).child(uid);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent.getData() == null) return;
        String componentPackage = intent.getData().getSchemeSpecificPart();

        PackageManager pm = context.getPackageManager();
        String packageName = componentPackage;
        String appName = componentPackage;
        try {
            ApplicationInfo info = pm.getApplicationInfo(componentPackage, 0);
            if (!AppFilterUtils.shouldShowInAppLocking(context, info, pm)) {
                Log.i(TAG, "Ignoring default or service package: " + componentPackage);
                return;
            }
            packageName = info.packageName;
            appName = (String) info.loadLabel(pm);
        } catch (PackageManager.NameNotFoundException e) {
            Log.w(TAG, "Package not found: " + componentPackage);
        }

        Log.i(TAG, "App installed: " + packageName);

        final String finalPackageName = packageName;
        final String finalAppName = appName;

        // Read current policy to decide whether approval is required before syncing
        childRef.child(Constant.DB_POLICY).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                Policy policy = snapshot.exists() ? snapshot.getValue(Policy.class) : null;
                boolean requiresApproval = policy != null && policy.isAppApprovalRequired();

                if (requiresApproval) {
                    submitApprovalRequest(finalPackageName, finalAppName);
                    // Block the app immediately via policy until admin approves
                    addAppAsBlocked(finalPackageName, finalAppName);
                } else {
                    addAppAsAllowed(finalPackageName, finalAppName);
                }
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                addAppAsAllowed(finalPackageName, finalAppName);
            }
        });
    }

    // Sends an approval request to the admin-visible queue in Firebase
    private void submitApprovalRequest(String packageName, String appName) {
        AppApprovalRequest request = new AppApprovalRequest(packageName, appName);
        String key = childRef.child(Constant.DB_APP_APPROVAL_QUEUE).push().getKey();
        if (key != null) {
            childRef.child(Constant.DB_APP_APPROVAL_QUEUE).child(key).setValue(request);
            Log.i(TAG, "Approval request submitted for: " + packageName);
        }
    }

    // Adds the app as blocked (admin-approval mode) and syncs the apps list
    private void addAppAsBlocked(String packageName, String appName) {
        App newApp = new App(appName, packageName, true);
        appendToAppsList(newApp);
    }

    // Adds the app as allowed (no approval required) and syncs the apps list
    private void addAppAsAllowed(String packageName, String appName) {
        App newApp = new App(appName, packageName, false);
        appendToAppsList(newApp);
    }

    private void appendToAppsList(final App newApp) {
        childRef.child(Constant.DB_APPS).addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                ArrayList<App> apps = new ArrayList<>();
                for (DataSnapshot child : snapshot.getChildren()) {
                    App app = child.getValue(App.class);
                    if (app != null) apps.add(app);
                }
                // Avoid duplicate entries for the same package
                apps.removeIf(a -> newApp.getPackageName().equals(a.getPackageName()));
                apps.add(newApp);
                childRef.child(Constant.DB_APPS).setValue(apps);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Failed to read apps list: " + error.getMessage());
            }
        });
    }
}
