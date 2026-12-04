package com.project.travixa.data.cloud;

import android.content.Context;

import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.SetOptions;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.Timestamp;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Firestore-backed customer support conversations.
 *
 * <p>Each TRAVIXA customer gets one deterministic conversation per
 * Firebase identity plus Spring account pair, so switching accounts on a shared
 * device never exposes another customer's thread. Messages live in the
 * {@code messages} subcollection and are ordered by their server timestamp.</p>
 *
 * <p>All access requires a Firebase identity. The hardened rules in
 * {@code firebase/firestore.rules} scope customer reads and writes to their own
 * conversation and allow administrator access only through the trusted
 * {@code admin == true} custom claim.</p>
 */
public final class SupportChatRepository {

    public static final String STATUS_OPEN = "OPEN";
    public static final String STATUS_RESOLVED = "RESOLVED";
    public static final String ROLE_CUSTOMER = "CUSTOMER";
    public static final String ROLE_ADMIN = "ADMIN";
    public static final String ROLE_SYSTEM = "SYSTEM";

    public static final String WELCOME_TEXT = "Welcome to TRAVIXA Support! Thank you for contacting us."
            + " Your message has been received successfully. Our support team will review your request"
            + " and get back to you as soon as possible. Please wait for our response."
            + " Thank you for your patience!";

    private static final String WELCOME_SENDER = "travixa-support";
    private static final String COLLECTION = "conversations";
    private static final String MESSAGES = "messages";

    public interface StartCallback {
        void onReady(String conversationId, String firebaseUid);
        void onFailure(String message);
    }

    public interface MessagesListener {
        void onMessages(List<ChatMessage> messages);
        void onError(String message);
    }

    public interface ConversationListener {
        void onConversation(Conversation conversation);
        void onError(String message);
    }

    public interface ConversationsListener {
        void onConversations(List<Conversation> conversations);
        void onError(String message);
    }

    public interface UnreadListener {
        void onUnread(int count);
    }

    public interface ActionCallback {
        void onSuccess();
        void onFailure(String message);
    }

    public interface AdminCheck {
        void onResult(boolean admin);
    }

    /** Removes an unread listener even if authentication was still pending. */
    public static final class UnreadSubscription {
        private ListenerRegistration registration;
        private boolean cancelled;

        public void remove() {
            cancelled = true;
            if (registration != null) {
                registration.remove();
                registration = null;
            }
        }
    }

    public static final class ChatMessage {
        public String id;
        public String senderUid;
        public String senderRole;
        public String text;
        public Timestamp createdAt;
        public boolean read;

        public boolean isAdmin() {
            return ROLE_ADMIN.equalsIgnoreCase(senderRole);
        }

        /** Support-side messages include the one-time automated welcome note. */
        public boolean isSupport() {
            return isAdmin() || ROLE_SYSTEM.equalsIgnoreCase(senderRole);
        }
    }

    public static final class Conversation {
        public String id;
        public String customerUid;
        public String customerName;
        public String customerEmail;
        public String subject;
        public String status;
        public String lastMessagePreview;
        public Timestamp lastMessageAt;
        public Timestamp createdAt;
        public long unreadForCustomer;
        public long unreadForAdmin;

        public boolean isResolved() {
            return STATUS_RESOLVED.equalsIgnoreCase(status);
        }
    }

    private SupportChatRepository() {
        // Utility class.
    }

    /** Starts or resumes the signed-in customer's support thread. */
    public static void start(Context context, StartCallback callback) {
        Context app = context.getApplicationContext();
        FirebaseAuthGate.ensure(new FirebaseAuthGate.Callback() {
            @Override public void onReady(FirebaseUser user) {
                String accountKey = accountKey(app);
                if (accountKey == null) {
                    callback.onFailure("Sign in to contact TRAVIXA support.");
                    return;
                }
                String conversationId = conversationId(user.getUid(), accountKey);
                ensureConversation(app, conversationId, user.getUid(), accountKey, callback);
            }

            @Override public void onFailure(String message) {
                callback.onFailure("Support chat is unavailable. Check your connection and try again.");
            }
        });
    }

    /** @return the deterministic conversation document ID, or {@code null}. */
    public static String currentConversationId(Context context) {
        FirebaseUser user = FirebaseAuthGate.currentUser();
        String key = accountKey(context);
        if (user == null || key == null) {
            return null;
        }
        return conversationId(user.getUid(), key);
    }

    public static void checkAdmin(AdminCheck callback) {
        FirebaseAuthGate.ensure(new FirebaseAuthGate.Callback() {
            @Override public void onReady(FirebaseUser user) {
                user.getIdToken(true)
                        .addOnSuccessListener(result -> callback.onResult(
                                Boolean.TRUE.equals(result.getClaims().get("admin"))))
                        .addOnFailureListener(error -> callback.onResult(false));
            }

            @Override public void onFailure(String message) {
                callback.onResult(false);
            }
        });
    }

    /** Listens to the customer's own conversation document without creating it. */
    public static UnreadSubscription listenUnread(Context context, UnreadListener listener) {
        UnreadSubscription subscription = new UnreadSubscription();
        Context app = context.getApplicationContext();
        FirebaseAuthGate.ensure(new FirebaseAuthGate.Callback() {
            @Override public void onReady(FirebaseUser user) {
                if (subscription.cancelled) {
                    return;
                }
                String key = accountKey(app);
                if (key == null) {
                    listener.onUnread(0);
                    return;
                }
                subscription.registration = FirebaseFirestore.getInstance()
                        .collection(COLLECTION)
                        .document(conversationId(user.getUid(), key))
                        .addSnapshotListener((snapshot, error) -> {
                            if (error != null) {
                                listener.onUnread(0);
                                return;
                            }
                            listener.onUnread(snapshot != null && snapshot.exists()
                                    ? intValue(snapshot, "unreadForCustomer") : 0);
                        });
            }

            @Override public void onFailure(String message) {
                listener.onUnread(0);
            }
        });
        return subscription;
    }

    public static ListenerRegistration listenMessages(String conversationId,
            MessagesListener listener) {
        return FirebaseFirestore.getInstance().collection(COLLECTION)
                .document(conversationId).collection(MESSAGES)
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        listener.onError("Messages could not be loaded. Check your connection.");
                        return;
                    }
                    List<ChatMessage> messages = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot document : snapshots.getDocuments()) {
                            ChatMessage message = message(document);
                            if (message != null) {
                                messages.add(message);
                            }
                        }
                    }
                    listener.onMessages(messages);
                });
    }

    public static ListenerRegistration listenConversation(String conversationId,
            ConversationListener listener) {
        return FirebaseFirestore.getInstance().collection(COLLECTION)
                .document(conversationId)
                .addSnapshotListener((snapshot, error) -> {
                    if (error != null) {
                        listener.onError("Conversation status is unavailable.");
                        return;
                    }
                    listener.onConversation(snapshot != null && snapshot.exists()
                            ? conversation(snapshot) : null);
                });
    }

    public static ListenerRegistration listenAllConversations(ConversationsListener listener) {
        return FirebaseFirestore.getInstance().collection(COLLECTION)
                .orderBy("lastMessageAt", Query.Direction.DESCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        listener.onError("The support inbox could not be loaded.");
                        return;
                    }
                    List<Conversation> conversations = new ArrayList<>();
                    if (snapshots != null) {
                        for (DocumentSnapshot document : snapshots.getDocuments()) {
                            Conversation conversation = conversation(document);
                            if (conversation != null) {
                                conversations.add(conversation);
                            }
                        }
                    }
                    listener.onConversations(conversations);
                });
    }

    /** Sends a customer message, updating the conversation summary. */
    public static void sendCustomerMessage(String conversationId, String uid, String text,
            ActionCallback callback) {
        send(conversationId, uid, ROLE_CUSTOMER, text, callback);
    }

    /** Sends an administrator reply, incrementing the customer's unread count. */
    public static void sendAdminMessage(String conversationId, String uid, String text,
            ActionCallback callback) {
        send(conversationId, uid, ROLE_ADMIN, text, callback);
    }

    private static void send(String conversationId, String uid, String role, String text,
            ActionCallback callback) {
        String trimmed = text == null ? "" : text.trim();
        if (trimmed.isEmpty()) {
            callback.onFailure("Write a message first.");
            return;
        }
        if (ROLE_CUSTOMER.equals(role)) {
            sendCustomerWithWelcome(conversationId, uid, trimmed, callback);
            return;
        }
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        Map<String, Object> message = new HashMap<>();
        message.put("senderUid", uid);
        message.put("senderRole", role);
        message.put("text", trimmed);
        message.put("createdAt", FieldValue.serverTimestamp());
        message.put("read", false);

        firestore.collection(COLLECTION).document(conversationId).collection(MESSAGES)
                .add(message)
                .addOnSuccessListener(reference -> {
                    Map<String, Object> summary = new HashMap<>();
                    summary.put("lastMessageAt", FieldValue.serverTimestamp());
                    summary.put("lastMessagePreview", preview(trimmed));
                    summary.put(ROLE_ADMIN.equals(role)
                            ? "unreadForCustomer" : "unreadForAdmin", FieldValue.increment(1));
                    firestore.collection(COLLECTION).document(conversationId)
                            .set(summary, SetOptions.merge())
                            .addOnSuccessListener(done -> callback.onSuccess())
                            .addOnFailureListener(error -> callback.onFailure(
                                    "The message was sent but the conversation summary could not be updated."));
                })
                .addOnFailureListener(error -> callback.onFailure(
                        "Your message could not be sent. Check your connection and try again."));
    }

    /**
     * Writes the customer's message and, on the very first message only, one
     * deterministic automated welcome note. Both writes and the summary update
     * are atomic, so retries, reconnects and app restarts cannot duplicate the
     * welcome message.
     */
    private static void sendCustomerWithWelcome(String conversationId, String uid, String text,
            ActionCallback callback) {
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        com.google.firebase.firestore.DocumentReference conversation =
                firestore.collection(COLLECTION).document(conversationId);
        com.google.firebase.firestore.CollectionReference messages =
                conversation.collection(MESSAGES);
        com.google.firebase.firestore.DocumentReference welcome =
                messages.document("welcome_" + conversationId);

        firestore.runTransaction(transaction -> {
            com.google.firebase.firestore.DocumentSnapshot existing = transaction.get(welcome);

            Map<String, Object> message = new HashMap<>();
            message.put("senderUid", uid);
            message.put("senderRole", ROLE_CUSTOMER);
            message.put("text", text);
            message.put("createdAt", FieldValue.serverTimestamp());
            message.put("read", false);
            transaction.set(messages.document(), message);

            if (!existing.exists()) {
                Map<String, Object> welcomeMessage = new HashMap<>();
                welcomeMessage.put("senderUid", WELCOME_SENDER);
                welcomeMessage.put("senderRole", ROLE_SYSTEM);
                welcomeMessage.put("text", WELCOME_TEXT);
                welcomeMessage.put("createdAt", FieldValue.serverTimestamp());
                welcomeMessage.put("read", true);
                welcomeMessage.put("welcome", true);
                transaction.set(welcome, welcomeMessage);
            }

            Map<String, Object> summary = new HashMap<>();
            summary.put("lastMessageAt", FieldValue.serverTimestamp());
            summary.put("lastMessagePreview", preview(text));
            summary.put("unreadForAdmin", FieldValue.increment(1));
            transaction.update(conversation, summary);
            return null;
        }).addOnSuccessListener(ignored -> callback.onSuccess())
          .addOnFailureListener(error -> callback.onFailure(
                  "Your message could not be sent. Check your connection and try again."));
    }

    public static void markCustomerRead(String conversationId) {
        FirebaseFirestore.getInstance().collection(COLLECTION).document(conversationId)
                .set(single("unreadForCustomer", 0), SetOptions.merge());
    }

    public static void markAdminRead(String conversationId) {
        FirebaseFirestore.getInstance().collection(COLLECTION).document(conversationId)
                .set(single("unreadForAdmin", 0), SetOptions.merge());
    }

    public static void setStatus(String conversationId, String status, ActionCallback callback) {
        FirebaseFirestore.getInstance().collection(COLLECTION).document(conversationId)
                .set(single("status", status), SetOptions.merge())
                .addOnSuccessListener(done -> callback.onSuccess())
                .addOnFailureListener(error -> callback.onFailure(
                        "The conversation status could not be updated."));
    }

    public static void markCustomerMessageRead(String conversationId, String messageId) {
        // Reserved for per-message receipts; the summary counter is authoritative today.
    }

    private static void ensureConversation(Context context, String conversationId, String uid,
            String accountKey, StartCallback callback) {
        FirebaseFirestore firestore = FirebaseFirestore.getInstance();
        firestore.collection(COLLECTION).document(conversationId).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        // Keep the latest customer identity without touching the thread.
                        Map<String, Object> identity = new HashMap<>();
                        UserResponse user = SessionManager.get(context).getUser();
                        identity.put("customerName", displayName(user));
                        identity.put("customerEmail", email(user));
                        identity.put("springUserId", accountKey);
                        firestore.collection(COLLECTION).document(conversationId)
                                .set(identity, SetOptions.merge());
                        callback.onReady(conversationId, uid);
                        return;
                    }
                    Map<String, Object> fields = new HashMap<>();
                    fields.put("customerUid", uid);
                    fields.put("springUserId", accountKey);
                    fields.put("customerName", displayName(SessionManager.get(context).getUser()));
                    fields.put("customerEmail", email(SessionManager.get(context).getUser()));
                    fields.put("subject", "Customer support");
                    fields.put("status", STATUS_OPEN);
                    fields.put("createdAt", FieldValue.serverTimestamp());
                    fields.put("lastMessageAt", FieldValue.serverTimestamp());
                    fields.put("lastMessagePreview", "");
                    fields.put("unreadForCustomer", 0);
                    fields.put("unreadForAdmin", 0);
                    fields.put("assignedAdmin", null);
                    firestore.collection(COLLECTION).document(conversationId)
                            .set(fields)
                            .addOnSuccessListener(done -> callback.onReady(conversationId, uid))
                            .addOnFailureListener(error -> callback.onFailure(
                                    "Support chat could not be started. Check your connection."));
                })
                .addOnFailureListener(error -> callback.onFailure(
                        "Support chat could not be started. Check your connection."));
    }

    private static ChatMessage message(DocumentSnapshot document) {
        ChatMessage message = new ChatMessage();
        message.id = document.getId();
        message.senderUid = document.getString("senderUid");
        message.senderRole = document.getString("senderRole");
        message.text = document.getString("text");
        message.createdAt = document.getTimestamp("createdAt");
        Boolean read = document.getBoolean("read");
        message.read = read != null && read;
        if (message.text == null) {
            return null;
        }
        return message;
    }

    private static Conversation conversation(DocumentSnapshot document) {
        if (document == null || !document.exists()) {
            return null;
        }
        Conversation conversation = new Conversation();
        conversation.id = document.getId();
        conversation.customerUid = document.getString("customerUid");
        conversation.customerName = document.getString("customerName");
        conversation.customerEmail = document.getString("customerEmail");
        conversation.subject = document.getString("subject");
        conversation.status = document.getString("status");
        conversation.lastMessagePreview = document.getString("lastMessagePreview");
        conversation.lastMessageAt = document.getTimestamp("lastMessageAt");
        conversation.createdAt = document.getTimestamp("createdAt");
        conversation.unreadForCustomer = intValue(document, "unreadForCustomer");
        conversation.unreadForAdmin = intValue(document, "unreadForAdmin");
        return conversation;
    }

    private static int intValue(DocumentSnapshot document, String field) {
        Long value = document.getLong(field);
        return value == null ? 0 : value.intValue();
    }

    private static Map<String, Object> single(String key, Object value) {
        Map<String, Object> map = new HashMap<>();
        map.put(key, value);
        return map;
    }

    private static String conversationId(String uid, String accountKey) {
        String safeKey = accountKey.replaceAll("[^A-Za-z0-9_-]", "");
        if (safeKey.isEmpty()) {
            safeKey = "account";
        }
        return uid + "_" + safeKey;
    }

    private static String accountKey(Context context) {
        UserResponse user = SessionManager.get(context).getUser();
        if (user == null) {
            return null;
        }
        if (user.getId() != null) {
            return String.valueOf(user.getId());
        }
        String email = user.getEmail() == null ? "" : user.getEmail().toLowerCase(Locale.ROOT);
        return "e" + Integer.toHexString(email.hashCode());
    }

    private static String displayName(UserResponse user) {
        if (user == null) {
            return "TRAVIXA customer";
        }
        String name = user.getFullName();
        return name == null || name.trim().isEmpty() ? "TRAVIXA customer" : name.trim();
    }

    private static String email(UserResponse user) {
        return user == null || user.getEmail() == null ? "" : user.getEmail();
    }

    private static String preview(String text) {
        String flat = text.replace('\n', ' ');
        return flat.length() > 120 ? flat.substring(0, 117) + "…" : flat;
    }
}
