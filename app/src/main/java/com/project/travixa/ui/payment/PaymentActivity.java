package com.project.travixa.ui.payment;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.project.travixa.R;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.ResultCallback;
import com.project.travixa.network.TravixaRepository;
import com.project.travixa.network.model.BookingResponse;
import com.project.travixa.network.model.PaymentResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.auth.LoginActivity;
import com.project.travixa.ui.common.BaseActivity;
import com.project.travixa.ui.common.StateView;
import com.project.travixa.ui.invoice.InvoiceActivity;
import com.project.travixa.util.UiUtils;

/**
 * Clearly labelled demo payment screen.
 *
 * <p>The amount is always the server's booking subtotal; no client-supplied
 * amount is ever sent. Payment creation is guarded against duplicate taps and
 * the backend is idempotent, so revisiting an already-paid booking never
 * creates a second payment.</p>
 */
public class PaymentActivity extends BaseActivity {

    private static final String EXTRA_BOOKING_ID = "com.project.travixa.extra.BOOKING_ID";
    private static final String EXTRA_BOOKING_REFERENCE =
            "com.project.travixa.extra.BOOKING_REFERENCE";

    public static Intent intent(Context context, long bookingId, String bookingReference) {
        Intent intent = new Intent(context, PaymentActivity.class);
        intent.putExtra(EXTRA_BOOKING_ID, bookingId);
        intent.putExtra(EXTRA_BOOKING_REFERENCE, bookingReference);
        return intent;
    }

    private ActivityResultLauncher<Intent> loginLauncher;

    private TravixaRepository repository;
    private SessionManager session;

    private long bookingId;
    private BookingResponse booking;
    private boolean loading;
    private boolean paying;

    private StateView stateView;
    private View content;
    private TextView referenceView;
    private TextView statusBadge;
    private TextView amountView;
    private TextView errorView;
    private MaterialButton payButton;
    private ProgressBar progress;

    private View successGroup;
    private TextView successTitle;
    private TextView successBody;
    private TextView transactionRef;
    private TextView paidOn;

    private View alreadyPaidGroup;
    private TextView alreadyPaidRef;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_payment);

        loginLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (session.isAuthenticated()) {
                        loadBooking();
                    } else {
                        finish();
                    }
                });

        bookingId = getIntent().getLongExtra(EXTRA_BOOKING_ID, -1L);
        if (bookingId <= 0) {
            finish();
            return;
        }

        repository = TravixaRepository.get(this);
        session = SessionManager.get(this);

        MaterialToolbar toolbar = findViewById(R.id.paymentToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        stateView = findViewById(R.id.paymentState);
        content = findViewById(R.id.paymentContent);
        referenceView = findViewById(R.id.paymentBookingReference);
        statusBadge = findViewById(R.id.paymentStatus);
        amountView = findViewById(R.id.paymentAmount);
        errorView = findViewById(R.id.paymentError);
        payButton = findViewById(R.id.payButton);
        progress = findViewById(R.id.paymentProgress);

        successGroup = findViewById(R.id.paymentSuccess);
        successTitle = findViewById(R.id.paymentSuccessTitle);
        successBody = findViewById(R.id.paymentSuccessBody);
        transactionRef = findViewById(R.id.paymentTransactionRef);
        paidOn = findViewById(R.id.paymentPaidOn);

        alreadyPaidGroup = findViewById(R.id.paymentAlreadyPaid);
        alreadyPaidRef = findViewById(R.id.paymentAlreadyPaidRef);

        String providedReference = getIntent().getStringExtra(EXTRA_BOOKING_REFERENCE);
        if (providedReference != null) {
            referenceView.setText(providedReference);
        }

        payButton.setOnClickListener(v -> pay());
        findViewById(R.id.paymentInvoiceButton).setOnClickListener(v -> openInvoice());
        findViewById(R.id.paymentAlreadyPaidInvoice).setOnClickListener(v -> openInvoice());

        requireSession(session, loginLauncher, this::loadBooking);
    }

    private void loadBooking() {
        if (loading) {
            return;
        }
        loading = true;
        hideError();
        payButton.setVisibility(View.GONE);
        successGroup.setVisibility(View.GONE);
        alreadyPaidGroup.setVisibility(View.GONE);
        content.setVisibility(View.GONE);
        stateView.setVisibility(View.VISIBLE);
        stateView.showLoading(getString(R.string.payment_loading));

        repository.getBooking(bookingId, new ResultCallback<BookingResponse>() {
            @Override
            public void onSuccess(BookingResponse data) {
                loading = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                booking = data;
                bindBooking(data);
                stateView.showContent();
                content.setVisibility(View.VISIBLE);
                if (data.isConfirmed()) {
                    fetchExistingPayment();
                } else if (data.isCancelled()) {
                    showCancelled();
                } else {
                    payButton.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(ApiFailure failure) {
                loading = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (failure.isUnauthorized()) {
                    session.handleUnauthorized();
                    requireSession(session, loginLauncher, PaymentActivity.this::loadBooking);
                    return;
                }
                stateView.showError(failure.message, v -> loadBooking());
            }
        });
    }

    private void bindBooking(BookingResponse data) {
        referenceView.setText(UiUtils.safe(data.getBookingReference(), "—"));
        amountView.setText(UiUtils.money(data.getSubtotal()));
        UiUtils.styleBookingStatus(statusBadge, data);
    }

    /**
     * Retrieves the existing payment for an already-confirmed booking. The
     * backend returns the original payment (no new payment is created), which
     * lets the screen show the real transaction reference.
     */
    private void fetchExistingPayment() {
        repository.createDemoPayment(bookingId, new ResultCallback<PaymentResponse>() {
            @Override
            public void onSuccess(PaymentResponse payment) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showAlreadyPaid(payment);
            }

            @Override
            public void onFailure(ApiFailure failure) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                showAlreadyPaid(null);
            }
        });
    }

    private void pay() {
        if (paying || booking == null) {
            return;
        }
        if (!session.isAuthenticated()) {
            requireSession(session, loginLauncher, this::loadBooking);
            return;
        }
        if (!booking.isPendingPayment()) {
            return;
        }
        hideError();
        setPaying(true);

        repository.createDemoPayment(bookingId, new ResultCallback<PaymentResponse>() {
            @Override
            public void onSuccess(PaymentResponse payment) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setPaying(false);
                showSuccess(payment);
            }

            @Override
            public void onFailure(ApiFailure failure) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setPaying(false);
                if (failure.isUnauthorized()) {
                    session.handleUnauthorized();
                    requireSession(session, loginLauncher, PaymentActivity.this::loadBooking);
                    return;
                }
                showError(failure.message);
                if (failure.isConflict() || failure.isValidationError()) {
                    // Status may have changed (already paid or cancelled).
                    loadBooking();
                } else {
                    payButton.setVisibility(View.VISIBLE);
                }
            }
        });
    }

    private void showSuccess(PaymentResponse payment) {
        payButton.setVisibility(View.GONE);
        alreadyPaidGroup.setVisibility(View.GONE);
        successGroup.setVisibility(View.VISIBLE);
        successTitle.setText(R.string.payment_success_title);
        successBody.setText(R.string.payment_paid_body);

        if (payment != null) {
            transactionRef.setText(UiUtils.safe(payment.getTransactionReference(), "—"));
            if (payment.getAmount() != null) {
                amountView.setText(UiUtils.money(payment.getAmount()));
            }
            if (payment.getPaidAt() != null) {
                paidOn.setVisibility(View.VISIBLE);
                paidOn.setText(getString(R.string.payment_paid_on,
                        UiUtils.date(payment.getPaidAt())));
            } else {
                paidOn.setVisibility(View.GONE);
            }
        }
        markConfirmed();
    }

    private void showAlreadyPaid(PaymentResponse payment) {
        payButton.setVisibility(View.GONE);
        successGroup.setVisibility(View.GONE);
        alreadyPaidGroup.setVisibility(View.VISIBLE);

        if (payment != null && payment.getTransactionReference() != null) {
            alreadyPaidRef.setVisibility(View.VISIBLE);
            alreadyPaidRef.setText(payment.getTransactionReference());
            if (payment.getAmount() != null) {
                amountView.setText(UiUtils.money(payment.getAmount()));
            }
        } else {
            alreadyPaidRef.setVisibility(View.GONE);
        }
        markConfirmed();
    }

    private void showCancelled() {
        payButton.setVisibility(View.GONE);
        showError(getString(R.string.payment_cancelled_body));
        statusBadge.setBackgroundResource(R.drawable.bg_status_cancelled);
        statusBadge.setTextColor(ContextCompat.getColor(this, R.color.danger));
        statusBadge.setText(R.string.payment_status_cancelled);
    }

    private void markConfirmed() {
        statusBadge.setBackgroundResource(R.drawable.bg_status_confirmed);
        statusBadge.setTextColor(ContextCompat.getColor(this, R.color.success));
        statusBadge.setText(R.string.payment_status_confirmed);
    }

    private void setPaying(boolean active) {
        paying = active;
        payButton.setEnabled(!active);
        payButton.setText(active ? R.string.payment_processing : R.string.payment_pay_now);
        progress.setVisibility(active ? View.VISIBLE : View.GONE);
        if (!active) {
            payButton.setVisibility(View.VISIBLE);
        }
    }

    private void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        errorView.setVisibility(View.GONE);
    }

    private void openInvoice() {
        if (booking == null) {
            return;
        }
        startActivity(InvoiceActivity.intent(this, bookingId, booking.getBookingReference()));
    }
}
