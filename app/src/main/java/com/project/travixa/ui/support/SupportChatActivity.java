package com.project.travixa.ui.support;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputLayout;
import com.google.firebase.firestore.ListenerRegistration;
import com.project.travixa.R;
import com.project.travixa.data.cloud.FirebaseAuthGate;
import com.project.travixa.data.cloud.SupportChatRepository;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.common.BaseActivity;

/**
 * Real-time support thread.
 *
 * <p>In customer mode the conversation belongs to the signed-in customer. In
 * admin mode the activity is opened from the claim-gated inbox and re-verifies
 * the trusted {@code admin} claim before reading or writing.</p>
 */
public class SupportChatActivity extends BaseActivity {

    private static final String EXTRA_CONVERSATION_ID = "com.project.travixa.extra.CONVERSATION_ID";
    private static final String EXTRA_ADMIN_MODE = "com.project.travixa.extra.SUPPORT_ADMIN";
    private static final String EXTRA_CUSTOMER_NAME = "com.project.travixa.extra.SUPPORT_CUSTOMER";
    private static final String EXTRA_CUSTOMER_EMAIL = "com.project.travixa.extra.SUPPORT_EMAIL";

    public static Intent customerIntent(Context context) {
        return new Intent(context, SupportChatActivity.class);
    }

    public static Intent adminIntent(Context context, String conversationId, String customerName,
            String customerEmail) {
        return new Intent(context, SupportChatActivity.class)
                .putExtra(EXTRA_CONVERSATION_ID, conversationId)
                .putExtra(EXTRA_ADMIN_MODE, true)
                .putExtra(EXTRA_CUSTOMER_NAME, customerName)
                .putExtra(EXTRA_CUSTOMER_EMAIL, customerEmail);
    }

    private ActivityResultLauncher<Intent> loginLauncher;

    private RecyclerView messagesView;
    private ChatMessageAdapter adapter;
    private TextInputLayout inputLayout;
    private EditText input;
    private MaterialButton sendButton;
    private MaterialButton resolveButton;
    private TextView statusView;
    private TextView subtitleView;
    private View emptyView;
    private ProgressBar loadingView;

    private SessionManager session;
    private ListenerRegistration messagesRegistration;
    private ListenerRegistration conversationRegistration;

    private boolean adminMode;
    private boolean loaded;
    private boolean sending;
    private String conversationId;
    private String customerName;
    private String customerEmail;
    private String status = SupportChatRepository.STATUS_OPEN;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_support_chat);

        session = SessionManager.get(this);
        adminMode = getIntent().getBooleanExtra(EXTRA_ADMIN_MODE, false);
        customerName = getIntent().getStringExtra(EXTRA_CUSTOMER_NAME);
        customerEmail = getIntent().getStringExtra(EXTRA_CUSTOMER_EMAIL);

        MaterialToolbar toolbar = findViewById(R.id.supportToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        messagesView = findViewById(R.id.supportMessages);
        inputLayout = findViewById(R.id.supportInputLayout);
        input = findViewById(R.id.supportInput);
        sendButton = findViewById(R.id.supportSend);
        resolveButton = findViewById(R.id.supportResolve);
        statusView = findViewById(R.id.supportStatus);
        subtitleView = findViewById(R.id.supportSubtitle);
        emptyView = findViewById(R.id.supportEmpty);
        loadingView = findViewById(R.id.supportLoading);

        adapter = new ChatMessageAdapter(adminMode, customerName);
        messagesView.setLayoutManager(new LinearLayoutManager(this));
        messagesView.setAdapter(adapter);
        sendButton.setOnClickListener(v -> send());
        resolveButton.setOnClickListener(v -> toggleStatus());

        loginLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (session.isAuthenticated()) {
                        startCustomerConversation();
                    } else {
                        finish();
                    }
                });

        if (adminMode) {
            conversationId = getIntent().getStringExtra(EXTRA_CONVERSATION_ID);
            if (conversationId == null || conversationId.trim().isEmpty()) {
                finish();
                return;
            }
            toolbar.setTitle(safe(customerName, getString(R.string.support_title)));
            subtitleView.setText(safe(customerEmail, getString(R.string.support_subtitle)));
            verifyAdminAndLoad();
        } else {
            requireSession(session, loginLauncher, this::startCustomerConversation);
        }
    }

    private void verifyAdminAndLoad() {
        loadingView.setVisibility(View.VISIBLE);
        SupportChatRepository.checkAdmin(admin -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (!admin) {
                loadingView.setVisibility(View.GONE);
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.support_admin_denied_title)
                        .setMessage(R.string.support_admin_denied_body)
                        .setPositiveButton(R.string.close, (dialog, which) -> finish())
                        .setCancelable(false)
                        .show();
                return;
            }
            resolveButton.setVisibility(View.VISIBLE);
            loadConversation();
        });
    }

    private void startCustomerConversation() {
        if (!session.isAuthenticated()) {
            finish();
            return;
        }
        loadingView.setVisibility(View.VISIBLE);
        SupportChatRepository.start(this, new SupportChatRepository.StartCallback() {
            @Override public void onReady(String id, String firebaseUid) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                conversationId = id;
                loadConversation();
            }

            @Override public void onFailure(String message) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                loadingView.setVisibility(View.GONE);
                showError(message);
            }
        });
    }

    private void loadConversation() {
        if (conversationId == null) {
            return;
        }
        messagesRegistration = SupportChatRepository.listenMessages(conversationId,
                new SupportChatRepository.MessagesListener() {
                    @Override public void onMessages(java.util.List<SupportChatRepository.ChatMessage> messages) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        loaded = true;
                        loadingView.setVisibility(View.GONE);
                        adapter.submit(messages);
                        emptyView.setVisibility(messages.isEmpty() ? View.VISIBLE : View.GONE);
                        if (!messages.isEmpty()) {
                            messagesView.scrollToPosition(messages.size() - 1);
                            if (adminMode) {
                                SupportChatRepository.markAdminRead(conversationId);
                            } else {
                                SupportChatRepository.markCustomerRead(conversationId);
                            }
                        }
                    }

                    @Override public void onError(String message) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        loadingView.setVisibility(View.GONE);
                        if (!loaded) {
                            showError(message);
                        }
                    }
                });

        conversationRegistration = SupportChatRepository.listenConversation(conversationId,
                new SupportChatRepository.ConversationListener() {
                    @Override public void onConversation(SupportChatRepository.Conversation conversation) {
                        if (isFinishing() || isDestroyed() || conversation == null) {
                            return;
                        }
                        status = conversation.status == null
                                ? SupportChatRepository.STATUS_OPEN : conversation.status;
                        if (adminMode) {
                            customerName = conversation.customerName;
                            customerEmail = conversation.customerEmail;
                            subtitleView.setText(safe(customerEmail, getString(R.string.support_subtitle)));
                        }
                        renderStatus();
                    }

                    @Override public void onError(String message) {
                        // Message loading already reports connectivity problems.
                    }
                });
    }

    private void renderStatus() {
        boolean resolved = SupportChatRepository.STATUS_RESOLVED.equalsIgnoreCase(status);
        statusView.setText(resolved
                ? R.string.support_status_resolved : R.string.support_status_open);
        statusView.setBackgroundResource(resolved
                ? R.drawable.bg_status_cancelled : R.drawable.bg_status_pending);
        statusView.setTextColor(getColor(resolved ? R.color.ink_muted : R.color.warning));
        if (adminMode) {
            resolveButton.setText(resolved
                    ? R.string.support_reopen_action : R.string.support_resolve_action);
        }
    }

    private void toggleStatus() {
        if (!adminMode || conversationId == null) {
            return;
        }
        boolean resolved = SupportChatRepository.STATUS_RESOLVED.equalsIgnoreCase(status);
        new MaterialAlertDialogBuilder(this)
                .setTitle(resolved ? R.string.support_reopen_title : R.string.support_resolve_title)
                .setMessage(resolved ? R.string.support_reopen_body : R.string.support_resolve_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(resolved
                                ? R.string.support_reopen_action : R.string.support_resolve_action,
                        (dialog, which) -> SupportChatRepository.setStatus(conversationId,
                                resolved ? SupportChatRepository.STATUS_OPEN
                                        : SupportChatRepository.STATUS_RESOLVED,
                                new SupportChatRepository.ActionCallback() {
                                    @Override public void onSuccess() {
                                        // The conversation listener updates the badge.
                                    }

                                    @Override public void onFailure(String message) {
                                        if (!isFinishing() && !isDestroyed()) {
                                            showError(message);
                                        }
                                    }
                                }))
                .show();
    }

    private void send() {
        if (sending || conversationId == null) {
            return;
        }
        String text = input.getText() == null ? "" : input.getText().toString().trim();
        if (text.isEmpty()) {
            inputLayout.setError(getString(R.string.support_input_hint));
            return;
        }
        inputLayout.setError(null);
        String uid = FirebaseAuthGate.uid();
        if (uid == null) {
            showError(getString(R.string.support_unavailable));
            return;
        }

        sending = true;
        sendButton.setEnabled(false);
        sendButton.setText(R.string.support_sending);
        SupportChatRepository.ActionCallback callback = new SupportChatRepository.ActionCallback() {
            @Override public void onSuccess() {
                sending = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                input.setText("");
                sendButton.setEnabled(true);
                sendButton.setText(R.string.support_send);
            }

            @Override public void onFailure(String message) {
                sending = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                sendButton.setEnabled(true);
                sendButton.setText(R.string.support_send);
                showError(message);
            }
        };
        if (adminMode) {
            SupportChatRepository.sendAdminMessage(conversationId, uid, text, callback);
        } else {
            SupportChatRepository.sendCustomerMessage(conversationId, uid, text, callback);
        }
    }

    private void showError(String message) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.support_title)
                .setMessage(safe(message, getString(R.string.support_load_failed)))
                .setPositiveButton(R.string.close, null)
                .show();
    }

    @Override
    protected void onDestroy() {
        if (messagesRegistration != null) {
            messagesRegistration.remove();
            messagesRegistration = null;
        }
        if (conversationRegistration != null) {
            conversationRegistration.remove();
            conversationRegistration = null;
        }
        super.onDestroy();
    }

    private static String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }
}
