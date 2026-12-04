package com.project.travixa.ui.common;

import android.app.Activity;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.IdRes;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.project.travixa.MainActivity;
import com.project.travixa.R;

/**
 * Adds the same primary tabs to browsing screens hosted outside MainActivity.
 * Tapping a tab returns to the existing MainActivity task with CLEAR_TOP so
 * tabs are not duplicated and their fragment state is preserved.
 */
public final class BottomNavHelper {

    private BottomNavHelper() { }

    public static void attach(Activity activity, @IdRes int selectedTab, int... padBottomIds) {
        ViewGroup content = activity.findViewById(android.R.id.content);
        View root = content.getChildAt(0);
        BottomNavigationView nav = (BottomNavigationView) LayoutInflater.from(activity)
                .inflate(R.layout.view_bottom_nav, content, false);
        nav.setId(R.id.nestedBottomNav);
        nav.setSelectedItemId(selectedTab);
        nav.setOnItemSelectedListener(item -> {
            activity.startActivity(MainActivity.intent(activity, item.getItemId()));
            return true;
        });

        if (root instanceof LinearLayout) {
            // Linear layouts can host the bar as a normal last child; the
            // weighted content area shrinks automatically.
            ((LinearLayout) root).addView(nav);
        } else {
            FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM);
            content.addView(nav, params);
            int height = activity.getResources()
                    .getDimensionPixelSize(R.dimen.bottom_nav_height);
            for (int id : padBottomIds) {
                View target = activity.findViewById(id);
                if (target != null) {
                    target.setPadding(target.getPaddingLeft(), target.getPaddingTop(),
                            target.getPaddingRight(), height);
                    if (target instanceof ViewGroup) {
                        ((ViewGroup) target).setClipToPadding(false);
                    }
                }
            }
        }
    }
}
