package com.project.travixa.ui.common;

import android.content.Context;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.button.MaterialButton;
import com.project.travixa.R;

/**
 * Reusable loading / empty / error state panel used by every screen so the
 * TRAVIXA state presentation stays consistent.
 */
public class StateView extends FrameLayout {

    private final LinearLayout loadingGroup;
    private final TextView loadingText;
    private final LinearLayout errorGroup;
    private final TextView errorTitle;
    private final TextView errorBody;
    private final MaterialButton errorAction;
    private final LinearLayout emptyGroup;
    private final ImageView emptyIcon;
    private final TextView emptyTitle;
    private final TextView emptyBody;
    private final MaterialButton emptyAction;

    public StateView(@NonNull Context context) {
        this(context, null);
    }

    public StateView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public StateView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        LayoutInflater.from(context).inflate(R.layout.view_state, this, true);
        loadingGroup = findViewById(R.id.stateLoading);
        loadingText = findViewById(R.id.stateLoadingText);
        errorGroup = findViewById(R.id.stateError);
        errorTitle = findViewById(R.id.stateErrorTitle);
        errorBody = findViewById(R.id.stateErrorBody);
        errorAction = findViewById(R.id.stateErrorAction);
        emptyGroup = findViewById(R.id.stateEmpty);
        emptyIcon = findViewById(R.id.stateEmptyIcon);
        emptyTitle = findViewById(R.id.stateEmptyTitle);
        emptyBody = findViewById(R.id.stateEmptyBody);
        emptyAction = findViewById(R.id.stateEmptyAction);
        setVisibility(GONE);
    }

    public void showLoading() {
        showLoading(getContext().getString(R.string.loading));
    }

    public void showLoading(String message) {
        setVisibility(VISIBLE);
        loadingGroup.setVisibility(VISIBLE);
        errorGroup.setVisibility(GONE);
        emptyGroup.setVisibility(GONE);
        loadingText.setText(message);
    }

    public void showError(String message, OnClickListener retry) {
        showError(getContext().getString(R.string.state_error_title), message, retry);
    }

    public void showError(String title, String message, OnClickListener retry) {
        setVisibility(VISIBLE);
        loadingGroup.setVisibility(GONE);
        errorGroup.setVisibility(VISIBLE);
        emptyGroup.setVisibility(GONE);
        errorTitle.setText(title);
        errorBody.setText(message);
        errorAction.setVisibility(retry == null ? GONE : VISIBLE);
        errorAction.setEnabled(true);
        errorAction.setOnClickListener(retry == null ? null : view -> {
            errorAction.setEnabled(false);
            retry.onClick(view);
        });
    }

    public void showEmpty(@DrawableRes int iconRes, String title, String message,
                          String actionLabel, OnClickListener action) {
        setVisibility(VISIBLE);
        loadingGroup.setVisibility(GONE);
        errorGroup.setVisibility(GONE);
        emptyGroup.setVisibility(VISIBLE);
        emptyIcon.setImageResource(iconRes);
        emptyTitle.setText(title);
        emptyBody.setText(message);
        if (action != null && actionLabel != null && !actionLabel.isEmpty()) {
            emptyAction.setVisibility(VISIBLE);
            emptyAction.setText(actionLabel);
            emptyAction.setOnClickListener(action);
        } else {
            emptyAction.setVisibility(GONE);
            emptyAction.setOnClickListener(null);
        }
    }

    /** Hides the panel so the screen content is visible. */
    public void showContent() {
        setVisibility(GONE);
    }

    public View contentRoot() {
        return this;
    }
}
