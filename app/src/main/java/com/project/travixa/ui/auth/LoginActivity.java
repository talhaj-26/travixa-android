package com.project.travixa.ui.auth;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.util.Patterns;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.project.travixa.R;
import com.project.travixa.network.AuthRepository;
import com.project.travixa.network.AuthResult;
import com.project.travixa.network.model.LoginRequest;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.common.BaseActivity;
import com.project.travixa.util.UiUtils;

import java.util.Map;

/** Customer sign-in screen. */
public class LoginActivity extends BaseActivity {

    public static final String EXTRA_EMAIL = "com.project.travixa.extra.EMAIL";

    public static Intent intent(Context context) {
        return new Intent(context, LoginActivity.class);
    }

    private ActivityResultLauncher<Intent> registerLauncher;

    private TextInputLayout emailLayout;
    private TextInputLayout passwordLayout;
    private TextInputEditText emailInput;
    private TextInputEditText passwordInput;
    private TextView errorView;
    private MaterialButton submit;
    private ProgressBar progress;

    private AuthRepository authRepository;
    private SessionManager session;
    private boolean submitting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        authRepository = new AuthRepository(this);
        session = SessionManager.get(this);

        MaterialToolbar toolbar = findViewById(R.id.loginToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        emailLayout = findViewById(R.id.loginEmailLayout);
        passwordLayout = findViewById(R.id.loginPasswordLayout);
        emailInput = findViewById(R.id.loginEmail);
        passwordInput = findViewById(R.id.loginPassword);
        errorView = findViewById(R.id.loginError);
        submit = findViewById(R.id.loginSubmit);
        progress = findViewById(R.id.loginProgress);

        registerLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(), result -> {
                    if (result.getResultCode() == Activity.RESULT_OK && result.getData() != null) {
                        String email = result.getData().getStringExtra(RegisterActivity.EXTRA_EMAIL);
                        if (email != null) {
                            emailInput.setText(email);
                            passwordInput.requestFocus();
                        }
                    }
                });

        String prefill = getIntent().getStringExtra(EXTRA_EMAIL);
        if (prefill != null) {
            emailInput.setText(prefill);
        }

        submit.setOnClickListener(v -> attemptLogin());
        findViewById(R.id.loginRegisterLink).setOnClickListener(v ->
                registerLauncher.launch(RegisterActivity.intent(this)));
    }

    private void attemptLogin() {
        if (submitting) {
            return;
        }
        clearErrors();
        String email = text(emailInput);
        String password = text(passwordInput);

        boolean valid = true;
        if (email.isEmpty()) {
            emailLayout.setError(getString(R.string.auth_error_required));
            valid = false;
        } else if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailLayout.setError(getString(R.string.auth_error_email));
            valid = false;
        }
        if (password.isEmpty()) {
            passwordLayout.setError(getString(R.string.auth_error_required));
            valid = false;
        }
        if (!valid) {
            return;
        }

        setSubmitting(true);
        authRepository.login(new LoginRequest(email, password), new AuthRepository.AuthCallback() {
            @Override
            public void onSuccess(AuthResult.Success result) {
                runOnUiThread(() -> {
                    setSubmitting(false);
                    session.onLoginSuccess(result.user);
                    String name = result.user == null || result.user.getFullName() == null
                            ? getString(R.string.customer)
                            : result.user.getFullName();
                    UiUtils.toast(findViewById(R.id.loginSubmit),
                            getString(R.string.auth_welcome, name));
                    setResult(Activity.RESULT_OK);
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
        emailLayout.setError(null);
        passwordLayout.setError(null);
        errorView.setVisibility(View.GONE);
    }

    private void setSubmitting(boolean active) {
        submitting = active;
        submit.setEnabled(!active);
        submit.setText(active ? R.string.loading : R.string.login_submit);
        progress.setVisibility(active ? View.VISIBLE : View.GONE);
    }

    private static String text(TextInputEditText input) {
        return input.getText() == null ? "" : input.getText().toString().trim();
    }
}
