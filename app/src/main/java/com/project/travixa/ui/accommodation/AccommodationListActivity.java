package com.project.travixa.ui.accommodation;

import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.appbar.MaterialToolbar;
import com.project.travixa.R;
import com.project.travixa.data.catalog.CatalogDataSource;
import com.project.travixa.data.catalog.CatalogRepository;
import com.project.travixa.data.catalog.CatalogResultCallback;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.ui.adapter.AccommodationAdapter;
import com.project.travixa.ui.common.BaseActivity;
import com.project.travixa.ui.common.BottomNavHelper;
import com.project.travixa.ui.common.StateView;
import com.project.travixa.ui.common.CatalogSourceBadge;
import com.project.travixa.util.UiUtils;

import java.util.ArrayList;
import java.util.List;

/** Accommodation list for a selected destination. */
public class AccommodationListActivity extends BaseActivity {

    private static final String EXTRA_DESTINATION_ID =
            "com.project.travixa.extra.DESTINATION_ID";
    private static final String EXTRA_DESTINATION_NAME =
            "com.project.travixa.extra.DESTINATION_NAME";

    public static Intent intent(Context context, long destinationId, String destinationName) {
        Intent intent = new Intent(context, AccommodationListActivity.class);
        intent.putExtra(EXTRA_DESTINATION_ID, destinationId);
        intent.putExtra(EXTRA_DESTINATION_NAME, destinationName);
        return intent;
    }

    private CatalogRepository repository;
    private AccommodationAdapter adapter;
    private RecyclerView list;
    private StateView stateView;
    private long destinationId;
    private String destinationName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_accommodation_list);
        BottomNavHelper.attach(this, R.id.nav_explore);

        destinationId = getIntent().getLongExtra(EXTRA_DESTINATION_ID, -1L);
        destinationName = getIntent().getStringExtra(EXTRA_DESTINATION_NAME);
        if (destinationId <= 0) {
            finish();
            return;
        }

        repository = CatalogRepository.get(this);
        MaterialToolbar toolbar = findViewById(R.id.accommodationListToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.setTitle(R.string.accommodations_title);

        TextView subtitle = findViewById(R.id.accommodationListSubtitle);
        subtitle.setText(getString(R.string.accommodations_subtitle,
                UiUtils.safe(destinationName, "")));

        list = findViewById(R.id.accommodationList);
        stateView = findViewById(R.id.accommodationListState);
        adapter = new AccommodationAdapter(R.layout.item_accommodation,
                accommodation -> startActivity(AccommodationDetailsActivity.intent(
                        this, accommodation.getId())));
        list.setLayoutManager(new LinearLayoutManager(this));
        list.setAdapter(adapter);

        load();
    }

    private void load() {
        stateView.setVisibility(View.VISIBLE);
        stateView.showLoading();
        list.setVisibility(View.GONE);

        repository.getAccommodationsForDestination(destinationId,
                new CatalogResultCallback<List<AccommodationResponse>>() {
                    @Override
                    public void onSuccess(List<AccommodationResponse> data, CatalogDataSource source) {
                        CatalogSourceBadge.bind(findViewById(R.id.accommodationListSource), source);
                        List<AccommodationResponse> active = new ArrayList<>();
                        if (data != null) {
                            for (AccommodationResponse accommodation : data) {
                                if (accommodation.isActive()) {
                                    active.add(accommodation);
                                }
                            }
                        }
                        adapter.submitList(active);
                        if (active.isEmpty()) {
                            stateView.showEmpty(R.drawable.ic_bed,
                                    getString(R.string.accommodations_empty_title),
                                    getString(R.string.accommodations_empty_body),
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
}
