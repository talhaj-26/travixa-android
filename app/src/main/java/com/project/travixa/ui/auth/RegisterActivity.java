package com.project.travixa.ui.auth;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.project.travixa.R;
import com.project.travixa.network.AuthRepository;
import com.project.travixa.network.AuthResult;
import com.project.travixa.network.model.RegisterRequest;
import com.project.travixa.ui.common.BaseActivity;
import com.project.travixa.util.UiUtils;

import java.util.Map;

/** Customer account creation screen. Registration never issues a token. */
public class RegisterActivity extends BaseActivity {

    public static final String EXTRA_EMAIL = "com.project.travixa.extra.EMAIL";

    public static Intent intent(Context context) {
        return new Intent(context, RegisterActivity.class);
    }

    private TextInputLayout nameLayout;
    private TextInputLayout emailLayout;
    private TextInputLayout passwordLayout;
    private TextInputEditText nameInput;
    private TextInputEditText emailInput;
    private TextInputEditText passwordInput;
    private TextView errorView;
    private MaterialButton submit;
    private ProgressBar progress;

    private AuthRepository authRepository;
    private boolean submitting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        authRepository = new AuthRepository(this);

        MaterialToolbar toolbar = findViewById(R.id.registerToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        nameLayout = findViewById(R.id.registerNameLayout);
        emailLayout = findViewById(R.id.registerEmailLayout);
        passwordLayout = findViewById(R.id.registerPasswordLayout);
        nameInput = findViewById(R.id.registerName);
        emailInput = findViewById(R.id.registerEmail);
        passwordInput = findViewById(R.id.registerPassword);
        errorView = findViewById(R.id.registerError);
        submit = findViewById(R.id.registerSubmit);
        progress = findViewById(R.id.registerProgress);

        submit.setOnClickListener(v -> attemptRegister());
        findViewById(R.id.registerLoginLink).setOnClickListener(v -> finish());
    }

    private void attemptRegister() {
        if (submitting) {
            return;
        }
        clearErrors();
        String name = text(nameInput);
        String email = text(emailInput);
        String password = text(passwordInput);

        boolean valid = true;
        if (name.length() < 2) {
            nameLayout.setError(getString(R.string.auth_error_name));
            valid = false;
        }
        if (email.isEmpty()) {
            emailLayout.setError(getString(R.string.auth_error_required));
            valid = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailLayout.setError(getString(R.string.auth_error_email));
            valid = false;
        }
        if (password.length() < 8) {
            passwordLayout.setError(getString(R.string.auth_error_password));
            valid = false;
        }
        if (!valid) {
            return;
        }

        setSubmitting(true);
        authRepository.register(new RegisterRequest(name, email, password),
                new AuthRepository.AuthCallback() {
                    @Override
                    public void onSuccess(AuthResult.Success result) {
                        runOnUiThread(() -> {
                            setSubmitting(false);
                            UiUtils.toast(findViewById(R.id.registerSubmit),
                                    getString(R.string.register_success));
                            Intent data = new Intent();
                            data.putExtra(EXTRA_EMAIL, email);
                            setResult(Activity.RESULT_OK, data);
                            finish();
                        });
                    }

                    @Override
                    public void onFailure(AuthResult.Failure error) {
                        runOnUiThread(() -> {
                            setSubmitting(false);
                            applyFailure(error);
                        });
                    }
                });
    }

    private void applyFailure(AuthResult.Failure failure) {
        boolean fieldApplied = false;
        Map<String, String> fieldErrors = failure.fieldErrors;
        if (fieldErrors != null && !fieldErrors.isEmpty()) {
            if (fieldErrors.containsKey("fullName")) {
                nameLayout.setError(fieldErrors.get("fullName"));
                fieldApplied = true;
            }
            if (fieldErrors.containsKey("email")) {
                emailLayout.setError(fieldErrors.get("email"));
                fieldApplied = true;
            }
            if (fieldErrors.containsKey("password")) {
                passwordLayout.setError(fieldErrors.get("password"));
                fieldApplied = true;
            }
        }
        if (!fieldApplied) {
            showError(failure.message);
        }
    }

    private void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }

    private void clearErrors() {
        nameLayout.setError(null);
        emailLayout.setError(null);
        passwordLayout.setError(null);
        errorView.setVisibility(View.GONE);
    }

    private void setSubmitting(boolean active) {
        submitting = active;
        submit.setEnabled(!active);
        submit.setText(active ? R.string.loading : R.string.register_submit);
        progress.setVisibility(active ? View.VISIBLE : View.GONE);
    }

    private static String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
