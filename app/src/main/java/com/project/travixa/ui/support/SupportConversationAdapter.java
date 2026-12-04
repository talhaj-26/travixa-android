package com.project.travixa.ui.support;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.project.travixa.R;
import com.project.travixa.data.cloud.SupportChatRepository;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Administrator support inbox rows. */
final class SupportConversationAdapter
        extends RecyclerView.Adapter<SupportConversationAdapter.Holder> {

    interface Listener {
        void onOpen(SupportChatRepository.Conversation conversation);
    }

    private final List<SupportChatRepository.Conversation> conversations = new ArrayList<>();
    private final Listener listener;

    SupportConversationAdapter(Listener listener) {
        this.listener = listener;
    }

    void submit(List<SupportChatRepository.Conversation> items) {
        conversations.clear();
        if (items != null) {
            conversations.addAll(items);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_support_conversation, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        SupportChatRepository.Conversation conversation = conversations.get(position);
        holder.name.setText(safe(conversation.customerName, "Customer"));
        holder.email.setText(safe(conversation.customerEmail, ""));
        holder.preview.setText(safe(conversation.lastMessagePreview, "No messages yet"));
        holder.time.setText(time(conversation.lastMessageAt));

        boolean resolved = conversation.isResolved();
        holder.status.setText(resolved
                ? R.string.support_inbox_resolved : R.string.support_inbox_open);
        holder.status.setBackgroundResource(resolved
                ? R.drawable.bg_status_confirmed : R.drawable.bg_status_pending);
        holder.status.setTextColor(holder.itemView.getContext().getColor(
                resolved ? R.color.success : R.color.warning));

        if (conversation.unreadForAdmin > 0) {
            holder.unread.setVisibility(View.VISIBLE);
            holder.unread.setText(holder.itemView.getContext()
                    .getString(R.string.support_inbox_unread, conversation.unreadForAdmin));
        } else {
            holder.unread.setVisibility(View.GONE);
        }

        holder.itemView.setOnClickListener(v -> listener.onOpen(conversation));
    }

    @Override
    public int getItemCount() {
        return conversations.size();
    }

    private String time(com.google.firebase.Timestamp timestamp) {
        if (timestamp == null) {
            return "";
        }
        Date date = timestamp.toDate();
        return new SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(date);
    }

    private static String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value.trim();
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final TextView name;
        final TextView email;
        final TextView preview;
        final TextView status;
        final TextView time;
        final TextView unread;

        Holder(@NonNull View itemView) {
            super(itemView);
            name = itemView.findViewById(R.id.conversationName);
            email = itemView.findViewById(R.id.conversationEmail);
            preview = itemView.findViewById(R.id.conversationPreview);
            status = itemView.findViewById(R.id.conversationStatus);
            time = itemView.findViewById(R.id.conversationTime);
            unread = itemView.findViewById(R.id.conversationUnread);
        }
    }
}
