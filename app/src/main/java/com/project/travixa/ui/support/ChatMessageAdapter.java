package com.project.travixa.ui.support;

import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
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

/** Renders support messages with the signed-in side aligned to the right. */
final class ChatMessageAdapter extends RecyclerView.Adapter<ChatMessageAdapter.Holder> {

    private final List<SupportChatRepository.ChatMessage> messages = new ArrayList<>();
    private final boolean adminMode;
    private final String customerName;

    ChatMessageAdapter(boolean adminMode, String customerName) {
        this.adminMode = adminMode;
        this.customerName = customerName;
    }

    void submit(List<SupportChatRepository.ChatMessage> items) {
        messages.clear();
        if (items != null) {
            messages.addAll(items);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_chat_message, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        SupportChatRepository.ChatMessage message = messages.get(position);
        boolean own = adminMode ? message.isAdmin() : !message.isSupport();

        holder.text.setText(message.text);
        String author = own
                ? holder.itemView.getContext().getString(R.string.support_you)
                : (adminMode && !message.isSupport()
                        ? safeName()
                        : holder.itemView.getContext().getString(R.string.support_agent));
        holder.meta.setText(author + " · " + time(message.createdAt));

        holder.bubble.setBackgroundResource(own
                ? R.drawable.bg_chat_customer : R.drawable.bg_chat_admin);
        LinearLayout.LayoutParams params =
                (LinearLayout.LayoutParams) holder.bubble.getLayoutParams();
        params.gravity = own ? Gravity.END : Gravity.START;
        holder.bubble.setLayoutParams(params);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    private String safeName() {
        return customerName == null || customerName.trim().isEmpty()
                ? "Customer" : customerName.trim();
    }

    private String time(com.google.firebase.Timestamp timestamp) {
        if (timestamp == null) {
            return "Sending…";
        }
        Date date = timestamp.toDate();
        return new SimpleDateFormat("d MMM, HH:mm", Locale.getDefault()).format(date);
    }

    static final class Holder extends RecyclerView.ViewHolder {
        final LinearLayout bubble;
        final TextView text;
        final TextView meta;

        Holder(@NonNull View itemView) {
            super(itemView);
            bubble = itemView.findViewById(R.id.chatBubble);
            text = itemView.findViewById(R.id.chatMessageText);
            meta = itemView.findViewById(R.id.chatMessageMeta);
        }
    }
}
