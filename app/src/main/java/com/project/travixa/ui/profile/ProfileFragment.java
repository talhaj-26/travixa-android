package com.project.travixa.ui.profile;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.bumptech.glide.Glide;
import com.project.travixa.MainActivity;
import com.project.travixa.R;
import com.project.travixa.data.cloud.CloudProfileRepository;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.auth.LoginActivity;
import com.project.travixa.ui.auth.RegisterActivity;
import com.project.travixa.ui.settings.SettingsActivity;
import com.project.travixa.util.LocalProfile;
import com.project.travixa.util.UiUtils;

/** Guest prompt or signed-in customer profile with local-safe logout. */
public class ProfileFragment extends Fragment implements SessionManager.SessionListener {

    private SessionManager session;

    private View checkingGroup;
    private View guestGroup;
    private View authGroup;
    private TextView sessionNote;
    private TextView initials;
    private TextView name;
    private TextView email;
    private TextView memberSince;
    private ImageView photo;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_profile, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        session = SessionManager.get(requireContext());

        checkingGroup = view.findViewById(R.id.profileChecking);
        guestGroup = view.findViewById(R.id.profileGuest);
        authGroup = view.findViewById(R.id.profileAuth);
        sessionNote = view.findViewById(R.id.profileSessionNote);
        initials = view.findViewById(R.id.profileInitials);
        name = view.findViewById(R.id.profileName);
        email = view.findViewById(R.id.profileEmail);
        memberSince = view.findViewById(R.id.profileMemberSince);
        photo = view.findViewById(R.id.profilePhoto);

        view.findViewById(R.id.profileSignIn).setOnClickListener(v ->
                startActivity(LoginActivity.intent(requireContext())));
        view.findViewById(R.id.profileRegister).setOnClickListener(v ->
                startActivity(RegisterActivity.intent(requireContext())));
        view.findViewById(R.id.profileBookingsRow).setOnClickListener(v -> {
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).selectTab(R.id.nav_bookings);
            }
        });
        view.findViewById(R.id.profileSignOut).setOnClickListener(v -> confirmSignOut());
        view.findViewById(R.id.profileSettings).setOnClickListener(v ->
                startActivity(SettingsActivity.intent(requireContext())));
        sessionNote.setOnClickListener(v -> {
            if (session.isGuest()) {
                session.refresh();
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

    @Override public void onResume() {
        super.onResume();
        if (session != null) onSessionChanged(session.getState(), session.getUser());
        refreshCloudPhoto();
    }

    private void refreshCloudPhoto() {
        if (session == null || !session.isAuthenticated()) return;
        CloudProfileRepository.load(requireContext(), (displayName, localUri, cloudReference, fromCloud) -> {
            if (!isAdded() || photo == null) return;
            if (localUri != null) {
                photo.setVisibility(View.VISIBLE);
                initials.setVisibility(View.GONE);
                Glide.with(this).load(localUri).circleCrop()
                        .placeholder(R.drawable.bg_image_placeholder).into(photo);
            }
        });
    }

    @Override
    public void onSessionChanged(SessionManager.State state, UserResponse user) {
        if (guestGroup == null) {
            return;
        }
        if (state == SessionManager.State.CHECKING) {
            checkingGroup.setVisibility(View.VISIBLE);
            guestGroup.setVisibility(View.GONE);
            authGroup.setVisibility(View.GONE);
            return;
        }
        checkingGroup.setVisibility(View.GONE);

        if (state == SessionManager.State.AUTHENTICATED && user != null) {
            guestGroup.setVisibility(View.GONE);
            authGroup.setVisibility(View.VISIBLE);
            String displayName = LocalProfile.displayName(requireContext(), user);
            initials.setText(UiUtils.initials(displayName));
            name.setText(UiUtils.safe(displayName, "â€”"));
            email.setText(UiUtils.safe(user.getEmail(), "â€”"));
            android.net.Uri photoUri = CloudProfileRepository.localPhoto(requireContext());
            if (photoUri != null) {
                photo.setVisibility(View.VISIBLE);
                initials.setVisibility(View.GONE);
                Glide.with(this).load(photoUri).circleCrop().placeholder(R.drawable.bg_image_placeholder).into(photo);
            } else {
                photo.setVisibility(View.GONE);
                initials.setVisibility(View.VISIBLE);
                photo.setImageDrawable(null);
            }
            if (user.getCreatedAt() != null) {
                memberSince.setVisibility(View.VISIBLE);
                memberSince.setText(getString(R.string.profile_member_since_value,
                        UiUtils.date(user.getCreatedAt())));
            } else {
                memberSince.setVisibility(View.GONE);
            }
        } else {
            authGroup.setVisibility(View.GONE);
            guestGroup.setVisibility(View.VISIBLE);
            boolean hasError = session.getLastError() != null && !session.getLastError().isEmpty();
            sessionNote.setVisibility(hasError ? View.VISIBLE : View.GONE);
            sessionNote.setText(session.getLastError() == null
                    ? getString(R.string.session_unverified_note)
                    : session.getLastError() + " Tap to retry.");
        }
    }

    private void confirmSignOut() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.profile_sign_out_confirm)
                .setMessage(R.string.profile_sign_out_confirm_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.action_sign_out, (dialog, which) -> signOut())
                .show();
    }

    private void signOut() {
        session.logout(serverRevoked -> {
            if (!isAdded()) {
                return;
            }
            UiUtils.toast(requireView(), getString(serverRevoked
                    ? R.string.profile_sign_out_done
                    : R.string.profile_sign_out_offline));
            if (requireActivity() instanceof MainActivity) {
                ((MainActivity) requireActivity()).selectTab(R.id.nav_home);
            }
        });
    }
}

