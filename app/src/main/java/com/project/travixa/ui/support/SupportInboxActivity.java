package com.project.travixa.ui.support;

import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;

import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.firebase.firestore.ListenerRegistration;
import com.project.travixa.R;
import com.project.travixa.data.cloud.SupportChatRepository;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.common.BaseActivity;

/**
 * Claim-gated administrator support inbox.
 *
 * <p>The trusted authorization boundary is the Firebase {@code admin} custom
 * claim checked from a freshly refreshed ID token, plus the Firestore rules.
 * Hiding or showing this screen is only a usability convenience.</p>
 */
public class SupportInboxActivity extends BaseActivity {

    private RecyclerView list;
    private View emptyView;
    private ProgressBar loadingView;
    private SupportConversationAdapter adapter;
    private ListenerRegistration registration;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_support_inbox);

        MaterialToolbar toolbar = findViewById(R.id.inboxToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        list = findViewById(R.id.inboxList);
        emptyView = findViewById(R.id.inboxEmpty);
        loadingView = findViewById(R.id.inboxLoading);

        adapter = new SupportConversationAdapter(conversation ->
                startActivity(SupportChatActivity.adminIntent(this, conversation.id,
                        conversation.customerName, conversation.customerEmail)));
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        loadingView.setVisibility(View.VISIBLE);

        // Defence in depth: the trusted boundary is the Firebase `admin`
        // custom claim plus the Firestore rules, but we also require the
        // Spring session role so a Firebase-only identity can never open the
        // inbox on its own.
        UserResponse user = SessionManager.get(this).getUser();
        boolean springAdmin = user != null && user.getRole() != null
                && "ADMIN".equalsIgnoreCase(user.getRole());
        if (!springAdmin) {
            showDenied();
            return;
        }

        SupportChatRepository.checkAdmin(admin -> {
            if (isFinishing() || isDestroyed()) {
                return;
            }
            if (!admin) {
                showDenied();
                return;
            }
            listen();
        });
    }

    private void showDenied() {
        loadingView.setVisibility(View.GONE);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.support_admin_denied_title)
                .setMessage(R.string.support_admin_denied_body)
                .setPositiveButton(R.string.close, (dialog, which) -> finish())
                .setCancelable(false)
                .show();
    }

    private void listen() {
        registration = SupportChatRepository.listenAllConversations(
                new SupportChatRepository.ConversationsListener() {
                    @Override public void onConversations(
                            java.util.List<SupportChatRepository.Conversation> conversations) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        loadingView.setVisibility(View.GONE);
                        adapter.submit(conversations);
                        emptyView.setVisibility(
                                conversations.isEmpty() ? View.VISIBLE : View.GONE);
                    }

                    @Override public void onError(String message) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        loadingView.setVisibility(View.GONE);
                        emptyView.setVisibility(View.VISIBLE);
                        new MaterialAlertDialogBuilder(SupportInboxActivity.this)
                                .setTitle(R.string.support_inbox_title)
                                .setMessage(message)
                                .setPositiveButton(R.string.close, null)
                                .show();
                    }
                });
    }

    @Override
    protected void onDestroy() {
        if (registration != null) {
            registration.remove();
            registration = null;
        }
        super.onDestroy();
    }
}
