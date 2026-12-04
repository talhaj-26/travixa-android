package com.project.travixa.ui.settings;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.project.travixa.R;
import com.project.travixa.data.catalog.room.PublicCatalogDatabase;
import com.project.travixa.data.cloud.CloudProfileRepository;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.auth.LoginActivity;
import com.project.travixa.ui.support.SupportChatActivity;
import com.project.travixa.util.LocalProfile;
import com.project.travixa.util.NotificationPreferences;
import com.project.travixa.util.ThemeSettings;

/** Device-local profile presentation settings and app appearance controls. */
public final class SettingsActivity extends AppCompatActivity implements SessionManager.SessionListener {
    private static final int REQUEST_PROFILE_PHOTO = 7402;
    private SessionManager session;
    private TextView name;
    private TextView email;
    private TextView themeValue;
    private ImageView photo;
    private View profileActions;
    private View signIn;
    private View logout;

    public static Intent intent(android.content.Context context) {
        return new Intent(context, SettingsActivity.class);
    }

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeSettings.apply(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_settings);
        session = SessionManager.get(this);
        session.initialize();
        name = findViewById(R.id.settingsName);
        email = findViewById(R.id.settingsEmail);
        themeValue = findViewById(R.id.settingsThemeValue);
        photo = findViewById(R.id.settingsPhoto);
        profileActions = findViewById(R.id.settingsProfileActions);
        signIn = findViewById(R.id.settingsSignIn);
        logout = findViewById(R.id.settingsLogout);

        MaterialToolbar toolbar = findViewById(R.id.settingsToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        findViewById(R.id.settingsEditName).setOnClickListener(v -> editName());
        findViewById(R.id.settingsEditPhoto).setOnClickListener(v -> choosePhoto());
        findViewById(R.id.settingsRemovePhoto).setOnClickListener(v -> confirmRemovePhoto());
        findViewById(R.id.settingsSignIn).setOnClickListener(v -> startActivity(LoginActivity.intent(this)));
        findViewById(R.id.settingsChooseTheme).setOnClickListener(v -> chooseTheme());
        findViewById(R.id.settingsPrivacy).setOnClickListener(v -> showPrivacy());
        findViewById(R.id.settingsAbout).setOnClickListener(v -> showAbout());
        findViewById(R.id.settingsClearCache).setOnClickListener(v -> confirmClearCache());
        findViewById(R.id.settingsPasswordHelp).setOnClickListener(v -> showPasswordHelp());
        findViewById(R.id.settingsLogout).setOnClickListener(v -> session.logout(done -> finish()));

        MaterialSwitch bookingSwitch = findViewById(R.id.settingsBookingNotifications);
        bookingSwitch.setChecked(NotificationPreferences.bookingUpdates(this));
        bookingSwitch.setOnCheckedChangeListener((button, checked) ->
                NotificationPreferences.setBookingUpdates(this, checked));
        MaterialSwitch chatSwitch = findViewById(R.id.settingsChatNotifications);
        chatSwitch.setChecked(NotificationPreferences.supportReplies(this));
        chatSwitch.setOnCheckedChangeListener((button, checked) ->
                NotificationPreferences.setSupportReplies(this, checked));

        renderTheme();
    }

    @Override protected void onStart() { super.onStart(); session.addListener(this); }
    @Override protected void onStop() { session.removeListener(this); super.onStop(); }
    @Override protected void onResume() {
        super.onResume();
        if (session != null) onSessionChanged(session.getState(), session.getUser());
        renderTheme();
        refreshCloudProfile();
    }

    @Override public void onSessionChanged(SessionManager.State state, UserResponse user) {
        boolean authenticated = state == SessionManager.State.AUTHENTICATED && user != null;
        name.setText(authenticated ? LocalProfile.displayName(this, user) : getString(R.string.drawer_guest));
        email.setText(authenticated ? safe(user.getEmail()) : getString(R.string.settings_guest_body));
        profileActions.setVisibility(authenticated ? View.VISIBLE : View.GONE);
        signIn.setVisibility(authenticated ? View.GONE : View.VISIBLE);
        logout.setVisibility(authenticated ? View.VISIBLE : View.GONE);
        Uri uri = authenticated ? CloudProfileRepository.localPhoto(this) : null;
        if (authenticated && uri != null) Glide.with(this).load(uri).circleCrop().placeholder(R.drawable.bg_image_placeholder).into(photo);
        else photo.setImageResource(R.drawable.ic_profile);
        View remove = findViewById(R.id.settingsRemovePhoto);
        if (remove != null) remove.setVisibility(authenticated && uri != null ? View.VISIBLE : View.GONE);
    }

    private void editName() {
        if (!session.isAuthenticated()) { startActivity(LoginActivity.intent(this)); return; }
        EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(R.string.settings_display_name_hint);
        input.setText(LocalProfile.displayName(this, session.getUser()));
        int pad = (int) (20 * getResources().getDisplayMetrics().density + 0.5f);
        input.setPadding(pad, pad, pad, pad);
        new MaterialAlertDialogBuilder(this).setTitle(R.string.settings_edit_name_title)
                .setMessage(R.string.settings_local_profile_note).setView(input)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.save, (dialog, which) -> {
                    String value = input.getText() == null ? "" : input.getText().toString().trim();
                    if (value.isEmpty()) LocalProfile.setDisplayName(this, "");
                    else LocalProfile.setDisplayName(this, value);
                    CloudProfileRepository.saveDisplayName(this,
                            LocalProfile.displayName(this, session.getUser()));
                    onSessionChanged(session.getState(), session.getUser());
                }).show();
    }

    private void choosePhoto() {
        if (!session.isAuthenticated()) { startActivity(LoginActivity.intent(this)); return; }
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE);
        picker.setType("image/*");
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(picker, REQUEST_PROFILE_PHOTO);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_PROFILE_PHOTO || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
        } catch (SecurityException ignored) {
            // Some providers do not grant persistable access; the upload reads once.
        }
        uploadPhoto(uri);
    }

    private void uploadPhoto(Uri uri) {
        AlertDialog progress = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_photo_uploading)
                .setMessage(R.string.settings_photo_uploading_body)
                .setCancelable(false)
                .show();
        CloudProfileRepository.uploadPhoto(this, uri, new CloudProfileRepository.UploadCallback() {
            @Override public void onSuccess(Uri localUri, String cloudReference, boolean usedStorage) {
                progress.dismiss();
                renderPhoto(localUri);
                new MaterialAlertDialogBuilder(SettingsActivity.this)
                        .setMessage(usedStorage
                                ? R.string.settings_photo_saved_cloud
                                : R.string.settings_photo_saved_backup)
                        .setPositiveButton(R.string.close, null)
                        .show();
            }

            @Override public void onLocalOnly(Uri localUri, String message) {
                progress.dismiss();
                renderPhoto(localUri);
                new MaterialAlertDialogBuilder(SettingsActivity.this)
                        .setMessage(message)
                        .setPositiveButton(R.string.close, null)
                        .show();
            }

            @Override public void onFailure(String message) {
                progress.dismiss();
                new MaterialAlertDialogBuilder(SettingsActivity.this)
                        .setMessage(message)
                        .setPositiveButton(R.string.close, null)
                        .show();
            }
        });
    }

    private void renderPhoto(@Nullable Uri uri) {
        if (photo == null) return;
        if (uri != null) {
            Glide.with(this).load(uri).circleCrop()
                    .placeholder(R.drawable.bg_image_placeholder).into(photo);
        } else {
            photo.setImageResource(R.drawable.ic_profile);
        }
        View remove = findViewById(R.id.settingsRemovePhoto);
        if (remove != null) remove.setVisibility(uri != null ? View.VISIBLE : View.GONE);
    }

    private void refreshCloudProfile() {
        if (!session.isAuthenticated()) return;
        CloudProfileRepository.load(this, (displayName, localUri, cloudReference, fromCloud) -> {
            if (isFinishing() || isDestroyed()) return;
            if (localUri != null) renderPhoto(localUri);
            else if (!fromCloud) renderPhoto(null);
        });
    }

    private void confirmRemovePhoto() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_photo_remove_title)
                .setMessage(R.string.settings_photo_remove_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.settings_photo_remove_action, (dialog, which) ->
                        CloudProfileRepository.removePhoto(this, (success, message) -> {
                            if (isFinishing() || isDestroyed()) return;
                            renderPhoto(null);
                            new MaterialAlertDialogBuilder(this).setMessage(message)
                                    .setPositiveButton(R.string.close, null).show();
                        }))
                .show();
    }

    private void chooseTheme() {
        String[] labels = {getString(R.string.settings_theme_light), getString(R.string.settings_theme_dark), getString(R.string.settings_theme_system)};
        String[] keys = {ThemeSettings.LIGHT, ThemeSettings.DARK, ThemeSettings.SYSTEM};
        String selected = ThemeSettings.get(this);
        int checked = ThemeSettings.DARK.equals(selected) ? 1 : ThemeSettings.SYSTEM.equals(selected) ? 2 : 0;
        new MaterialAlertDialogBuilder(this).setTitle(R.string.settings_theme_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    ThemeSettings.set(this, keys[which]);
                    renderTheme();
                    dialog.dismiss();
                }).setNegativeButton(R.string.cancel, null).show();
    }

    private void renderTheme() {
        if (themeValue == null) return;
        String mode = ThemeSettings.get(this);
        int label = ThemeSettings.DARK.equals(mode) ? R.string.settings_theme_dark
                : ThemeSettings.LIGHT.equals(mode) ? R.string.settings_theme_light : R.string.settings_theme_system;
        themeValue.setText(getString(R.string.settings_theme_current, getString(label)));
    }

    private void showPrivacy() {
        new MaterialAlertDialogBuilder(this).setTitle(R.string.settings_privacy_title)
                .setMessage(R.string.settings_privacy_body).setPositiveButton(R.string.close, null).show();
    }

    private void showAbout() {
        new MaterialAlertDialogBuilder(this).setTitle(R.string.about_title)
                .setMessage(R.string.about_body).setPositiveButton(R.string.close, null).show();
    }

    private void confirmClearCache() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_clear_cache_title)
                .setMessage(R.string.settings_clear_cache_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.settings_clear_cache_action,
                        (dialog, which) -> clearCache())
                .show();
    }

    private void clearCache() {
        new Thread(() -> {
            boolean success;
            try {
                PublicCatalogDatabase.get(getApplicationContext()).clearAllTables();
                Glide.get(getApplicationContext()).clearDiskCache();
                success = true;
            } catch (RuntimeException failure) {
                success = false;
            }
            boolean cleared = success;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                Glide.get(this).clearMemory();
                new MaterialAlertDialogBuilder(this)
                        .setMessage(cleared
                                ? R.string.settings_clear_cache_done
                                : R.string.settings_clear_cache_failed)
                        .setPositiveButton(R.string.close, null)
                        .show();
            });
        }, "travixa-cache-clear").start();
    }

    private void showPasswordHelp() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.settings_password_title)
                .setMessage(R.string.settings_password_body)
                .setNegativeButton(R.string.close, null)
                .setPositiveButton(R.string.settings_password_support, (dialog, which) -> {
                    if (session.isAuthenticated()) {
                        startActivity(SupportChatActivity.customerIntent(this));
                    } else {
                        startActivity(LoginActivity.intent(this));
                    }
                })
                .show();
    }

    private static String safe(String value) { return value == null ? "" : value; }
}

