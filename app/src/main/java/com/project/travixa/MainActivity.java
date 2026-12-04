package com.project.travixa;

import android.content.Intent;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.activity.EdgeToEdge;
import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentTransaction;

import com.bumptech.glide.Glide;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationView;
import com.project.travixa.data.cloud.CloudProfileRepository;
import com.project.travixa.data.cloud.SupportChatRepository;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.auth.LoginActivity;
import com.project.travixa.ui.bookings.BookingsFragment;
import com.project.travixa.ui.explore.ExploreFragment;
import com.project.travixa.ui.home.HomeFragment;
import com.project.travixa.ui.profile.ProfileFragment;
import com.project.travixa.ui.settings.SettingsActivity;
import com.project.travixa.ui.support.SupportChatActivity;
import com.project.travixa.ui.support.SupportInboxActivity;
import com.project.travixa.ui.tools.TravelToolsActivity;
import com.project.travixa.ui.trips.TripsFragment;
import com.project.travixa.util.LocalProfile;
import com.project.travixa.util.ThemeSettings;

import java.util.List;

/** Single-activity host for discovery tabs and the authenticated customer drawer. */
public class MainActivity extends AppCompatActivity implements SessionManager.SessionListener {

    public static final String EXTRA_TAB = "com.project.travixa.extra.TAB";
    private static final String TAG_HOME = "tab_home";
    private static final String TAG_EXPLORE = "tab_explore";
    private static final String TAG_TRIPS = "tab_trips";
    private static final String TAG_BOOKINGS = "tab_bookings";
    private static final String TAG_PROFILE = "tab_profile";
    private static final String STATE_SELECTED = "state_selected_tab";

    /** Returns to the existing main task and selects a tab without recreating it. */
    public static Intent intent(android.content.Context context, int tab) {
        Intent intent = new Intent(context, MainActivity.class);
        intent.putExtra(EXTRA_TAB, tab);
        intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        return intent;
    }

    private BottomNavigationView bottomNav;
    private DrawerLayout drawerLayout;
    private NavigationView navDrawer;
    private SessionManager session;
    private int selectedTab = R.id.nav_home;
    private SupportChatRepository.UnreadSubscription supportUnread;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        ThemeSettings.apply(this);
        super.onCreate(savedInstanceState);
        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);

        session = SessionManager.get(this);
        session.initialize();
        drawerLayout = findViewById(R.id.drawerLayout);
        navDrawer = findViewById(R.id.navDrawer);
        bottomNav = findViewById(R.id.bottomNav);

        MaterialToolbar toolbar = findViewById(R.id.mainToolbar);
        toolbar.setNavigationOnClickListener(v -> drawerLayout.openDrawer(GravityCompat.START));
        ViewBinder.bindGuestLogin(navDrawer, () -> startActivity(LoginActivity.intent(this)));
        navDrawer.setNavigationItemSelectedListener(item -> onDrawerItem(item.getItemId()));
        bottomNav.setOnItemSelectedListener(item -> {
            showTab(item.getItemId());
            return true;
        });

        if (savedInstanceState != null) {
            selectedTab = savedInstanceState.getInt(STATE_SELECTED, R.id.nav_home);
        } else {
            selectedTab = getIntent().getIntExtra(EXTRA_TAB, R.id.nav_home);
        }
        if (tabTag(selectedTab) == null) selectedTab = R.id.nav_home;
        showTab(selectedTab);
        bottomNav.getMenu().findItem(selectedTab).setChecked(true);

        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
                    drawerLayout.closeDrawer(GravityCompat.START);
                } else if (selectedTab != R.id.nav_home) {
                    selectTab(R.id.nav_home);
                } else {
                    setEnabled(false);
                    getOnBackPressedDispatcher().onBackPressed();
                }
            }
        });
    }

    @Override protected void onStart() {
        super.onStart();
        session.addListener(this);
    }

    @Override protected void onStop() {
        session.removeListener(this);
        super.onStop();
    }

    @Override public void onSessionChanged(SessionManager.State state, UserResponse user) {
        if (navDrawer == null) return;
        boolean signedIn = state == SessionManager.State.AUTHENTICATED && user != null;
        navDrawer.getMenu().findItem(R.id.drawer_logout).setVisible(signedIn);
        android.view.View header = navDrawer.getHeaderView(0);
        TextView name = header.findViewById(R.id.drawerUserName);
        TextView email = header.findViewById(R.id.drawerUserEmail);
        com.google.android.material.button.MaterialButton auth = header.findViewById(R.id.drawerAuthAction);
        ImageView avatar = header.findViewById(R.id.drawerAvatar);
        name.setText(signedIn ? LocalProfile.displayName(this, user) : getString(R.string.drawer_guest));
        email.setText(signedIn ? safe(user.getEmail()) : getString(R.string.drawer_guest_body));
        auth.setVisibility(signedIn ? android.view.View.GONE : android.view.View.VISIBLE);
        android.net.Uri localPhoto = signedIn ? CloudProfileRepository.localPhoto(this) : null;
        if (!signedIn) avatar.setImageResource(R.drawable.ic_profile);
        else if (localPhoto != null) Glide.with(this).load(localPhoto).circleCrop().into(avatar);
        else avatar.setImageResource(R.drawable.ic_profile);
        // Session validation is asynchronous on a cold start, so the Support
        // entry must be refreshed here too, not only from onResume().
        refreshSupportEntry();
    }

    @Override protected void onResume() {
        super.onResume();
        if (session != null && navDrawer != null) onSessionChanged(session.getState(), session.getUser());
        refreshDrawerPhoto();
        refreshSupportEntry();
    }

    @Override protected void onPause() {
        if (supportUnread != null) {
            supportUnread.remove();
            supportUnread = null;
        }
        super.onPause();
    }

    private void refreshSupportEntry() {
        if (navDrawer == null) return;
        if (supportUnread != null) {
            supportUnread.remove();
            supportUnread = null;
        }
        boolean signedIn = session != null && session.isAuthenticated();
        navDrawer.getMenu().findItem(R.id.drawer_support).setVisible(signedIn);
        navDrawer.getMenu().findItem(R.id.drawer_support_admin).setVisible(false);
        updateSupportBadge(0);
        if (!signedIn) return;

        supportUnread = SupportChatRepository.listenUnread(this, this::updateSupportBadge);
        UserResponse current = session.getUser();
        boolean springAdmin = current != null && current.getRole() != null
                && "ADMIN".equalsIgnoreCase(current.getRole());
        if (!springAdmin) {
            return;
        }
        SupportChatRepository.checkAdmin(admin -> {
            if (navDrawer == null) return;
            navDrawer.getMenu().findItem(R.id.drawer_support_admin).setVisible(admin);
        });
    }

    private void updateSupportBadge(int count) {
        if (navDrawer == null) return;
        android.view.MenuItem item = navDrawer.getMenu().findItem(R.id.drawer_support);
        if (item == null) return;
        item.setTitle(count > 0
                ? getString(R.string.drawer_support_unread, count)
                : getString(R.string.drawer_support));
    }

    private void refreshDrawerPhoto() {
        if (session == null || !session.isAuthenticated() || navDrawer == null) return;
        CloudProfileRepository.load(this, (displayName, uri, cloudReference, fromCloud) -> {
            if (uri == null || navDrawer == null) return;
            ImageView avatar = navDrawer.getHeaderView(0).findViewById(R.id.drawerAvatar);
            if (avatar != null) Glide.with(this).load(uri).circleCrop().into(avatar);
        });
    }

    @Override protected void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putInt(STATE_SELECTED, selectedTab);
        super.onSaveInstanceState(outState);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        if (intent != null) {
            int tab = intent.getIntExtra(EXTRA_TAB, R.id.nav_home);
            if (tabTag(tab) != null) selectTab(tab);
        }
    }

    public void selectTab(int menuId) {
        if (tabTag(menuId) == null || menuId == selectedTab) return;
        bottomNav.setSelectedItemId(menuId);
        updateToolbarTitle(menuId);
    }

    private boolean onDrawerItem(int id) {
        drawerLayout.closeDrawer(GravityCompat.START);
        if (id == R.id.drawer_home) selectTab(R.id.nav_home);
        else if (id == R.id.drawer_explore) selectTab(R.id.nav_explore);
        else if (id == R.id.drawer_trips) openProtectedTab(R.id.nav_trips);
        else if (id == R.id.drawer_bookings) openProtectedTab(R.id.nav_bookings);
        else if (id == R.id.drawer_support) {
            if (session.isAuthenticated()) startActivity(SupportChatActivity.customerIntent(this));
            else startActivity(LoginActivity.intent(this));
        }
        else if (id == R.id.drawer_support_admin) startActivity(
                new Intent(this, SupportInboxActivity.class));
        else if (id == R.id.drawer_profile) selectTab(R.id.nav_profile);
        else if (id == R.id.drawer_settings) startActivity(SettingsActivity.intent(this));
        else if (id == R.id.drawer_about) showAbout();
        else if (id == R.id.drawer_logout) confirmLogout();
        else if (id == R.id.drawer_planner) openTool(TravelToolsActivity.PAGE_PLANNER);
        else if (id == R.id.drawer_expenses) openTool(TravelToolsActivity.PAGE_EXPENSES);
        else if (id == R.id.drawer_gallery) openTool(TravelToolsActivity.PAGE_GALLERY);
        else if (id == R.id.drawer_shared) openTool(TravelToolsActivity.PAGE_SHARE);
        return true;
    }

    private void openProtectedTab(int tab) {
        if (session.isAuthenticated()) selectTab(tab);
        else startActivity(LoginActivity.intent(this));
    }

    private void openTool(int page) {
        if (session.isAuthenticated()) startActivity(TravelToolsActivity.intent(this, page));
        else startActivity(LoginActivity.intent(this));
    }

    private void showAbout() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.about_title)
                .setMessage(R.string.about_body)
                .setPositiveButton(R.string.close, null).show();
    }

    private void confirmLogout() {
        new MaterialAlertDialogBuilder(this).setTitle(R.string.profile_sign_out_confirm)
                .setMessage(R.string.profile_sign_out_confirm_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.action_sign_out, (dialog, which) -> session.logout(done -> {
                    selectTab(R.id.nav_home);
                })).show();
    }

    private void showTab(int menuId) {
        String tag = tabTag(menuId);
        if (tag == null) return;
        selectedTab = menuId;
        updateToolbarTitle(menuId);
        androidx.fragment.app.FragmentManager manager = getSupportFragmentManager();
        Fragment target = manager.findFragmentByTag(tag);
        FragmentTransaction transaction = manager.beginTransaction();
        if (target == null) {
            target = createFragment(menuId);
            transaction.add(R.id.fragmentContainer, target, tag);
        }
        List<Fragment> fragments = manager.getFragments();
        for (Fragment fragment : fragments) {
            if (fragment != target && !fragment.isHidden()) transaction.hide(fragment);
        }
        transaction.show(target).commitNowAllowingStateLoss();
    }

    private void updateToolbarTitle(int tab) {
        MaterialToolbar toolbar = findViewById(R.id.mainToolbar);
        if (toolbar == null) return;
        if (tab == R.id.nav_explore) toolbar.setTitle(R.string.nav_explore);
        else if (tab == R.id.nav_trips) toolbar.setTitle(R.string.nav_trips);
        else if (tab == R.id.nav_bookings) toolbar.setTitle(R.string.nav_bookings);
        else if (tab == R.id.nav_profile) toolbar.setTitle(R.string.nav_profile);
        else toolbar.setTitle(R.string.brand_wordmark);
    }

    private Fragment createFragment(int menuId) {
        if (menuId == R.id.nav_explore) return new ExploreFragment();
        if (menuId == R.id.nav_trips) return new TripsFragment();
        if (menuId == R.id.nav_bookings) return new BookingsFragment();
        if (menuId == R.id.nav_profile) return new ProfileFragment();
        return new HomeFragment();
    }

    private static String tabTag(int id) {
        if (id == R.id.nav_home) return TAG_HOME;
        if (id == R.id.nav_explore) return TAG_EXPLORE;
        if (id == R.id.nav_trips) return TAG_TRIPS;
        if (id == R.id.nav_bookings) return TAG_BOOKINGS;
        if (id == R.id.nav_profile) return TAG_PROFILE;
        return null;
    }

    private static String safe(String value) { return value == null ? "" : value; }

    /** Keeps the guest entry action in the drawer header focused on authentication. */
    private static final class ViewBinder {
        static void bindGuestLogin(NavigationView drawer, Runnable action) {
            drawer.getHeaderView(0).findViewById(R.id.drawerAuthAction).setOnClickListener(v -> action.run());
        }
    }
}

