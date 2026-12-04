package com.project.travixa.ui.adapter;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.imageview.ShapeableImageView;
import com.project.travixa.R;
import com.project.travixa.util.Images;

import java.util.ArrayList;
import java.util.List;

/** Room gallery slides used by the booking screen carousel. */
public class RoomImagePagerAdapter extends RecyclerView.Adapter<RoomImagePagerAdapter.ViewHolder> {

    private final List<String> urls = new ArrayList<>();

    public void submitList(List<String> images) {
        urls.clear();
        if (images != null) urls.addAll(images);
        notifyDataSetChanged();
    }

    public int size() {
        return urls.size();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_room_slide, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        Images.load(holder.image, position < urls.size() ? urls.get(position) : null);
    }

    @Override
    public int getItemCount() {
        return Math.max(urls.size(), 1);
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        final ShapeableImageView image;

        ViewHolder(View itemView) {
            super(itemView);
            image = itemView.findViewById(R.id.roomSlideImage);
        }
    }
}
