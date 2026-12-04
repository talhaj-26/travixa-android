package com.project.travixa.ui.home;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.graphics.drawable.GradientDrawable;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.PagerSnapHelper;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.ChipGroup;
import com.project.travixa.MainActivity;
import com.project.travixa.R;
import com.project.travixa.data.catalog.CatalogDataSource;
import com.project.travixa.data.catalog.CatalogRepository;
import com.project.travixa.data.catalog.CatalogResultCallback;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.model.AccommodationResponse;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.accommodation.AccommodationDetailsActivity;
import com.project.travixa.ui.adapter.AccommodationAdapter;
import com.project.travixa.ui.adapter.DestinationAdapter;
import com.project.travixa.ui.adapter.DestinationHeroAdapter;
import com.project.travixa.ui.auth.LoginActivity;
import com.project.travixa.ui.auth.RegisterActivity;
import com.project.travixa.ui.common.StateView;
import com.project.travixa.ui.common.CatalogSourceBadge;
import com.project.travixa.ui.destination.DestinationDetailsActivity;
import com.project.travixa.util.UiUtils;
import com.project.travixa.util.LocalProfile;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import androidx.core.content.ContextCompat;

/** Premium discovery home screen with hero, search, destinations and stays. */
public class HomeFragment extends Fragment implements SessionManager.SessionListener {

    private SessionManager session;
    private CatalogRepository repository;

    private DestinationAdapter destinationAdapter;
    private DestinationHeroAdapter heroAdapter;
    private AccommodationAdapter stayAdapter;
    private AccommodationAdapter resortAdapter;

    private final List<DestinationResponse> destinations = new ArrayList<>();

    private RecyclerView heroPager;
    private LinearLayout heroDots;
    private PagerSnapHelper heroSnapHelper;
    private final Handler carouselHandler = new Handler(Looper.getMainLooper());
    private final Runnable carouselAdvance = new Runnable() {
        @Override public void run() {
            if (heroPager == null || heroAdapter == null || heroAdapter.getItemCount() < 2
                    || !isResumed() || isHidden()) return;
            View snapped = heroSnapHelper == null ? null : heroSnapHelper.findSnapView(heroPager.getLayoutManager());
            int current = snapped == null ? 0 : heroPager.getChildAdapterPosition(snapped);
            heroPager.smoothScrollToPosition((Math.max(0, current) + 1) % heroAdapter.getItemCount());
            carouselHandler.postDelayed(this, 6000L);
        }
    };
    private EditText search;
    private StateView stateView;
    private View content;
    private RecyclerView destinationList;
    private RecyclerView stayList;
    private RecyclerView resortList;
    private TextView searchEmpty;
    private View guestCta;
    private TextView guestNote;
    private TextView destinationSource;
    private TextView accommodationSource;
    private MaterialButton authButton;
    private String selectedDestinationType = "";

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_home, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = SessionManager.get(requireContext());
        repository = CatalogRepository.get(requireContext());

        heroPager = view.findViewById(R.id.homeHeroPager);
        heroDots = view.findViewById(R.id.homeHeroDots);
        search = view.findViewById(R.id.homeSearch);
        stateView = view.findViewById(R.id.homeState);
        content = view.findViewById(R.id.homeContent);
        destinationList = view.findViewById(R.id.homeDestinations);
        stayList = view.findViewById(R.id.homeStays);
        resortList = view.findViewById(R.id.homeResorts);
        searchEmpty = view.findViewById(R.id.homeSearchEmpty);
        guestCta = view.findViewById(R.id.homeCta);
        guestNote = view.findViewById(R.id.homeGuestNote);
        authButton = view.findViewById(R.id.homeAuthButton);
        destinationSource = view.findViewById(R.id.homeDestinationSource);
        accommodationSource = view.findViewById(R.id.homeAccommodationSource);

        ChipGroup destinationTypes = view.findViewById(R.id.homeDestinationTypes);
        destinationTypes.setOnCheckedStateChangeListener((group, checkedIds) -> {
            selectedDestinationType = checkedIds.isEmpty() ? "" : destinationTypeForChip(checkedIds.get(0));
            applyFilter(search.getText() == null ? "" : search.getText().toString());
        });

        destinationAdapter = new DestinationAdapter(R.layout.item_destination,
                destination -> startActivity(DestinationDetailsActivity.intent(
                        requireContext(), destination.getId(), destination.getName())));
        destinationList.setLayoutManager(
                new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        destinationList.setAdapter(destinationAdapter);

        heroAdapter = new DestinationHeroAdapter(destination -> startActivity(
                DestinationDetailsActivity.intent(requireContext(), destination.getId(), destination.getName())));
        heroPager.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        heroPager.setNestedScrollingEnabled(false);
        heroPager.setAdapter(heroAdapter);
        heroSnapHelper = new PagerSnapHelper();
        heroSnapHelper.attachToRecyclerView(heroPager);
        heroPager.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_IDLE) updateHeroDots();
            }
        });

        stayAdapter = new AccommodationAdapter(R.layout.item_accommodation_wide,
                accommodation -> startActivity(AccommodationDetailsActivity.intent(
                        requireContext(), accommodation.getId())));
        stayList.setLayoutManager(
                new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        stayList.setAdapter(stayAdapter);

        resortAdapter = new AccommodationAdapter(R.layout.item_accommodation_wide,
                accommodation -> startActivity(AccommodationDetailsActivity.intent(
                        requireContext(), accommodation.getId())));
        resortList.setLayoutManager(new LinearLayoutManager(requireContext(), RecyclerView.HORIZONTAL, false));
        resortList.setAdapter(resortAdapter);

        authButton.setOnClickListener(v -> {
            if (session.isAuthenticated()) {
                if (requireActivity() instanceof MainActivity) {
                    ((MainActivity) requireActivity()).selectTab(R.id.nav_profile);
                }
            } else {
                startActivity(LoginActivity.intent(requireContext()));
            }
        });
        view.findViewById(R.id.homeCtaButton).setOnClickListener(v ->
                startActivity(RegisterActivity.intent(requireContext())));
        view.findViewById(R.id.homeSeeAll).setOnClickListener(v ->
                openExplore());
        view.findViewById(R.id.homeStaysSeeAll).setOnClickListener(v ->
                openExplore());
        view.findViewById(R.id.homeResortsSeeAll).setOnClickListener(v -> openExplore());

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
        search.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                UiUtils.hideKeyboard(search);
                return true;
            }
            return false;
        });

        session.addListener(this);
        loadDestinations();
        loadStays();
    }

    @Override
    public void onDestroyView() {
        stopCarousel();
        if (session != null) {
            session.removeListener(this);
        }
        super.onDestroyView();
    }

    @Override public void onResume() {
        super.onResume();
        startCarousel();
    }

    @Override public void onPause() {
        stopCarousel();
        super.onPause();
    }

    @Override public void onHiddenChanged(boolean hidden) {
        super.onHiddenChanged(hidden);
        if (hidden) stopCarousel(); else startCarousel();
    }

    @Override
    public void onSessionChanged(SessionManager.State state, UserResponse user) {
        if (authButton == null) {
            return;
        }
        boolean authenticated = state == SessionManager.State.AUTHENTICATED;
        if (authenticated && user != null) {
            String name = LocalProfile.displayName(requireContext(), user);
            String first = name == null ? "" : name.trim().split("\\s+")[0];
            authButton.setText(first.isEmpty() ? getString(R.string.nav_profile) : first);
        } else {
            authButton.setText(R.string.sign_in);
        }
        guestCta.setVisibility(authenticated ? View.GONE : View.VISIBLE);
        guestNote.setVisibility(authenticated ? View.GONE : View.VISIBLE);
    }

    // ------------------------------------------------------------------
    // Loading
    // ------------------------------------------------------------------

    private void loadDestinations() {
        stateView.setVisibility(View.VISIBLE);
        stateView.showLoading();
        content.setVisibility(View.GONE);

        repository.getDestinations(new CatalogResultCallback<List<DestinationResponse>>() {
            @Override
            public void onSuccess(List<DestinationResponse> data, CatalogDataSource source) {
                if (!isAdded()) {
                    return;
                }
                CatalogSourceBadge.bind(destinationSource, source);
                destinations.clear();
                if (data != null) {
                    destinations.addAll(data);
                }
                if (destinations.isEmpty()) {
                    stateView.showEmpty(R.drawable.ic_explore,
                            getString(R.string.explore_empty_title),
                            getString(R.string.explore_empty_body),
                            getString(R.string.retry),
                            v -> loadDestinations());
                    return;
                }
                heroAdapter.submitList(destinations);
                updateHeroDots();
                startCarousel();
                stateView.showContent();
                content.setVisibility(View.VISIBLE);
                applyFilter(search.getText() == null ? "" : search.getText().toString());
            }

            @Override
            public void onFailure(ApiFailure failure) {
                if (!isAdded()) {
                    return;
                }
                stateView.showError(failure.message, v -> loadDestinations());
            }
        });
    }

    private void loadStays() {
        repository.getAccommodations(new CatalogResultCallback<List<AccommodationResponse>>() {
            @Override
            public void onSuccess(List<AccommodationResponse> data, CatalogDataSource source) {
                if (!isAdded()) {
                    return;
                }
                CatalogSourceBadge.bind(accommodationSource, source);
                List<AccommodationResponse> activeStays = new ArrayList<>();
                List<AccommodationResponse> resorts = new ArrayList<>();
                if (data != null) {
                    for (AccommodationResponse accommodation : data) {
                        if (accommodation.isActive()) {
                            activeStays.add(accommodation);
                            if ("RESORT".equalsIgnoreCase(accommodation.getType())) resorts.add(accommodation);
                        }
                    }
                }
                stayAdapter.submitList(activeStays);
                resortAdapter.submitList(resorts);
                boolean hasStays = !activeStays.isEmpty();
                stayList.setVisibility(hasStays ? View.VISIBLE : View.GONE);
                resortList.setVisibility(resorts.isEmpty() ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onFailure(ApiFailure failure) {
                if (!isAdded()) {
                    return;
                }
                // Discovery of destinations still works; simply hide the
                // optional stays preview rather than failing the whole screen.
                stayList.setVisibility(View.GONE);
                resortList.setVisibility(View.GONE);
            }
        });
    }

    private void applyFilter(String rawQuery) {
        String query = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        List<DestinationResponse> filtered = new ArrayList<>();
        for (DestinationResponse destination : destinations) {
            if ((query.isEmpty() || matches(destination, query))
                    && (selectedDestinationType.isEmpty() || matchesType(destination, selectedDestinationType))) {
                filtered.add(destination);
            }
        }
        destinationAdapter.submitList(filtered);
        boolean noMatches = filtered.isEmpty() && !destinations.isEmpty();
        searchEmpty.setVisibility(noMatches ? View.VISIBLE : View.GONE);
        destinationList.setVisibility(noMatches ? View.GONE : View.VISIBLE);
    }

    private void startCarousel() {
        stopCarousel();
        if (heroPager != null && heroAdapter != null && heroAdapter.getItemCount() > 1
                && isResumed() && !isHidden()) {
            carouselHandler.postDelayed(carouselAdvance, 6000L);
        }
    }

    private void stopCarousel() {
        carouselHandler.removeCallbacks(carouselAdvance);
    }

    private void updateHeroDots() {
        if (heroDots == null || heroAdapter == null || !isAdded()) return;
        heroDots.removeAllViews();
        int count = heroAdapter.getItemCount();
        if (count < 2) return;
        View snapped = heroSnapHelper == null ? null : heroSnapHelper.findSnapView(heroPager.getLayoutManager());
        int selected = snapped == null ? 0 : heroPager.getChildAdapterPosition(snapped);
        for (int i = 0; i < count; i++) {
            final int position = i;
            View dot = new View(requireContext());
            GradientDrawable shape = new GradientDrawable();
            shape.setShape(GradientDrawable.RECTANGLE);
            shape.setCornerRadius(dp(8));
            shape.setColor(ContextCompat.getColor(requireContext(),
                    i == selected ? R.color.gold_500 : R.color.white_80));
            dot.setBackground(shape);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(i == selected ? 17 : 6), dp(6));
            params.setMargins(dp(3), 0, dp(3), 0);
            dot.setLayoutParams(params);
            dot.setContentDescription(getString(R.string.home_hero_page, i + 1, count));
            dot.setOnClickListener(v -> heroPager.smoothScrollToPosition(position));
            heroDots.addView(dot);
        }
    }

    private int dp(int value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private static boolean matches(DestinationResponse destination, String query) {
        return contains(destination.getName(), query)
                || contains(destination.getCity(), query)
                || contains(destination.getCountry(), query)
                || contains(destination.getDescription(), query);
    }

    private String destinationTypeForChip(int chipId) {
        if (chipId == R.id.typeCoast) return "coast";
        if (chipId == R.id.typeHills) return "hills";
        if (chipId == R.id.typeNature) return "nature";
        if (chipId == R.id.typeHeritage) return "heritage";
        return "";
    }

    private static boolean matchesType(DestinationResponse destination, String type) {
        String text = (safe(destination.getName()) + " " + safe(destination.getCity()) + " "
                + safe(destination.getDescription())).toLowerCase(Locale.ROOT);
        switch (type) {
            case "coast": return containsAny(text, "coast", "beach", "island", "bay");
            case "hills": return containsAny(text, "hill", "mountain", "valley");
            case "nature": return containsAny(text, "forest", "swamp", "wetland", "haor", "river", "tea-growing");
            case "heritage": return containsAny(text, "historic", "archaeological", "vihara", "heritage");
            default: return true;
        }
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String keyword : keywords) if (text.contains(keyword)) return true;
        return false;
    }

    private static String safe(String value) { return value == null ? "" : value; }

    private static boolean contains(String value, String query) {
        return value != null && value.toLowerCase(Locale.ROOT).contains(query);
    }

    private void openExplore() {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).selectTab(R.id.nav_explore);
        }
    }
}
