package com.project.travixa.ui.common;

import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.TextView;

import com.project.travixa.R;
import com.project.travixa.data.catalog.CatalogDataSource;

/** Compact, consistent label for the source of currently displayed catalog data. */
public final class CatalogSourceBadge {
    private CatalogSourceBadge() { }

    public static void bind(TextView view, CatalogDataSource source) {
        if (source == null || source == CatalogDataSource.NONE) {
            view.setVisibility(View.GONE);
            return;
        }
        int background;
        int foreground;
        if (source == CatalogDataSource.FIREBASE_BACKUP) {
            background = view.getContext().getColor(R.color.gold_100);
            foreground = view.getContext().getColor(R.color.warning);
        } else if (source == CatalogDataSource.LOCAL_CACHE) {
            background = view.getContext().getColor(R.color.ivory_sunk);
            foreground = view.getContext().getColor(R.color.ink_muted);
        } else {
            background = view.getContext().getColor(R.color.teal_100);
            foreground = view.getContext().getColor(R.color.teal_700);
        }
        float density = view.getResources().getDisplayMetrics().density;
        GradientDrawable pill = new GradientDrawable();
        pill.setColor(background);
        pill.setCornerRadius(20f * density);
        view.setBackground(pill);
        view.setText(source.getLabel());
        view.setTextColor(foreground);
        view.setTextSize(11f);
        view.setGravity(Gravity.CENTER);
        view.setPadding(Math.round(9 * density), Math.round(4 * density),
                Math.round(9 * density), Math.round(4 * density));
        view.setVisibility(View.VISIBLE);
    }
}
