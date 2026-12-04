package com.project.travixa.ui.destination;

import android.content.ActivityNotFoundException;
import android.content.Context;
import android.text.TextUtils;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.widget.NestedScrollView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.project.travixa.R;
import com.project.travixa.data.catalog.CatalogDataSource;
import com.project.travixa.data.catalog.CatalogRepository;
import com.project.travixa.data.catalog.CatalogResultCallback;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.ui.accommodation.AccommodationListActivity;
import com.project.travixa.ui.common.BaseActivity;
import com.project.travixa.ui.common.BottomNavHelper;
import com.project.travixa.ui.common.StateView;
import com.project.travixa.ui.common.CatalogSourceBadge;
import com.project.travixa.util.Images;
import com.project.travixa.util.UiUtils;

/** Image-led destination details backed by GET /destinations/{id}. */
public class DestinationDetailsActivity extends BaseActivity {

    private static final String EXTRA_ID = "com.project.travixa.extra.DESTINATION_ID";
    private static final String EXTRA_NAME = "com.project.travixa.extra.DESTINATION_NAME";

    public static Intent intent(Context context, long destinationId, String destinationName) {
        Intent intent = new Intent(context, DestinationDetailsActivity.class);
        intent.putExtra(EXTRA_ID, destinationId);
        intent.putExtra(EXTRA_NAME, destinationName);
        return intent;
    }

    private CatalogRepository repository;
    private StateView stateView;
    private NestedScrollView scroll;

    private android.widget.ImageView image;
    private TextView name;
    private TextView location;
    private TextView description;
    private TextView staysTitle;
    private MaterialButton staysButton;

    private long destinationId;
    private String destinationName;
    private String destinationCity;
    private MaterialButton mapsButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_destination_details);
        BottomNavHelper.attach(this, R.id.nav_explore, R.id.detailScroll);

        destinationId = getIntent().getLongExtra(EXTRA_ID, -1L);
        destinationName = getIntent().getStringExtra(EXTRA_NAME);
        if (destinationId <= 0) {
            finish();
            return;
        }

        repository = CatalogRepository.get(this);
        stateView = findViewById(R.id.detailState);
        scroll = findViewById(R.id.detailScroll);
        image = findViewById(R.id.detailImage);
        name = findViewById(R.id.detailName);
        location = findViewById(R.id.detailLocation);
        description = findViewById(R.id.detailDescription);
        staysTitle = findViewById(R.id.detailStaysTitle);
        staysButton = findViewById(R.id.detailStaysButton);
        mapsButton = findViewById(R.id.detailMapsButton);

        findViewById(R.id.detailBack).setOnClickListener(v -> finish());
        staysButton.setOnClickListener(v -> startActivity(
                AccommodationListActivity.intent(this, destinationId,
                        UiUtils.safe(destinationName, ""))));
        mapsButton.setOnClickListener(v -> openMaps());

        if (destinationName != null && !destinationName.trim().isEmpty()) {
            name.setText(destinationName);
            staysTitle.setText(getString(R.string.destination_stays, destinationName));
        }

        load();
    }

    private void bindTourismInfo(DestinationResponse destination) {
        bindSection(R.id.detailHistoryTitle, R.id.detailHistory, destination.getHistory());
        bindSection(R.id.detailCultureTitle, R.id.detailCulture, destination.getCulture());
        bindSection(R.id.detailCuisineTitle, R.id.detailCuisine, destination.getCuisine());

        ChipGroup attractions = findViewById(R.id.detailAttractions);
        View attractionsTitle = findViewById(R.id.detailAttractionsTitle);
        attractions.removeAllViews();
        if (destination.getAttractions() != null) {
            for (String place : destination.getAttractions()) {
                if (place == null || place.trim().isEmpty()) continue;
                Chip chip = new Chip(this);
                chip.setText(place.trim());
                chip.setCheckable(false);
                chip.setClickable(false);
                attractions.addView(chip);
            }
        }
        boolean hasAttractions = attractions.getChildCount() > 0;
        attractions.setVisibility(hasAttractions ? View.VISIBLE : View.GONE);
        attractionsTitle.setVisibility(hasAttractions ? View.VISIBLE : View.GONE);

        StringBuilder geography = new StringBuilder();
        appendLine(geography, getString(R.string.destination_upazila, destination.getUpazila()));
        appendLine(geography, getString(R.string.destination_area, destination.getArea()));
        appendLine(geography, getString(R.string.destination_boundaries, destination.getBoundaries()));
        bindSection(R.id.detailGeographyTitle, R.id.detailGeography, geography.toString());
        bindSection(R.id.detailBestTimeTitle, R.id.detailBestTime, destination.getBestTime());

        TextView sources = findViewById(R.id.detailSources);
        boolean anyInfo = !TextUtils.isEmpty(destination.getHistory())
                || !TextUtils.isEmpty(destination.getCulture())
                || !TextUtils.isEmpty(destination.getCuisine())
                || hasAttractions || geography.length() > 0
                || !TextUtils.isEmpty(destination.getBestTime());
        if (!anyInfo) {
            sources.setText(R.string.destination_info_unavailable);
            sources.setVisibility(View.VISIBLE);
        } else if (destination.getInfoSources() != null && !destination.getInfoSources().isEmpty()) {
            sources.setText(getString(R.string.destination_sources) + ": "
                    + TextUtils.join(" · ", destination.getInfoSources()));
            sources.setVisibility(View.VISIBLE);
        } else {
            sources.setVisibility(View.GONE);
        }
    }

    private void appendLine(StringBuilder builder, String line) {
        if (line == null || line.trim().isEmpty()
                || line.endsWith(": ") || line.endsWith("null")) return;
        if (builder.length() > 0) builder.append('\n');
        builder.append(line);
    }

    private void bindSection(int titleId, int bodyId, String value) {
        View title = findViewById(titleId);
        TextView body = findViewById(bodyId);
        boolean available = value != null && !value.trim().isEmpty();
        title.setVisibility(available ? View.VISIBLE : View.GONE);
        body.setVisibility(available ? View.VISIBLE : View.GONE);
        if (available) body.setText(value.trim());
    }

    private void load() {
        stateView.setVisibility(View.VISIBLE);
        stateView.showLoading();
        scroll.setVisibility(View.GONE);

        repository.getDestination(destinationId, new CatalogResultCallback<DestinationResponse>() {
            @Override
            public void onSuccess(DestinationResponse destination, CatalogDataSource source) {
                CatalogSourceBadge.bind(findViewById(R.id.detailSource), source);
                destinationName = destination.getName();
                name.setText(UiUtils.safe(destination.getName(), getString(R.string.destination_unavailable)));
                String city = destination.getCity();
                String country = destination.getCountry();
                String district = destination.getDistrict();
                String division = destination.getDivision();
                destinationCity = city;
                StringBuilder locationText = new StringBuilder();
                if (city != null && !city.trim().isEmpty()) {
                    locationText.append(city.trim());
                }
                if (district != null && !district.trim().isEmpty()
                        && (city == null || !district.trim().equalsIgnoreCase(city.trim()))) {
                    if (locationText.length() > 0) {
                        locationText.append(", ");
                    }
                    locationText.append(district.trim());
                }
                if (division != null && !division.trim().isEmpty()) {
                    if (locationText.length() > 0) {
                        locationText.append(" · ");
                    }
                    locationText.append(division.trim()).append(" Division");
                }
                if (country != null && !country.trim().isEmpty()) {
                    if (locationText.length() > 0) {
                        locationText.append(", ");
                    }
                    locationText.append(country.trim());
                }
                location.setText(locationText.toString());
                description.setText(UiUtils.safe(destination.getDescription(), ""));
                bindTourismInfo(destination);
                Images.loadCatalog(image, destination.getImageUrl(), destination.getFirebaseStoragePath(),
                        destination.getFirebaseImageUrl(), destination.getCatalogDataSource());
                staysTitle.setText(getString(R.string.destination_stays,
                        UiUtils.safe(destination.getName(), "")));
                stateView.showContent();
                scroll.setVisibility(View.VISIBLE);
            }

            @Override
            public void onFailure(ApiFailure failure) {
                stateView.showError(getString(R.string.destination_unavailable),
                        failure.message, v -> load());
            }
        });
    }

    /**
     * Opens the device maps application with a text query built only from the
     * catalogue name, city and country. No coordinates are invented; the maps
     * provider resolves the place itself and shows a disambiguation list when
     * needed.
     */
    private void openMaps() {
        String label = UiUtils.safe(name.getText() == null ? null : name.getText().toString(),
                UiUtils.safe(destinationName, "Bangladesh"));
        StringBuilder query = new StringBuilder(label);
        if (destinationCity != null && !destinationCity.trim().isEmpty()
                && !destinationCity.equalsIgnoreCase(label)) {
            query.append(", ").append(destinationCity.trim());
        }
        query.append(", Bangladesh");
        String encoded = Uri.encode(query.toString());

        Intent geo = new Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=" + encoded));
        try {
            startActivity(geo);
            return;
        } catch (ActivityNotFoundException ignored) {
            // Fall through to the browser-based maps search.
        }
        Intent web = new Intent(Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/maps/search/?api=1&query=" + encoded));
        try {
            startActivity(web);
        } catch (ActivityNotFoundException missing) {
            Toast.makeText(this, R.string.destination_maps_unavailable, Toast.LENGTH_SHORT).show();
        }
    }
}
