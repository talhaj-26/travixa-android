package com.project.travixa.ui.booking;

import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.core.content.ContextCompat;
import androidx.viewpager2.widget.ViewPager2;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.datepicker.CalendarConstraints;
import com.google.android.material.datepicker.DateValidatorPointForward;
import com.google.android.material.datepicker.MaterialDatePicker;
import com.project.travixa.MainActivity;
import com.project.travixa.R;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.ResultCallback;
import com.project.travixa.network.TravixaRepository;
import com.project.travixa.network.model.BookingRequest;
import com.project.travixa.network.model.BookingResponse;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.adapter.RoomImagePagerAdapter;
import com.project.travixa.ui.auth.LoginActivity;
import com.project.travixa.ui.common.BaseActivity;
import com.project.travixa.ui.payment.PaymentActivity;
import com.project.travixa.util.UiUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;

/**
 * Booking form for a single room selection.
 *
 * <p>Guests may inspect the stay and estimate, but the request can only be
 * submitted by an authenticated customer. Only backend-accepted fields are
 * sent ({@code roomId}, dates, guest count, room quantity); prices, totals,
 * status and reference always come back from the server.</p>
 */
public class BookingActivity extends BaseActivity implements SessionManager.SessionListener {

    private static final String EXTRA_ROOM_ID = "com.project.travixa.extra.ROOM_ID";
    private static final String EXTRA_ROOM_TYPE = "com.project.travixa.extra.ROOM_TYPE";
    private static final String EXTRA_PRICE = "com.project.travixa.extra.ROOM_PRICE";
    private static final String EXTRA_CAPACITY = "com.project.travixa.extra.ROOM_CAPACITY";
    private static final String EXTRA_TOTAL_ROOMS = "com.project.travixa.extra.ROOM_TOTAL";
    private static final String EXTRA_QUANTITY = "com.project.travixa.extra.ROOM_QUANTITY";
    private static final String EXTRA_ACCOMMODATION_ID = "com.project.travixa.extra.ACCOMMODATION_ID";
    private static final String EXTRA_ACCOMMODATION_NAME =
            "com.project.travixa.extra.ACCOMMODATION_NAME";
    private static final String EXTRA_DESTINATION_NAME = "com.project.travixa.extra.DESTINATION_NAME";
    private static final String EXTRA_IMAGE_URL = "com.project.travixa.extra.ROOM_IMAGE";
    private static final String EXTRA_ROOM_IMAGES = "com.project.travixa.extra.ROOM_IMAGES";
    private static final String EXTRA_ROOM_FACILITIES = "com.project.travixa.extra.ROOM_FACILITIES";
    private static final String EXTRA_ROOM_BED = "com.project.travixa.extra.ROOM_BED";
    private static final String EXTRA_ROOM_IMAGE_NOTE = "com.project.travixa.extra.ROOM_IMAGE_NOTE";

    private static final long DAY_MILLIS = 24L * 60L * 60L * 1000L;

    public static Intent intent(Context context,
                                long roomId,
                                String roomType,
                                String pricePerNight,
                                int capacity,
                                int totalRooms,
                                int quantity,
                                long accommodationId,
                                String accommodationName,
                                String destinationName,
                                String imageUrl,
                                List<String> roomImages,
                                String roomFacilities,
                                String roomBed,
                                String imageNote) {
        Intent intent = new Intent(context, BookingActivity.class);
        intent.putExtra(EXTRA_ROOM_ID, roomId);
        intent.putExtra(EXTRA_ROOM_TYPE, roomType);
        intent.putExtra(EXTRA_PRICE, pricePerNight);
        intent.putExtra(EXTRA_CAPACITY, capacity);
        intent.putExtra(EXTRA_TOTAL_ROOMS, totalRooms);
        intent.putExtra(EXTRA_QUANTITY, quantity);
        intent.putExtra(EXTRA_ACCOMMODATION_ID, accommodationId);
        intent.putExtra(EXTRA_ACCOMMODATION_NAME, accommodationName);
        intent.putExtra(EXTRA_DESTINATION_NAME, destinationName);
        intent.putExtra(EXTRA_IMAGE_URL, imageUrl);
        intent.putStringArrayListExtra(EXTRA_ROOM_IMAGES,
                roomImages == null ? null : new ArrayList<>(roomImages));
        intent.putExtra(EXTRA_ROOM_FACILITIES, roomFacilities);
        intent.putExtra(EXTRA_ROOM_BED, roomBed);
        intent.putExtra(EXTRA_ROOM_IMAGE_NOTE, imageNote);
        return intent;
    }

    private final ActivityResultLauncher<Intent> loginLauncher =
            registerForActivityResult(new ActivityResultContracts.StartActivityForResult(),
                    result -> applyAuthState());

    private TravixaRepository repository;
    private SessionManager session;

    private long roomId;
    private long accommodationId;
    private String roomType;
    private String accommodationName;
    private String destinationName;
    private String imageUrl;
    private List<String> roomImages = new ArrayList<>();
    private String roomFacilities;
    private String roomBed;
    private String imageNote;
    private BigDecimal pricePerNight;
    private int capacity;
    private int totalRooms;

    private int guestCount;
    private int roomQuantity;

    private Calendar checkIn;
    private Calendar checkOut;

    private MaterialButton submit;
    private ProgressBar progress;
    private TextView errorView;
    private View guestGate;

    private TextView guestValue;
    private TextView guestHint;
    private TextView roomValue;
    private TextView roomHint;
    private ImageButton guestMinus;
    private ImageButton guestPlus;
    private ImageButton roomMinus;
    private ImageButton roomPlus;

    private TextView checkInValue;
    private TextView checkOutValue;
    private TextView nightsValue;
    private TextView nightlyValue;
    private TextView subtotalValue;

    private ViewPager2 roomPager;
    private RoomImagePagerAdapter roomPagerAdapter;
    private LinearLayout roomDots;
    private final Handler carouselHandler = new Handler(Looper.getMainLooper());
    private final Runnable carouselTick = this::advanceCarousel;
    private int currentSlide;

    private boolean submitting;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_booking);

        roomId = getIntent().getLongExtra(EXTRA_ROOM_ID, -1L);
        accommodationId = getIntent().getLongExtra(EXTRA_ACCOMMODATION_ID, -1L);
        roomType = getIntent().getStringExtra(EXTRA_ROOM_TYPE);
        accommodationName = getIntent().getStringExtra(EXTRA_ACCOMMODATION_NAME);
        destinationName = getIntent().getStringExtra(EXTRA_DESTINATION_NAME);
        imageUrl = getIntent().getStringExtra(EXTRA_IMAGE_URL);
        ArrayList<String> incomingImages = getIntent().getStringArrayListExtra(EXTRA_ROOM_IMAGES);
        if (incomingImages != null) roomImages.addAll(incomingImages);
        if (roomImages.isEmpty() && imageUrl != null && !imageUrl.trim().isEmpty()) {
            roomImages.add(imageUrl);
        }
        roomFacilities = getIntent().getStringExtra(EXTRA_ROOM_FACILITIES);
        roomBed = getIntent().getStringExtra(EXTRA_ROOM_BED);
        imageNote = getIntent().getStringExtra(EXTRA_ROOM_IMAGE_NOTE);
        capacity = Math.max(1, getIntent().getIntExtra(EXTRA_CAPACITY, 1));
        totalRooms = Math.max(1, getIntent().getIntExtra(EXTRA_TOTAL_ROOMS, 1));
        int initialQuantity = getIntent().getIntExtra(EXTRA_QUANTITY, 1);

        String price = getIntent().getStringExtra(EXTRA_PRICE);
        try {
            pricePerNight = new BigDecimal(price == null ? "0" : price);
        } catch (NumberFormatException exception) {
            pricePerNight = BigDecimal.ZERO;
        }

        if (roomId <= 0) {
            finish();
            return;
        }

        roomQuantity = clamp(initialQuantity, 1, totalRooms);
        guestCount = 1;
        checkIn = UiUtils.utcToday(1);
        checkOut = UiUtils.utcToday(3);

        repository = TravixaRepository.get(this);
        session = SessionManager.get(this);

        MaterialToolbar toolbar = findViewById(R.id.bookingToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_quick_nav);
        toolbar.setOnMenuItemClickListener(item -> openMainTab(item));

        submit = findViewById(R.id.bookingSubmit);
        progress = findViewById(R.id.bookingProgress);
        errorView = findViewById(R.id.bookingError);
        guestGate = findViewById(R.id.bookingGuestGate);

        guestValue = findViewById(R.id.bookingGuestValue);
        guestHint = findViewById(R.id.bookingGuestHint);
        roomValue = findViewById(R.id.bookingRoomValue);
        roomHint = findViewById(R.id.bookingRoomHint);
        guestMinus = findViewById(R.id.bookingGuestMinus);
        guestPlus = findViewById(R.id.bookingGuestPlus);
        roomMinus = findViewById(R.id.bookingRoomMinus);
        roomPlus = findViewById(R.id.bookingRoomPlus);

        checkInValue = findViewById(R.id.bookingCheckIn);
        checkOutValue = findViewById(R.id.bookingCheckOut);
        nightsValue = findViewById(R.id.bookingNightsValue);
        nightlyValue = findViewById(R.id.bookingNightlyValue);
        subtotalValue = findViewById(R.id.bookingSubtotalValue);

        bindSummary();
        wireSteppers();
        wireDates();

        submit.setOnClickListener(v ->
                requireSession(session, loginLauncher, this::submitBooking));
        findViewById(R.id.bookingSignIn).setOnClickListener(v ->
                requireSession(session, loginLauncher, this::applyAuthState));

        session.addListener(this);
        applyAuthState();
        refresh();
    }

    @Override
    protected void onResume() {
        super.onResume();
        startCarousel();
    }

    @Override
    protected void onPause() {
        stopCarousel();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopCarousel();
        if (session != null) {
            session.removeListener(this);
        }
        super.onDestroy();
    }

    @Override
    public void onSessionChanged(SessionManager.State state, UserResponse user) {
        applyAuthState();
    }

    private boolean openMainTab(MenuItem item) {
        int tab;
        if (item.getItemId() == R.id.quick_home) tab = R.id.nav_home;
        else if (item.getItemId() == R.id.quick_explore) tab = R.id.nav_explore;
        else if (item.getItemId() == R.id.quick_bookings) tab = R.id.nav_bookings;
        else if (item.getItemId() == R.id.quick_profile) tab = R.id.nav_profile;
        else return false;
        startActivity(MainActivity.intent(this, tab));
        return true;
    }

    private void bindSummary() {
        TextView accommodation = findViewById(R.id.bookingSummaryAccommodation);
        TextView room = findViewById(R.id.bookingSummaryRoom);
        TextView price = findViewById(R.id.bookingSummaryPrice);
        TextView meta = findViewById(R.id.bookingSummaryMeta);
        TextView note = findViewById(R.id.bookingImageNote);

        accommodation.setText(UiUtils.safe(accommodationName, getString(R.string.accommodation_unavailable)));
        String roomLabel = UiUtils.safe(roomType, getString(R.string.room_unavailable));
        if (destinationName != null && !destinationName.trim().isEmpty()) {
            roomLabel = roomLabel + " · " + destinationName;
        }
        room.setText(roomLabel);
        price.setText(getString(R.string.accommodation_from_price, UiUtils.money(pricePerNight)));

        StringBuilder details = new StringBuilder();
        details.append(getString(R.string.rooms_capacity, capacity));
        if (roomBed != null && !roomBed.trim().isEmpty()) {
            details.append(" · ").append(roomBed.trim());
        }
        if (roomFacilities != null && !roomFacilities.trim().isEmpty()) {
            details.append(" · ").append(roomFacilities.trim());
        }
        meta.setText(details.toString());
        meta.setVisibility(View.VISIBLE);
        if (imageNote != null && !imageNote.trim().isEmpty()) {
            note.setText(imageNote.trim());
            note.setVisibility(View.VISIBLE);
        } else {
            note.setVisibility(View.GONE);
        }

        roomPager = findViewById(R.id.bookingRoomPager);
        roomDots = findViewById(R.id.bookingRoomDots);
        roomPagerAdapter = new RoomImagePagerAdapter();
        roomPagerAdapter.submitList(roomImages);
        roomPager.setAdapter(roomPagerAdapter);
        buildDots(roomPagerAdapter.getItemCount());
        roomPager.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override public void onPageSelected(int position) {
                currentSlide = position;
                updateDots();
            }
        });
    }

    private void buildDots(int count) {
        roomDots.removeAllViews();
        for (int i = 0; i < count; i++) {
            View dot = new View(this);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(10, 10);
            params.setMargins(4, 0, 4, 0);
            dot.setLayoutParams(params);
            roomDots.addView(dot);
        }
        updateDots();
    }

    private void updateDots() {
        for (int i = 0; i < roomDots.getChildCount(); i++) {
            View dot = roomDots.getChildAt(i);
            GradientDrawable drawable = new GradientDrawable();
            drawable.setShape(GradientDrawable.OVAL);
            drawable.setColor(ContextCompat.getColor(this,
                    i == currentSlide ? R.color.teal_700 : R.color.white_80));
            dot.setBackground(drawable);
        }
    }

    private void advanceCarousel() {
        if (roomPager == null || roomPagerAdapter == null || roomPagerAdapter.getItemCount() < 2) return;
        currentSlide = (currentSlide + 1) % roomPagerAdapter.getItemCount();
        roomPager.setCurrentItem(currentSlide, true);
        carouselHandler.postDelayed(carouselTick, 4000L);
    }

    private void startCarousel() {
        if (roomPagerAdapter != null && roomPagerAdapter.getItemCount() > 1) {
            carouselHandler.removeCallbacks(carouselTick);
            carouselHandler.postDelayed(carouselTick, 4000L);
        }
    }

    private void stopCarousel() {
        carouselHandler.removeCallbacks(carouselTick);
    }

    private void wireSteppers() {
        guestMinus.setOnClickListener(v -> changeGuests(-1));
        guestPlus.setOnClickListener(v -> changeGuests(1));
        roomMinus.setOnClickListener(v -> changeRooms(-1));
        roomPlus.setOnClickListener(v -> changeRooms(1));
    }

    private void wireDates() {
        findViewById(R.id.bookingCheckInField).setOnClickListener(v -> pickDate(true));
        findViewById(R.id.bookingCheckOutField).setOnClickListener(v -> pickDate(false));
    }

    private void pickDate(boolean isCheckIn) {
        MaterialDatePicker.Builder<Long> builder = MaterialDatePicker.Builder.datePicker()
                .setTheme(R.style.Theme_Travixa_Picker);
        if (isCheckIn) {
            builder.setTitleText(R.string.booking_check_in)
                    .setSelection(checkIn.getTimeInMillis())
                    .setCalendarConstraints(new CalendarConstraints.Builder()
                            .setValidator(DateValidatorPointForward.from(
                                    UiUtils.utcToday(0).getTimeInMillis()))
                            .build());
        } else {
            builder.setTitleText(R.string.booking_check_out)
                    .setSelection(checkOut.getTimeInMillis())
                    .setCalendarConstraints(new CalendarConstraints.Builder()
                            .setValidator(DateValidatorPointForward.from(
                                    checkIn.getTimeInMillis() + DAY_MILLIS))
                            .build());
        }

        MaterialDatePicker<Long> picker = builder.build();
        picker.addOnPositiveButtonClickListener(selection -> {
            if (selection == null) {
                return;
            }
            Calendar picked = UiUtils.fromPickerMillis(selection);
            if (isCheckIn) {
                checkIn = picked;
                if (!checkOut.after(checkIn)) {
                    checkOut = (Calendar) checkIn.clone();
                    checkOut.add(Calendar.DAY_OF_MONTH, 1);
                }
            } else {
                checkOut = picked;
            }
            refresh();
        });
        picker.show(getSupportFragmentManager(),
                isCheckIn ? "booking_check_in" : "booking_check_out");
    }

    private void changeGuests(int delta) {
        int maxGuests = capacity * roomQuantity;
        guestCount = clamp(guestCount + delta, 1, Math.max(1, maxGuests));
        refresh();
    }

    private void changeRooms(int delta) {
        int candidate = clamp(roomQuantity + delta, 1, totalRooms);
        if (capacity * candidate < guestCount) {
            return;
        }
        roomQuantity = candidate;
        refresh();
    }

    private void refresh() {
        int maxGuests = capacity * roomQuantity;

        guestValue.setText(String.valueOf(guestCount));
        guestHint.setText(getString(R.string.booking_guest_max_hint, maxGuests));
        roomValue.setText(String.valueOf(roomQuantity));
        roomHint.setText(getString(R.string.rooms_max_hint, totalRooms));

        boolean guestMinusOn = guestCount > 1;
        boolean guestPlusOn = guestCount < maxGuests;
        boolean roomMinusOn = roomQuantity > 1 && capacity * (roomQuantity - 1) >= guestCount;
        boolean roomPlusOn = roomQuantity < totalRooms;

        applyEnabled(guestMinus, guestMinusOn);
        applyEnabled(guestPlus, guestPlusOn);
        applyEnabled(roomMinus, roomMinusOn);
        applyEnabled(roomPlus, roomPlusOn);

        checkInValue.setText(UiUtils.date(UiUtils.isoDateOf(checkIn)));
        checkOutValue.setText(UiUtils.date(UiUtils.isoDateOf(checkOut)));

        long nights = Math.max(1, UiUtils.nightsBetween(checkIn, checkOut));
        BigDecimal nightly = pricePerNight.multiply(BigDecimal.valueOf(roomQuantity));
        BigDecimal subtotal = nightly.multiply(BigDecimal.valueOf(nights));

        nightsValue.setText(getString(R.string.stay_nights_label, nights));
        nightlyValue.setText(UiUtils.money(nightly));
        subtotalValue.setText(UiUtils.money(subtotal));
    }

    private void applyAuthState() {
        if (guestGate == null) {
            return;
        }
        guestGate.setVisibility(session.isAuthenticated() ? View.GONE : View.VISIBLE);
    }

    private String validate() {
        if (checkIn == null || checkOut == null) {
            return getString(R.string.booking_form_incomplete);
        }
        if (!checkOut.after(checkIn)) {
            return getString(R.string.booking_date_error);
        }
        if (checkIn.before(UiUtils.utcToday(0))) {
            return getString(R.string.booking_past_error);
        }
        if (roomQuantity < 1) {
            return getString(R.string.booking_rooms_error);
        }
        if (roomQuantity > totalRooms) {
            return getString(R.string.rooms_inventory_error, totalRooms);
        }
        if (guestCount < 1) {
            return getString(R.string.booking_form_incomplete);
        }
        if (guestCount > capacity * roomQuantity) {
            return getString(R.string.booking_guests_error);
        }
        return null;
    }

    private void submitBooking() {
        if (submitting) {
            return;
        }
        String problem = validate();
        if (problem != null) {
            showError(problem);
            return;
        }
        hideError();
        setSubmitting(true);

        BookingRequest request = new BookingRequest(
                roomId,
                UiUtils.isoDateOf(checkIn),
                UiUtils.isoDateOf(checkOut),
                guestCount,
                roomQuantity);

        repository.createBooking(request, new ResultCallback<BookingResponse>() {
            @Override
            public void onSuccess(BookingResponse booking) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSubmitting(false);
                if (booking == null || booking.getId() == null) {
                    showError(getString(R.string.state_error_body));
                    return;
                }
                UiUtils.toast(findViewById(R.id.bookingSubmit),
                        getString(R.string.booking_created));
                startActivity(PaymentActivity.intent(BookingActivity.this,
                        booking.getId(), booking.getBookingReference()));
                finish();
            }

            @Override
            public void onFailure(ApiFailure failure) {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setSubmitting(false);
                if (failure.isUnauthorized()) {
                    session.handleUnauthorized();
                    applyAuthState();
                    showError(getString(R.string.session_expired_short));
                    return;
                }
                String message = failure.message == null ? "" : failure.message.toLowerCase(Locale.US);
                if (message.contains("room not found")) {
                    // Firestore-only demo rooms are not registered with the
                    // booking backend; explain that instead of a raw id error.
                    showError(getString(R.string.booking_demo_room_unavailable));
                    return;
                }
                showError(failure.message);
            }
        });
    }

    private void setSubmitting(boolean active) {
        submitting = active;
        submit.setEnabled(!active);
        submit.setText(active ? R.string.booking_submitting : R.string.booking_submit);
        progress.setVisibility(active ? View.VISIBLE : View.GONE);
    }

    private void showError(String message) {
        errorView.setText(message);
        errorView.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        errorView.setVisibility(View.GONE);
    }

    private static void applyEnabled(View view, boolean enabled) {
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1f : 0.35f);
    }

    private static int clamp(int value, int min, int max) {
        if (value < min) {
            return min;
        }
        return Math.min(value, max);
    }
}
