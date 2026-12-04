package com.project.travixa.ui.booking;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.project.travixa.R;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.ResultCallback;
import com.project.travixa.network.TravixaRepository;
import com.project.travixa.network.model.BookingResponse;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.auth.LoginActivity;
import com.project.travixa.ui.common.BaseActivity;
import com.project.travixa.ui.common.StateView;
import com.project.travixa.ui.invoice.InvoiceActivity;
import com.project.travixa.ui.payment.PaymentActivity;
import com.project.travixa.util.UiUtils;

/** Owner-scoped booking details with pay and invoice actions. */
public class BookingDetailsActivity extends BaseActivity {

    private static final String EXTRA_BOOKING_ID = "com.project.travixa.extra.BOOKING_ID";

    public static Intent intent(Context context, long bookingId) {
        Intent intent = new Intent(context, BookingDetailsActivity.class);
        intent.putExtra(EXTRA_BOOKING_ID, bookingId);
        return intent;
    }

    private ActivityResultLauncher<Intent> loginLauncher;

    private TravixaRepository repository;
    private SessionManager session;

    private long bookingId;
    private BookingResponse booking;
    private boolean loading;
    private boolean firstResume = true;

    private StateView stateView;
    private NestedScrollView scroll;
    private MaterialButton payButton;
    private MaterialButton invoiceButton;
    private MaterialButton cancelButton;
    private boolean cancelling;

    private TextView referenceView;
    private TextView statusBadge;
    private TextView accommodationView;
    private TextView roomTypeView;
    private TextView amountView;
    private TextView checkInView;
    private TextView checkOutView;
    private TextView nightsView;
    private TextView guestsView;
    private TextView roomsView;
    private TextView perNightView;
    private TextView totalView;
    private TextView customerNameView;
    private TextView customerEmailView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking_details);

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

        MaterialToolbar toolbar = findViewById(R.id.bookingDetailsToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        stateView = findViewById(R.id.bookingDetailsState);
        scroll = findViewById(R.id.bookingDetailsScroll);
        payButton = findViewById(R.id.bookingDetailsPay);
        invoiceButton = findViewById(R.id.bookingDetailsInvoice);
        cancelButton = findViewById(R.id.bookingDetailsCancel);

        referenceView = findViewById(R.id.bookingDetailsReference);
        statusBadge = findViewById(R.id.bookingDetailsStatus);
        accommodationView = findViewById(R.id.bookingDetailsAccommodation);
        roomTypeView = findViewById(R.id.bookingDetailsRoomType);
        amountView = findViewById(R.id.bookingDetailsAmount);
        checkInView = findViewById(R.id.bookingDetailsCheckIn);
        checkOutView = findViewById(R.id.bookingDetailsCheckOut);
        nightsView = findViewById(R.id.bookingDetailsNights);
        guestsView = findViewById(R.id.bookingDetailsGuests);
        roomsView = findViewById(R.id.bookingDetailsRooms);
        perNightView = findViewById(R.id.bookingDetailsPerNight);
        totalView = findViewById(R.id.bookingDetailsTotal);
        customerNameView = findViewById(R.id.bookingDetailsCustomerName);
        customerEmailView = findViewById(R.id.bookingDetailsCustomerEmail);

        payButton.setOnClickListener(v -> {
            if (booking == null) {
                return;
            }
            startActivity(PaymentActivity.intent(this, bookingId, booking.getBookingReference()));
        });
        invoiceButton.setOnClickListener(v -> {
            if (booking == null) {
                return;
            }
            startActivity(InvoiceActivity.intent(this, bookingId, booking.getBookingReference()));
        });
        cancelButton.setOnClickListener(v -> confirmCancel());

        requireSession(session, loginLauncher, this::loadBooking);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (firstResume) {
            firstResume = false;
            return;
        }
        if (session.isAuthenticated() && !loading) {
            loadBooking();
        }
    }

    private void loadBooking() {
        if (loading) {
            return;
        }
        loading = true;
        scroll.setVisibility(View.GONE);
        stateView.setVisibility(View.VISIBLE);
        stateView.showLoading();

        repository.getBooking(bookingId, new ResultCallback<BookingResponse>() {
            @Override
            public void onSuccess(BookingResponse data) {
                loading = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                booking = data;
                bind(data);
                stateView.showContent();
                scroll.setVisibility(View.VISIBLE);
            }

            @Override
            public void onFailure(ApiFailure failure) {
                loading = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                if (failure.isUnauthorized()) {
                    session.handleUnauthorized();
                    requireSession(session, loginLauncher,
                            BookingDetailsActivity.this::loadBooking);
                    return;
                }
                stateView.showError(getString(R.string.booking_unavailable),
                        failure.message, v -> loadBooking());
            }
        });
    }

    private void bind(BookingResponse data) {
        referenceView.setText(UiUtils.safe(data.getBookingReference(), "â€”"));
        UiUtils.styleBookingStatus(statusBadge, data);

        accommodationView.setText(UiUtils.safe(data.getAccommodationName(),
                getString(R.string.accommodation_unavailable)));
        roomTypeView.setText(UiUtils.safe(data.getRoomType(), ""));
        amountView.setText(UiUtils.money(data.getSubtotal()));

        checkInView.setText(UiUtils.date(data.getCheckInDate()));
        checkOutView.setText(UiUtils.date(data.getCheckOutDate()));

        int nights = data.getTotalNights() == null ? 0 : data.getTotalNights();
        int guests = data.getGuestCount() == null ? 0 : data.getGuestCount();
        int rooms = data.getRoomQuantity() == null ? 0 : data.getRoomQuantity();

        nightsView.setText(getString(R.string.stay_nights_label, nights));
        guestsView.setText(getString(R.string.stay_guests_label, guests));
        roomsView.setText(getString(R.string.stay_rooms_label, rooms));
        perNightView.setText(UiUtils.money(data.getPricePerNight()));
        totalView.setText(UiUtils.money(data.getSubtotal()));

        UserResponse user = session.getUser();
        customerNameView.setText(UiUtils.safe(data.getCustomerName(),
                user == null ? "â€”" : UiUtils.safe(user.getFullName(), "â€”")));
        customerEmailView.setText(UiUtils.safe(data.getCustomerEmail(),
                user == null ? "â€”" : UiUtils.safe(user.getEmail(), "â€”")));

        payButton.setVisibility(data.isPendingPayment() ? View.VISIBLE : View.GONE);
        invoiceButton.setVisibility(data.isConfirmed() ? View.VISIBLE : View.GONE);
        cancelButton.setVisibility(data.isCancelled() ? View.GONE : View.VISIBLE);
    }

    private void confirmCancel() {
        if (booking == null || cancelling || booking.isCancelled()) {
            return;
        }
        String body = getString(R.string.booking_cancel_dialog_body);
        if (booking.isConfirmed()) {
            body = body + "\n\n" + getString(R.string.booking_cancel_dialog_paid);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.booking_cancel_dialog_title)
                .setMessage(body)
                .setNegativeButton(R.string.booking_cancel_keep, null)
                .setPositiveButton(R.string.booking_cancel_action, (dialog, which) -> requestCancel())
                .show();
    }

    private void requestCancel() {
        if (booking == null || cancelling) {
            return;
        }
        cancelling = true;
        cancelButton.setEnabled(false);
        cancelButton.setText(R.string.booking_cancel_in_progress);

        repository.cancelBooking(bookingId, new ResultCallback<BookingResponse>() {
            @Override
            public void onSuccess(BookingResponse data) {
                cancelling = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                cancelButton.setEnabled(true);
                cancelButton.setText(R.string.booking_cancel_cta);
                if (data != null) {
                    booking = data;
                    bind(data);
                }
                new MaterialAlertDialogBuilder(BookingDetailsActivity.this)
                        .setMessage(R.string.booking_cancel_success)
                        .setPositiveButton(R.string.close, null)
                        .show();
            }

            @Override
            public void onFailure(ApiFailure failure) {
                cancelling = false;
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                cancelButton.setEnabled(true);
                cancelButton.setText(R.string.booking_cancel_cta);

                if (failure.isUnauthorized()) {
                    session.handleUnauthorized();
                    requireSession(session, loginLauncher,
                            BookingDetailsActivity.this::loadBooking);
                    return;
                }
                if (failure.isConflict()) {
                    new MaterialAlertDialogBuilder(BookingDetailsActivity.this)
                            .setMessage(R.string.booking_cancel_conflict)
                            .setPositiveButton(R.string.close, null)
                            .show();
                    loadBooking();
                    return;
                }
                String message = failure.isNetworkError()
                        ? getString(R.string.booking_cancel_offline)
                        : getString(R.string.booking_cancel_failed) + "\n\n"
                                + UiUtils.safe(failure.message, "");
                new MaterialAlertDialogBuilder(BookingDetailsActivity.this)
                        .setMessage(message)
                        .setPositiveButton(R.string.close, null)
                        .show();
            }
        });
    }
}

