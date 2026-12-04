package com.project.travixa.ui.room;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.project.travixa.R;
import com.project.travixa.data.catalog.CatalogDataSource;
import com.project.travixa.data.catalog.CatalogRepository;
import com.project.travixa.data.catalog.CatalogResultCallback;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.model.RoomResponse;
import com.project.travixa.ui.adapter.RoomAdapter;
import com.project.travixa.ui.booking.BookingActivity;
import com.project.travixa.ui.common.BaseActivity;
import com.project.travixa.ui.common.BottomNavHelper;
import com.project.travixa.ui.common.CatalogSourceBadge;
import com.project.travixa.ui.common.StateView;
import com.project.travixa.util.UiUtils;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** Room types with quantity selection bounded by server inventory. */
public class RoomSelectionActivity extends BaseActivity {

    private static final String EXTRA_ACCOMMODATION_ID =
            "com.project.travixa.extra.ACCOMMODATION_ID";
    private static final String EXTRA_ACCOMMODATION_NAME =
            "com.project.travixa.extra.ACCOMMODATION_NAME";
    private static final String EXTRA_DESTINATION_NAME =
            "com.project.travixa.extra.DESTINATION_NAME";

    public static Intent intent(Context context, long accommodationId,
                                String accommodationName, String destinationName) {
        Intent intent = new Intent(context, RoomSelectionActivity.class);
        intent.putExtra(EXTRA_ACCOMMODATION_ID, accommodationId);
        intent.putExtra(EXTRA_ACCOMMODATION_NAME, accommodationName);
        intent.putExtra(EXTRA_DESTINATION_NAME, destinationName);
        return intent;
    }

    private CatalogRepository repository;
    private RoomAdapter adapter;
    private RecyclerView list;
    private StateView stateView;
    private TextView selectionSummary;
    private TextView selectionTotal;
    private MaterialButton continueButton;

    private long accommodationId;
    private String accommodationName;
    private String destinationName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_room_selection);
        BottomNavHelper.attach(this, R.id.nav_explore);

        accommodationId = getIntent().getLongExtra(EXTRA_ACCOMMODATION_ID, -1L);
        accommodationName = getIntent().getStringExtra(EXTRA_ACCOMMODATION_NAME);
        destinationName = getIntent().getStringExtra(EXTRA_DESTINATION_NAME);
        if (accommodationId <= 0) {
            finish();
            return;
        }

        repository = CatalogRepository.get(this);
        MaterialToolbar toolbar = findViewById(R.id.roomToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        TextView subtitle = findViewById(R.id.roomSubtitle);
        subtitle.setText(getString(R.string.rooms_subtitle,
                UiUtils.safe(accommodationName, ""),
                UiUtils.safe(destinationName, "")));

        list = findViewById(R.id.roomList);
        stateView = findViewById(R.id.roomState);
        selectionSummary = findViewById(R.id.roomSelectionSummary);
        selectionTotal = findViewById(R.id.roomSelectionTotal);
        continueButton = findViewById(R.id.roomContinue);

        adapter = new RoomAdapter(this::updateSelectionBar);
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        continueButton.setOnClickListener(v -> continueToBooking());
        updateSelectionBar();
        load();
    }

    private void load() {
        stateView.setVisibility(View.VISIBLE);
        stateView.showLoading();
        list.setVisibility(View.GONE);

        repository.getRooms(accommodationId, new CatalogResultCallback<List<RoomResponse>>() {
            @Override
            public void onSuccess(List<RoomResponse> data, CatalogDataSource source) {
                CatalogSourceBadge.bind(findViewById(R.id.roomSource), source);
                List<RoomResponse> active = new ArrayList<>();
                if (data != null) {
                    for (RoomResponse room : data) {
                        if (room.isActive()) {
                            active.add(room);
                        }
                    }
                }
                adapter.submitList(active);
                if (active.isEmpty()) {
                    stateView.showEmpty(R.drawable.ic_bed,
                            getString(R.string.rooms_empty_title),
                            getString(R.string.rooms_empty_body),
                            getString(R.string.back),
                            v -> finish());
                } else {
                    stateView.showContent();
                    list.setVisibility(View.VISIBLE);
                }
            }

            @Override
            public void onFailure(ApiFailure failure) {
                stateView.showError(failure.message, v -> load());
            }
        });
    }

    private void updateSelectionBar() {
        RoomResponse room = adapter.getSelectedRoom();
        int quantity = adapter.getSelectedQuantity();
        if (room == null || quantity <= 0) {
            selectionSummary.setText(R.string.rooms_select_hint);
            selectionTotal.setText("—");
            continueButton.setEnabled(false);
            continueButton.setAlpha(0.5f);
            return;
        }
        selectionSummary.setText(room.getRoomType() + " × " + quantity);
        BigDecimal price = room.getPricePerNight() == null
                ? BigDecimal.ZERO
                : room.getPricePerNight();
        selectionTotal.setText(UiUtils.money(price.multiply(BigDecimal.valueOf(quantity))));
        continueButton.setEnabled(true);
        continueButton.setAlpha(1f);
    }

    private void continueToBooking() {
        RoomResponse room = adapter.getSelectedRoom();
        int quantity = adapter.getSelectedQuantity();
        if (room == null || quantity <= 0) {
            return;
        }
        startActivity(BookingActivity.intent(this,
                room.getId(),
                room.getRoomType(),
                room.getPricePerNight() == null ? "0" : room.getPricePerNight().toPlainString(),
                room.getCapacity() == null ? 1 : room.getCapacity(),
                room.getTotalRooms() == null ? 1 : room.getTotalRooms(),
                quantity,
                accommodationId,
                accommodationName,
                destinationName,
                room.getImageUrl(),
                room.getImageUrls(),
                room.getFacilities() == null ? "" : TextUtils.join(" · ", room.getFacilities()),
                room.getBedConfiguration(),
                room.getImageNote()));
    }
}
