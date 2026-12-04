package com.project.travixa.ui.trips;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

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

import java.util.ArrayList;
import java.util.List;

/** Confirmed stays for the signed-in customer. */
public class TripsFragment extends Fragment implements SessionManager.SessionListener {

    private SessionManager session;
    private TravixaRepository repository;
    private BookingAdapter adapter;

    private RecyclerView list;
    private StateView stateView;
    private View gate;
    private boolean loading;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_trips, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = SessionManager.get(requireContext());
        repository = TravixaRepository.get(requireContext());

        list = view.findViewById(R.id.tripsList);
        stateView = view.findViewById(R.id.tripsState);
        gate = view.findViewById(R.id.guestGate);

        adapter = new BookingAdapter(booking -> startActivity(
                BookingDetailsActivity.intent(requireContext(), booking.getId())));
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        list.setAdapter(adapter);

        view.findViewById(R.id.gateSignIn).setOnClickListener(v ->
                startActivity(LoginActivity.intent(requireContext())));
        view.findViewById(R.id.gateRegister).setOnClickListener(v ->
                startActivity(RegisterActivity.intent(requireContext())));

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
    public void onResume() {
        super.onResume();
        // Statuses change on the details screen; refresh so a cancelled booking
        // disappears from My Trips immediately.
        if (session != null && session.isAuthenticated() && list != null) {
            loadTrips();
        }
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
            loadTrips();
            return;
        }
        gate.setVisibility(View.VISIBLE);
        list.setVisibility(View.GONE);
        stateView.setVisibility(View.GONE);
        adapter.submitList(new ArrayList<>());
    }

    private void loadTrips() {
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
                List<BookingResponse> confirmed = new ArrayList<>();
                if (data != null) {
                    for (BookingResponse booking : data) {
                        if (booking.isConfirmed()) {
                            confirmed.add(booking);
                        }
                    }
                }
                adapter.submitList(confirmed);
                if (confirmed.isEmpty()) {
                    stateView.showEmpty(R.drawable.ic_trips,
                            getString(R.string.trips_empty_title),
                            getString(R.string.trips_empty_body),
                            getString(R.string.bookings_explore_cta),
                            v -> openExplore());
                } else {
                    stateView.showContent();
                    list.setVisibility(View.VISIBLE);
                }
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
                stateView.showError(failure.message, v -> loadTrips());
            }
        });
    }

    private void openExplore() {
        if (requireActivity() instanceof MainActivity) {
            ((MainActivity) requireActivity()).selectTab(R.id.nav_explore);
        }
    }
}
