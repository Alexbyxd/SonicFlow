package com.alexbyxd.sonicflow.update;

import android.app.Activity;
import android.app.DownloadManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Environment;
import android.util.Log;
import android.view.View;

import com.alexbyxd.sonicflow.R;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

public class UpdateManager {

    private static final String TAG = "UpdateManager";
    private static final String GITHUB_OWNER = "Alexbyxd";
    private static final String GITHUB_REPO = "SonicFlow";

    private final Context context;
    private final GitHubReleaseClient client;

    public UpdateManager(Context context) {
        this.context = context.getApplicationContext();
        this.client = new GitHubReleaseClient(GITHUB_OWNER, GITHUB_REPO);
    }

    // -----------------------------------------------------
    // CHECK FOR UPDATE
    // -----------------------------------------------------
    public void checkForUpdate(View rootView, String currentVersion) {
        showSnackbarAnchored(rootView, context.getString(R.string.update_checking), Snackbar.LENGTH_SHORT);

        new Thread(() -> {
            final GitHubReleaseClient.ReleaseInfo release = client.getLatestRelease(); // ✅ FIXED (final variable)

            if (release == null) {
                runOnUi(() ->
                        showSnackbarAnchored(
                                rootView,
                                context.getString(R.string.update_check_failed),
                                Snackbar.LENGTH_LONG
                        )
                );
                return;
            }

            boolean isNewer = VersionUtils.isNewer(release.tagName, currentVersion);

            runOnUi(() -> {
                if (isNewer) {
                    promptUpdate(rootView, release);
                } else {
                    showSnackbarAnchored(
                            rootView,
                            context.getString(R.string.update_up_to_date),
                            Snackbar.LENGTH_LONG
                    );
                }
            });
        }).start();
    }

    // -----------------------------------------------------
    // UPDATE PROMPT
    // -----------------------------------------------------
    private void promptUpdate(View rootView, GitHubReleaseClient.ReleaseInfo release) {
        String message = context.getString(R.string.update_dialog_intro, release.tagName);

        if (release.changelog != null && !release.changelog.isEmpty()) {
            String changelog = release.changelog.length() > 400
                    ? release.changelog.substring(0, 400) + "..."
                    : release.changelog;
            message += context.getString(R.string.update_dialog_whats_new) + changelog;
        }

        Activity host = getActivityIfPossible();
        MaterialAlertDialogBuilder builder = new MaterialAlertDialogBuilder(
                host != null ? host : rootView.getContext()
        )
                .setTitle(R.string.update_dialog_title)
                .setMessage(message)
                .setPositiveButton(R.string.update_dialog_update_now, (dialog, which) -> {
                    startDownload(rootView, release.apkUrl);
                })
                .setNegativeButton(R.string.update_dialog_later, null);

        runOnUi(builder::show);
    }

    // -----------------------------------------------------
    // START APK DOWNLOAD
    // -----------------------------------------------------
    private void startDownload(View rootView, String apkUrl) {
        try {

            DownloadManager dm = (DownloadManager) context.getSystemService(Context.DOWNLOAD_SERVICE);
            if (dm == null) {
                runOnUi(() -> showSnackbarAnchored(
                        rootView,
                        context.getString(R.string.update_download_manager_unavailable),
                        Snackbar.LENGTH_LONG
                ));
                return;
            }

            Uri uri = Uri.parse(apkUrl);
            DownloadManager.Request request = new DownloadManager.Request(uri);

            request.setTitle(context.getString(R.string.update_download_title));
            request.setDescription(context.getString(R.string.update_download_description));
            request.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);

            String filename = "SonicFlow-update.apk";
            request.setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, filename);

            long downloadId = dm.enqueue(request);

            SharedPreferences prefs = context.getSharedPreferences("update_prefs", Context.MODE_PRIVATE);
            prefs.edit()
                    .putLong("download_id", downloadId)
                    .putString("download_filename", filename)
                    .apply();

            runOnUi(() -> {
                Snackbar sb = makeAnchoredSnackbar(
                        rootView,
                        context.getString(R.string.update_downloading),
                        Snackbar.LENGTH_LONG
                );
                sb.setAction(R.string.update_view, v -> {
                    Intent intent = new Intent(DownloadManager.ACTION_VIEW_DOWNLOADS);
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    context.startActivity(intent);
                });
                sb.show();
            });

        } catch (Exception e) {
            Log.e(TAG, "Download failed", e);
            runOnUi(() ->
                    showSnackbarAnchored(
                            rootView,
                            context.getString(R.string.update_download_failed),
                            Snackbar.LENGTH_LONG
                    )
            );
        }
    }

    // -----------------------------------------------------
    // UI HELPERS
    // -----------------------------------------------------
    private void runOnUi(Runnable r) {
        Activity a = getActivityIfPossible();
        if (a != null) {
            a.runOnUiThread(r);
        } else {
            new android.os.Handler(android.os.Looper.getMainLooper()).post(r);
        }
    }

    private Snackbar makeAnchoredSnackbar(View rootView, String msg, int duration) {
        return Snackbar.make(rootView, msg, duration);
    }

    private void showSnackbarAnchored(View rootView, String msg, int duration) {
        runOnUi(() -> com.alexbyxd.sonicflow.ui.SnackbarController.INSTANCE.showMessage(msg));
    }

    private Activity getActivityIfPossible() {
        if (context instanceof Activity) return (Activity) context;
        return null;
    }
}
