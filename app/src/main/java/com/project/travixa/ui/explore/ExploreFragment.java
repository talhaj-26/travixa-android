package com.project.travixa.ui.explore;

import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.project.travixa.R;
import com.project.travixa.data.catalog.CatalogDataSource;
import com.project.travixa.data.catalog.CatalogRepository;
import com.project.travixa.data.catalog.CatalogResultCallback;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.ui.adapter.DestinationAdapter;
import com.project.travixa.ui.common.GridSpacingItemDecoration;
import com.project.travixa.ui.common.StateView;
import com.project.travixa.ui.common.CatalogSourceBadge;
import com.project.travixa.ui.destination.DestinationDetailsActivity;
import com.project.travixa.util.UiUtils;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Searchable grid of every destination returned by the backend. */
public class ExploreFragment extends Fragment {

    private static final int SPAN_COUNT = 2;

    private CatalogRepository repository;
    private DestinationAdapter adapter;
    private final List<DestinationResponse> destinations = new ArrayList<>();

    private EditText search;
    private TextView results;
    private TextView sourceBadge;
    private RecyclerView list;
    private StateView stateView;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_explore, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        repository = CatalogRepository.get(requireContext());

        search = view.findViewById(R.id.exploreSearch);
        results = view.findViewById(R.id.exploreResults);
        sourceBadge = view.findViewById(R.id.exploreSource);
        list = view.findViewById(R.id.exploreList);
        stateView = view.findViewById(R.id.exploreState);

        adapter = new DestinationAdapter(R.layout.item_destination_grid,
                destination -> startActivity(DestinationDetailsActivity.intent(
                        requireContext(), destination.getId(), destination.getName())));

        GridLayoutManager layoutManager = new GridLayoutManager(requireContext(), SPAN_COUNT);
        list.setLayoutManager(layoutManager);
        int spacing = Math.round(12 * getResources().getDisplayMetrics().density);
        list.addItemDecoration(new GridSpacingItemDecoration(SPAN_COUNT, spacing, true));
        list.setAdapter(adapter);

        search.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                applyFilter(s == null ? "" : s.toString());
            }
        });

        load();
    }

    private void load() {
        stateView.setVisibility(View.VISIBLE);
        stateView.showLoading();
        list.setVisibility(View.GONE);

        repository.getDestinations(new CatalogResultCallback<List<DestinationResponse>>() {
            @Override
            public void onSuccess(List<DestinationResponse> data, CatalogDataSource source) {
                if (!isAdded()) {
                    return;
                }
                CatalogSourceBadge.bind(sourceBadge, source);
                destinations.clear();
                if (data != null) {
                    destinations.addAll(data);
                }
                if (destinations.isEmpty()) {
                    results.setText("");
                    stateView.showEmpty(R.drawable.ic_explore,
                            getString(R.string.explore_empty_title),
                            getString(R.string.explore_empty_body),
                            getString(R.string.retry),
                            v -> load());
                    return;
                }
                applyFilter(search.getText() == null ? "" : search.getText().toString());
            }

            @Override
            public void onFailure(ApiFailure failure) {
                if (!isAdded()) {
                    return;
                }
                stateView.showError(failure.message, v -> load());
            }
        });
    }

    private void applyFilter(String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        List<DestinationResponse> filtered = new ArrayList<>();
        for (DestinationResponse destination : destinations) {
            if (query.isEmpty() || matches(destination, query)) {
                filtered.add(destination);
            }
        }
        adapter.submitList(filtered);
        results.setText(getString(R.string.explore_results, filtered.size()));

        if (filtered.isEmpty() && !destinations.isEmpty()) {
            list.setVisibility(View.GONE);
            stateView.setVisibility(View.VISIBLE);
            stateView.showEmpty(R.drawable.ic_search,
                    getString(R.string.search_no_results_title),
                    getString(R.string.search_no_results_body),
                    getString(R.string.explore_clear_search),
                    v -> search.setText(""));
        } else {
            stateView.showContent();
            list.setVisibility(View.VISIBLE);
        }
    }

    private static boolean matches(DestinationResponse destination, String query) {
        return contains(destination.getName(), query)
                || contains(destination.getCity(), query)
                || contains(destination.getCountry(), query);
    }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }
}
