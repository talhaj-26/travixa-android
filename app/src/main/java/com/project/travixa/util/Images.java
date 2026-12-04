package com.project.travixa.util;

import android.content.Context;
import android.widget.ImageView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.project.travixa.R;
import com.project.travixa.network.ImageUrls;
import com.project.travixa.network.CatalogImageResolver;
import com.project.travixa.data.catalog.CatalogDataSource;

/** Small Glide wrapper with TRAVIXA placeholders and consistent scaling. */
public final class Images {

    private Images() {
        // Utility class.
    }

    public static void load(ImageView target, String relativePath) {
        String url = ImageUrls.resolve(relativePath);
        if (url == null) {
            target.setImageResource(R.drawable.bg_image_placeholder);
            return;
        }
        Context context = target.getContext();
        Glide.with(context)
                .load(url)
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                .placeholder(R.drawable.bg_image_placeholder)
                .error(R.drawable.bg_image_placeholder)
                .centerCrop()
                .into(target);
    }

    public static void loadCatalog(ImageView target, String backendPath, String firebaseStoragePath,
            String firebaseImageUrl, CatalogDataSource source) {
        Context context = target.getContext();
        Object requestKey = String.valueOf(source) + "|" + String.valueOf(backendPath)
                + "|" + String.valueOf(firebaseStoragePath) + "|" + String.valueOf(firebaseImageUrl);
        Glide.with(context).clear(target);
        target.setImageResource(R.drawable.bg_image_placeholder);
        target.setTag(R.id.travixaImageRequestTag, requestKey);
        CatalogImageResolver.resolve(backendPath, firebaseStoragePath, firebaseImageUrl, source, url -> {
            if (!requestKey.equals(target.getTag(R.id.travixaImageRequestTag))) return;
            if (url == null || url.trim().isEmpty()) {
                target.setImageResource(R.drawable.bg_image_placeholder);
                return;
            }
            Glide.with(target.getContext())
                    .load(url)
                    .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                    .placeholder(R.drawable.bg_image_placeholder)
                    .error(R.drawable.bg_image_placeholder)
                    .centerCrop()
                    .into(target);
        });
    }
}
