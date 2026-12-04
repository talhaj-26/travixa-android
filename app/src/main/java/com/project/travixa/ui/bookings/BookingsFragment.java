package com.project.travixa.ui.bookings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.chip.ChipGroup;
import com.project.travixa.MainActivity;
import com.project.travixa.R;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.ResultCallback;
import com.project.travixa.network.TravixaRepository;
import com.project.travixa.network.model.BookingResponse;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.adapter.BookingAdapter;
import com.project.travixa.ui.auth.LoginActivity;
import com.project.travixa.ui.auth.RegisterActivity;
import com.project.travixa.ui.booking.BookingDetailsActivity;
import com.project.travixa.ui.common.StateView;
import com.project.travixa.util.UiUtils;

import java.util.ArrayList;
import java.util.List;

/** Every booking belonging to the signed-in customer. */
public class BookingsFragment extends Fragment implements SessionManager.SessionListener {

    private static final int FILTER_ALL = 0;
    private static final int FILTER_UPCOMING = 1;
    private static final int FILTER_HISTORY = 2;

    private SessionManager session;
    private TravixaRepository repository;
    private BookingAdapter adapter;
    private final List<BookingResponse> allBookings = new ArrayList<>();
    private int filter = FILTER_ALL;

    private RecyclerView list;
    private StateView stateView;
    private View gate;
    private boolean loading;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_bookings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = SessionManager.get(requireContext());
        repository = TravixaRepository.get(requireContext());

        list = view.findViewById(R.id.bookingsList);
        stateView = view.findViewById(R.id.bookingsState);
        gate = view.findViewById(R.id.guestGate);

        adapter = new BookingAdapter(booking -> startActivity(
                BookingDetailsActivity.intent(requireContext(), booking.getId())));
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);

        view.findViewById(R.id.gateSignIn).setOnClickListener(v ->
                startActivity(LoginActivity.intent(requireContext())));
        view.findViewById(R.id.gateRegister).setOnClickListener(v ->
                startActivity(RegisterActivity.intent(requireContext())));

        ChipGroup filters = view.findViewById(R.id.bookingsFilters);
        filters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            int checked = checkedIds.isEmpty() ? R.id.bookingsFilterAll : checkedIds.get(0);
            filter = checked == R.id.bookingsFilterUpcoming ? FILTER_UPCOMING
                    : checked == R.id.bookingsFilterHistory ? FILTER_HISTORY : FILTER_ALL;
            if (!allBookings.isEmpty() || !loading) {
                renderFiltered();
            }
        });

        session.addListener(this);
    }

    @Override
    public void onDestroyView() {
        if (session != null) {
            session.removeListener(this);
        }
        super.onDestroyView();
    }

    @Override
    public void onSessionChanged(SessionManager.State state, UserResponse user) {
        if (list == null) {
            return;
        }
        if (state == SessionManager.State.CHECKING) {
            gate.setVisibility(View.GONE);
            list.setVisibility(View.GONE);
            stateView.setVisibility(View.VISIBLE);
            stateView.showLoading();
            return;
        }
        if (state == SessionManager.State.AUTHENTICATED) {
            gate.setVisibility(View.GONE);
            loadBookings();
            return;
        }
        gate.setVisibility(View.VISIBLE);
        list.setVisibility(View.GONE);
        stateView.setVisibility(View.GONE);
        allBookings.clear();
        adapter.submitList(new ArrayList<>());
    }

    @Override
    public void onResume() {
        super.onResume();
        // Cancelling or paying happens on another screen; reload so the list
        // never shows a stale status after returning.
        if (session != null && session.isAuthenticated() && list != null) {
            loadBookings();
        }
    }

    private void loadBookings() {
        if (loading) {
            return;
        }
        loading = true;
        stateView.setVisibility(View.VISIBLE);
        stateView.showLoading();
        list.setVisibility(View.GONE);

        repository.getMyBookings(new ResultCallback<List<BookingResponse>>() {
            @Override
            public void onSuccess(List<BookingResponse> data) {
                loading = false;
                if (!isAdded()) {
                    return;
                }
                allBookings.clear();
                if (data != null) {
                    allBookings.addAll(data);
                }
                renderFiltered();
            }

            @Override
            public void onFailure(ApiFailure failure) {
                loading = false;
                if (!isAdded()) {
                    return;
                }
                if (failure.isUnauthorized()) {
                    session.handleUnauthorized();
                    return;
                }
                stateView.showError(failure.message, v -> loadBookings());
            }
        });
    }

    private void renderFiltered() {
        if (list == null) {
            return;
        }
        String today = UiUtils.isoDateOf(UiUtils.today());
        List<BookingResponse> filtered = new ArrayList<>();
        for (BookingResponse booking : allBookings) {
            boolean past = booking.isCancelled()
                    || (booking.getCheckOutDate() != null
                            && booking.getCheckOutDate().compareTo(today) < 0);
            if (filter == FILTER_ALL
                    || (filter == FILTER_HISTORY && past)
                    || (filter == FILTER_UPCOMING && !past)) {
                filtered.add(booking);
            }
        }
        adapter.submitList(filtered);
        if (!filtered.isEmpty()) {
            stateView.showContent();
            list.setVisibility(View.VISIBLE);
            return;
        }
        list.setVisibility(View.GONE);
        if (filter == FILTER_UPCOMING) {
            stateView.showEmpty(R.drawable.ic_trips,
                    getString(R.string.bookings_filter_empty_upcoming_title),
                    getString(R.string.bookings_filter_empty_upcoming_body), null, null);
        } else if (filter == FILTER_HISTORY) {
            stateView.showEmpty(R.drawable.ic_bookings,
                    getString(R.string.bookings_filter_empty_history_title),
                    getString(R.string.bookings_filter_empty_history_body), null, null);
        } else {
            stateView.showEmpty(R.drawable.ic_bookings,
                    getString(R.string.bookings_empty_title),
                    getString(R.string.bookings_empty_body),
                    getString(R.string.bookings_explore_cta),
                    v -> openExplore());
        }
    }

    private void openExplore() {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).selectTab(R.id.nav_explore);
        }
    }
}
