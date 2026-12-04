package com.project.travixa.ui.accommodation;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.project.travixa.R;
import com.project.travixa.data.catalog.CatalogDataSource;
import com.project.travixa.data.catalog.CatalogRepository;
import com.project.travixa.data.catalog.CatalogResultCallback;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.RoomResponse;
import com.project.travixa.ui.adapter.RoomSummaryAdapter;
import com.project.travixa.ui.common.BaseActivity;
import com.project.travixa.ui.common.BottomNavHelper;
import com.project.travixa.ui.common.CatalogSourceBadge;
import com.project.travixa.ui.common.StateView;
import com.project.travixa.ui.room.RoomSelectionActivity;
import com.project.travixa.util.Images;
import com.project.travixa.util.UiUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Property details with real description, contact and room information. */
public class AccommodationDetailsActivity extends BaseActivity {

    private static final String EXTRA_ID = "com.project.travixa.extra.ACCOMMODATION_ID";

    public static Intent intent(Context context, long accommodationId) {
        Intent intent = new Intent(context, AccommodationDetailsActivity.class);
        intent.putExtra(EXTRA_ID, accommodationId);
        return intent;
    }

    private CatalogRepository repository;
    private StateView stateView;
    private NestedScrollView scroll;
    private RoomSummaryAdapter roomAdapter;
    private RecyclerView roomList;
    private TextView roomCount;
    private TextView roomState;
    private MaterialButton chooseRoom;
    private ChipGroup facilitiesGroup;
    private View facilitiesTitle;
    private View demoNote;

    private long accommodationId;
    private AccommodationResponse accommodation;
    private boolean hasRooms;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_accommodation_details);
        BottomNavHelper.attach(this, R.id.nav_explore, R.id.accommodationDetailScroll);

        accommodationId = getIntent().getLongExtra(EXTRA_ID, -1L);
        if (accommodationId <= 0) {
            finish();
            return;
        }

        repository = CatalogRepository.get(this);
        stateView = findViewById(R.id.accommodationDetailState);
        scroll = findViewById(R.id.accommodationDetailScroll);
        chooseRoom = findViewById(R.id.accommodationChooseRoom);
        facilitiesGroup = findViewById(R.id.accommodationFacilities);
        facilitiesTitle = findViewById(R.id.accommodationFacilitiesTitle);
        demoNote = findViewById(R.id.accommodationDemoNote);

        roomList = findViewById(R.id.accommodationRoomList);
        roomCount = findViewById(R.id.accommodationRoomsCount);
        roomState = findViewById(R.id.accommodationRoomsState);
        roomAdapter = new RoomSummaryAdapter();
        roomList.setLayoutManager(new LinearLayoutManager(this));
        roomList.setAdapter(roomAdapter);

        findViewById(R.id.accommodationDetailBack).setOnClickListener(v -> finish());
        chooseRoom.setOnClickListener(v -> {
            if (accommodation == null) {
                return;
            }
            startActivity(RoomSelectionActivity.intent(this,
                    accommodation.getId(),
                    accommodation.getName(),
                    accommodation.getDestinationName()));
        });

        load();
    }

    private void load() {
        stateView.setVisibility(View.VISIBLE);
        stateView.showLoading();
        scroll.setVisibility(View.GONE);

        repository.getAccommodation(accommodationId,
                new CatalogResultCallback<AccommodationResponse>() {
                    @Override
                    public void onSuccess(AccommodationResponse data, CatalogDataSource source) {
                        CatalogSourceBadge.bind(findViewById(R.id.accommodationDetailSource), source);
                        accommodation = data;
                        bind(data);
                        stateView.showContent();
                        scroll.setVisibility(View.VISIBLE);
                        loadRooms();
                    }

                    @Override
                    public void onFailure(ApiFailure failure) {
                        stateView.showError(getString(R.string.accommodation_unavailable),
                                failure.message, v -> load());
                    }
                });
    }

    private void bind(AccommodationResponse data) {
        Images.loadCatalog(findViewById(R.id.accommodationDetailImage), data.getImageUrl(),
                data.getFirebaseStoragePath(), data.getFirebaseImageUrl(), data.getCatalogDataSource());

        TextView name = findViewById(R.id.accommodationDetailName);
        TextView type = findViewById(R.id.accommodationDetailType);
        TextView address = findViewById(R.id.accommodationDetailAddress);
        TextView description = findViewById(R.id.accommodationDetailDescription);
        View contactRow = findViewById(R.id.accommodationContactRow);
        TextView contact = findViewById(R.id.accommodationDetailContact);

        name.setText(UiUtils.safe(data.getName(), getString(R.string.accommodation_unavailable)));
        String typeLabel = UiUtils.accommodationType(data.getType());
        if (!data.isActive()) {
            typeLabel = typeLabel + " · " + getString(R.string.accommodation_inactive_note);
        }
        type.setText(typeLabel);
        address.setText(UiUtils.safe(data.getAddress(),
                UiUtils.safe(data.getDestinationName(), "—")));
        description.setText(UiUtils.safe(data.getDescription(), ""));
        TextView imageNote = findViewById(R.id.accommodationImageNote);
        if (data.getImageNote() == null || data.getImageNote().trim().isEmpty()) {
            imageNote.setVisibility(View.GONE);
        } else {
            imageNote.setText(data.getImageNote().trim());
            imageNote.setVisibility(View.VISIBLE);
        }

        bindFacilities(data.getFacilities());
        boolean demoDisclosed = data.getDescription() != null
                && data.getDescription().toLowerCase(Locale.US).contains("demo");
        demoNote.setVisibility(data.isDemoListing() && !demoDisclosed
                ? View.VISIBLE : View.GONE);

        final String phone = data.getContactNumber();
        // Demo listings carry no verified commercial contact number, so we do
        // not present an unverified phone number as if it were real.
        if (phone == null || phone.trim().isEmpty() || data.isDemoListing()) {
            contactRow.setVisibility(View.GONE);
        } else {
            contactRow.setVisibility(View.VISIBLE);
            contact.setText(phone);
            contactRow.setOnClickListener(v -> dial(phone));
        }
    }

    private void bindFacilities(List<String> facilities) {
        facilitiesGroup.removeAllViews();
        if (facilities != null) {
            for (String facility : facilities) {
                if (facility == null || facility.trim().isEmpty()) {
                    continue;
                }
                Chip chip = new Chip(this);
                chip.setText(facility.trim());
                chip.setCheckable(false);
                chip.setClickable(false);
                chip.setChipBackgroundColorResource(R.color.teal_100);
                chip.setTextColor(ContextCompat.getColor(this, R.color.teal_700));
                chip.setChipStrokeWidth(0f);
                chip.setTextSize(12f);
                facilitiesGroup.addView(chip);
            }
        }
        boolean hasFacilities = facilitiesGroup.getChildCount() > 0;
        facilitiesGroup.setVisibility(hasFacilities ? View.VISIBLE : View.GONE);
        facilitiesTitle.setVisibility(hasFacilities ? View.VISIBLE : View.GONE);
    }

    private void loadRooms() {
        roomList.setVisibility(View.GONE);
        roomState.setVisibility(View.VISIBLE);
        roomState.setText(R.string.loading);
        roomState.setOnClickListener(null);

        repository.getRooms(accommodationId, new CatalogResultCallback<List<RoomResponse>>() {
            @Override
            public void onSuccess(List<RoomResponse> data, CatalogDataSource source) {
                CatalogSourceBadge.bind(findViewById(R.id.accommodationRoomsSource), source);
                List<RoomResponse> active = new ArrayList<>();
                if (data != null) {
                    for (RoomResponse room : data) {
                        if (room.isActive()) {
                            active.add(room);
                        }
                    }
                }
                hasRooms = !active.isEmpty();
                roomAdapter.submitList(active);
                roomCount.setText(getString(R.string.accommodation_rooms_count, active.size()));
                roomList.setVisibility(hasRooms ? View.VISIBLE : View.GONE);
                roomState.setVisibility(hasRooms ? View.GONE : View.VISIBLE);
                if (!hasRooms) {
                    roomState.setText(R.string.accommodation_no_active_rooms);
                }
                boolean canChoose = hasRooms && accommodation != null && accommodation.isActive();
                chooseRoom.setEnabled(canChoose);
                chooseRoom.setAlpha(canChoose ? 1f : 0.5f);
            }

            @Override
            public void onFailure(ApiFailure failure) {
                hasRooms = false;
                roomAdapter.submitList(new ArrayList<>());
                roomList.setVisibility(View.GONE);
                roomState.setVisibility(View.VISIBLE);
                roomState.setText(getString(R.string.accommodation_rooms_load_error,
                        failure.message));
                roomState.setOnClickListener(v -> loadRooms());
                chooseRoom.setEnabled(false);
                chooseRoom.setAlpha(0.5f);
            }
        });
    }

    private void dial(String phone) {
        Intent intent = new Intent(Intent.ACTION_DIAL,
                Uri.parse("tel:" + phone.replace(" ", "")));
        try {
            startActivity(intent);
        } catch (ActivityNotFoundException exception) {
            UiUtils.toast(findViewById(R.id.accommodationChooseRoom),
                    getString(R.string.call_property));
        }
    }
}
