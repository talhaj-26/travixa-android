package com.project.travixa.ui.tools;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.project.travixa.R;
import com.project.travixa.data.catalog.CatalogDataSource;
import com.project.travixa.data.catalog.CatalogRepository;
import com.project.travixa.data.catalog.CatalogResultCallback;
import com.project.travixa.local.TravelDataStore;
import com.project.travixa.network.ApiFailure;
import com.project.travixa.network.model.DestinationResponse;
import com.project.travixa.session.SessionManager;
import com.project.travixa.ui.auth.LoginActivity;
import com.project.travixa.util.ThemeSettings;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParsePosition;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Calendar;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Personal travel tools backed by small, device-local SharedPreferences data. */
public final class TravelToolsActivity extends AppCompatActivity {
    public static final String EXTRA_PAGE = "com.project.travixa.extra.TOOL_PAGE";
    public static final int PAGE_PLANNER = 0, PAGE_EXPENSES = 1, PAGE_GALLERY = 2, PAGE_SHARE = 3;
    private static final int REQUEST_GALLERY = 7403;
    private static final String[] CATEGORIES = {"Accommodation", "Food", "Transport", "Shopping", "Activities", "Other"};

    private SessionManager session;
    private ViewGroup pageHost;
    private int selectedPage;
    private Spinner sharePicker;
    private TextView shareSummary;
    private TextView shareEmpty;
    private View shareActions;
    private List<TravelDataStore.Trip> shareTrips = new ArrayList<>();

    public static Intent intent(Context context, int page) {
        return new Intent(context, TravelToolsActivity.class).putExtra(EXTRA_PAGE, page);
    }

    @Override protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeSettings.apply(this);
        super.onCreate(savedInstanceState);
        session = SessionManager.get(this);
        if (!session.isAuthenticated()) {
            startActivity(LoginActivity.intent(this));
            finish();
            return;
        }
        setContentView(R.layout.activity_travel_tools);
        pageHost = findViewById(R.id.toolsPage);
        MaterialToolbar toolbar = findViewById(R.id.toolsToolbar);
        toolbar.setNavigationOnClickListener(v -> finish());
        findViewById(R.id.toolsTabPlanner).setOnClickListener(v -> showPage(PAGE_PLANNER));
        findViewById(R.id.toolsTabExpenses).setOnClickListener(v -> showPage(PAGE_EXPENSES));
        findViewById(R.id.toolsTabGallery).setOnClickListener(v -> showPage(PAGE_GALLERY));
        findViewById(R.id.toolsTabShare).setOnClickListener(v -> showPage(PAGE_SHARE));
        selectedPage = getIntent().getIntExtra(EXTRA_PAGE, PAGE_PLANNER);
        showPage(selectedPage);
    }

    private void showPage(int page) {
        if (pageHost == null) return;
        selectedPage = Math.max(PAGE_PLANNER, Math.min(PAGE_SHARE, page));
        int tabId = selectedPage == PAGE_EXPENSES ? R.id.toolsTabExpenses
                : selectedPage == PAGE_GALLERY ? R.id.toolsTabGallery
                : selectedPage == PAGE_SHARE ? R.id.toolsTabShare : R.id.toolsTabPlanner;
        com.google.android.material.button.MaterialButtonToggleGroup tabs = findViewById(R.id.toolsTabs);
        tabs.check(tabId);
        pageHost.removeAllViews();
        if (selectedPage == PAGE_PLANNER) renderPlanner();
        else if (selectedPage == PAGE_EXPENSES) renderExpenses();
        else if (selectedPage == PAGE_GALLERY) renderGallery();
        else renderShare();
    }

    // ---------------------------------------------------------------------
    // Trip planner
    // ---------------------------------------------------------------------

    private void renderPlanner() {
        View page = LayoutInflater.from(this).inflate(R.layout.page_tool_planner, pageHost, false);
        pageHost.addView(page);
        LinearLayout rows = page.findViewById(R.id.plannerRows);
        page.findViewById(R.id.plannerAdd).setOnClickListener(v -> editTrip(null));
        page.findViewById(R.id.plannerSuggest).setOnClickListener(v -> suggestPlan());
        List<TravelDataStore.Trip> trips = TravelDataStore.trips(this);
        if (trips.isEmpty()) {
            addEmpty(rows, "No trips planned yet", "Create a trip to keep dates, notes and activities together.");
            return;
        }
        String today = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        List<TravelDataStore.Trip> upcoming = new ArrayList<>();
        List<TravelDataStore.Trip> completed = new ArrayList<>();
        for (TravelDataStore.Trip trip : trips) {
            if (trip.endDate != null && trip.endDate.compareTo(today) < 0) completed.add(trip);
            else upcoming.add(trip);
        }
        if (!upcoming.isEmpty()) {
            addSectionTitle(rows, "Upcoming trips");
            for (TravelDataStore.Trip trip : upcoming) addTripCard(rows, trip);
        }
        if (!completed.isEmpty()) {
            addSectionTitle(rows, "Completed trips");
            for (TravelDataStore.Trip trip : completed) addTripCard(rows, trip);
        }
    }

    // ---------------------------------------------------------------------
    // Smart Plan (rule-based itinerary suggestion)
    // ---------------------------------------------------------------------

    private void suggestPlan() {
        CatalogRepository.get(this).getDestinations(
                new CatalogResultCallback<List<DestinationResponse>>() {
                    @Override public void onSuccess(List<DestinationResponse> data,
                            CatalogDataSource source) {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        if (data == null || data.isEmpty()) {
                            toast("No verified destinations are available right now.");
                            return;
                        }
                        showSuggestDialog(data);
                    }

                    @Override public void onFailure(ApiFailure failure) {
                        if (!isFinishing() && !isDestroyed()) {
                            toast("Destination suggestions are unavailable right now.");
                        }
                    }
                });
    }

    private void showSuggestDialog(List<DestinationResponse> destinations) {
        LinearLayout form = formColumn();
        TextView note = new TextView(this);
        note.setText("Smart Plan is rule-based. It uses verified catalogue names, cities and descriptions. It never shows live availability, prices, transport schedules or conditions.");
        note.setTextColor(color(R.color.ink_muted));
        note.setTextSize(12);
        form.addView(note);

        List<String> labels = new ArrayList<>();
        labels.add("Anywhere in Bangladesh");
        for (DestinationResponse destination : destinations) {
            labels.add(safe(destination.getName(), "Destination") + " · "
                    + safe(destination.getCity(), "Bangladesh"));
        }
        Spinner picker = spinner(labels.toArray(new String[0]));
        EditText days = field("Days (1–14)", "3");
        days.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText travelers = field("Travelers (1–20)", "2");
        travelers.setInputType(InputType.TYPE_CLASS_NUMBER);
        EditText budget = field("Total budget in BDT (optional)", "");
        budget.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText interests = field("Interests (optional, e.g. beach, hills, heritage)", "");
        form.addView(picker);
        form.addView(days);
        form.addView(travelers);
        form.addView(budget);
        form.addView(interests);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle("TRAVIXA Smart Plan")
                .setView(scrollForm(form))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton("Generate plan", null)
                .create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    int dayCount;
                    try {
                        dayCount = Integer.parseInt(value(days));
                    } catch (RuntimeException invalid) {
                        days.setError("Enter 1–14 days");
                        return;
                    }
                    if (dayCount < 1 || dayCount > 14) {
                        days.setError("Enter 1–14 days");
                        return;
                    }
                    int people;
                    try {
                        people = Integer.parseInt(value(travelers));
                    } catch (RuntimeException invalid) {
                        travelers.setError("Enter 1–20 travelers");
                        return;
                    }
                    if (people < 1 || people > 20) {
                        travelers.setError("Enter 1–20 travelers");
                        return;
                    }
                    BigDecimal total = null;
                    String budgetText = value(budget);
                    if (!budgetText.isEmpty()) {
                        try {
                            total = new BigDecimal(budgetText);
                        } catch (RuntimeException invalid) {
                            budget.setError("Enter a valid amount");
                            return;
                        }
                        if (total.signum() <= 0) {
                            budget.setError("Budget must be greater than zero");
                            return;
                        }
                    }

                    List<DestinationResponse> chosen = chooseDestinations(destinations,
                            picker.getSelectedItemPosition(), value(interests), dayCount);
                    if (chosen.isEmpty()) {
                        toast("No catalogue destination matched. Try Anywhere in Bangladesh.");
                        return;
                    }
                    TravelDataStore.Trip trip = buildSuggestedTrip(chosen, dayCount, people, total);
                    List<TravelDataStore.Trip> saved = TravelDataStore.trips(this);
                    saved.add(0, trip);
                    TravelDataStore.saveTrips(this, saved);
                    dialog.dismiss();
                    renderPlanner();
                    toast("Smart plan saved. Tap the trip to edit it.");
                }));
        dialog.show();
    }

    private List<DestinationResponse> chooseDestinations(List<DestinationResponse> all,
            int selectedPosition, String interests, int days) {
        List<DestinationResponse> chosen = new ArrayList<>();
        if (selectedPosition > 0 && selectedPosition <= all.size()) {
            chosen.add(all.get(selectedPosition - 1));
            return chosen;
        }

        String needle = interests == null ? "" : interests.toLowerCase(Locale.ROOT).trim();
        List<DestinationResponse> matches = new ArrayList<>();
        if (!needle.isEmpty()) {
            String[] terms = needle.split("[,\\s]+");
            for (DestinationResponse destination : all) {
                String haystack = (safe(destination.getName(), "") + " "
                        + safe(destination.getCity(), "") + " "
                        + safe(destination.getDescription(), "")).toLowerCase(Locale.ROOT);
                for (String term : terms) {
                    if (term.length() > 2 && haystack.contains(term)) {
                        matches.add(destination);
                        break;
                    }
                }
            }
        }
        if (matches.isEmpty()) {
            matches.addAll(all);
        }
        int stops = Math.max(1, Math.min(3, Math.min(days, matches.size())));
        for (int i = 0; i < stops; i++) {
            chosen.add(matches.get(i));
        }
        return chosen;
    }

    private TravelDataStore.Trip buildSuggestedTrip(List<DestinationResponse> chosen, int days,
            int travelers, BigDecimal budget) {
        TravelDataStore.Trip trip = new TravelDataStore.Trip();
        StringBuilder names = new StringBuilder();
        for (DestinationResponse destination : chosen) {
            if (names.length() > 0) {
                names.append(", ");
            }
            names.append(safe(destination.getName(), "Destination"));
        }
        trip.title = "Smart plan · " + days + (days == 1 ? " day" : " days");
        trip.destination = names.toString();

        Calendar start = Calendar.getInstance();
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        trip.startDate = format.format(start.getTime());
        start.add(Calendar.DAY_OF_MONTH, days - 1);
        trip.endDate = format.format(start.getTime());

        StringBuilder activities = new StringBuilder();
        int day = 1;
        for (int i = 0; i < chosen.size(); i++) {
            DestinationResponse destination = chosen.get(i);
            int share = days / chosen.size() + (i < days % chosen.size() ? 1 : 0);
            String name = safe(destination.getName(), "the destination");
            String city = safe(destination.getCity(), "the area");
            for (int j = 0; j < share; j++) {
                activities.append("Day ").append(day).append(" · ").append(name);
                if (j == 0) {
                    activities.append(" (").append(city).append(")");
                }
                activities.append("\n");
                if (j == 0) {
                    activities.append("• Arrive and check in around ").append(city).append(".\n");
                }
                activities.append("• Explore ").append(name)
                        .append(" using the TRAVIXA destination guide.\n");
                activities.append("• Try local food in ").append(city).append(".\n");
                activities.append("• Overnight in ").append(city).append(".\n\n");
                day++;
            }
        }
        trip.activities = activities.toString().trim();

        StringBuilder notes = new StringBuilder();
        notes.append("Generated by TRAVIXA Smart Plan (rule-based). It uses verified catalogue names, cities and descriptions. It does not show live availability, prices, transport schedules or conditions.\n\n");
        notes.append("Travelers: ").append(travelers).append("\n");
        if (budget != null) {
            notes.append("Rough budget split for ")
                    .append(money(budget.setScale(2, RoundingMode.HALF_UP)))
                    .append(" (planning estimate only):\n");
            notes.append("• Accommodation: ")
                    .append(money(budget.multiply(new BigDecimal("0.45")))).append("\n");
            notes.append("• Food: ")
                    .append(money(budget.multiply(new BigDecimal("0.25")))).append("\n");
            notes.append("• Transport: ")
                    .append(money(budget.multiply(new BigDecimal("0.20")))).append("\n");
            notes.append("• Activities and other: ")
                    .append(money(budget.multiply(new BigDecimal("0.10")))).append("\n");
        } else {
            notes.append("No budget was entered, so no expense estimate is included.\n");
        }
        notes.append("\nSuggested stay areas (catalogue cities):\n");
        for (DestinationResponse destination : chosen) {
            notes.append("• ").append(safe(destination.getCity(), "Destination")).append("\n");
        }
        notes.append("\nTravel tips:\n");
        notes.append("• Confirm dates and room availability in the app before travelling.\n");
        notes.append("• Keep your booking reference available offline.\n");
        notes.append("• Check local weather and road conditions before departure.\n");
        notes.append("• Carry a small amount of cash for local transport.\n");
        trip.notes = notes.toString();
        return trip;
    }

    private void addTripCard(LinearLayout rows, TravelDataStore.Trip trip) {
        String title = safe(trip.title, "Untitled trip");
        String body = safe(trip.destination, "Destination") + "  ·  "
                + safe(trip.startDate, "—") + " to " + safe(trip.endDate, "—");
        addRecordCard(rows, title, body, () -> showTripDetails(trip));
    }

    private void showTripDetails(TravelDataStore.Trip trip) {
        String details = safe(trip.destination, "") + "\n" + safe(trip.startDate, "") + " to " + safe(trip.endDate, "")
                + "\n\nNotes\n" + safe(trip.notes, "No notes")
                + "\n\nPlanned activities\n" + safe(trip.activities, "No activities added");
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(safe(trip.title, "Trip details"))
                .setMessage(details).setPositiveButton("Edit", null).setNegativeButton("Delete", null)
                .setNeutralButton("Share", null).create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> { dialog.dismiss(); editTrip(trip); });
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> { dialog.dismiss(); confirmDeleteTrip(trip); });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(v -> { dialog.dismiss(); shareTrip(trip); });
        });
        dialog.show();
    }

    private void editTrip(@Nullable TravelDataStore.Trip existing) {
        LinearLayout form = formColumn();
        EditText title = field("Trip title", existing == null ? "" : existing.title);
        EditText destination = field("Destination", existing == null ? "" : existing.destination);
        EditText start = field("Start date (YYYY-MM-DD)", existing == null ? "" : existing.startDate);
        EditText end = field("End date (YYYY-MM-DD)", existing == null ? "" : existing.endDate);
        EditText notes = field("Notes", existing == null ? "" : existing.notes);
        notes.setMinLines(2); notes.setGravity(Gravity.TOP | Gravity.START);
        EditText activities = field("Planned activities", existing == null ? "" : existing.activities);
        activities.setMinLines(2); activities.setGravity(Gravity.TOP | Gravity.START);
        form.addView(title); form.addView(destination); form.addView(start); form.addView(end); form.addView(notes); form.addView(activities);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(existing == null ? "Create a trip" : "Edit trip")
                .setView(scrollForm(form)).setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.save, null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String tripTitle = value(title), place = value(destination), from = value(start), to = value(end);
            if (tripTitle.isEmpty() || place.isEmpty()) { title.setError("Required"); destination.setError("Required"); return; }
            if (!validDate(from)) { start.setError("Enter a valid start date"); return; }
            if (!validDate(to)) { end.setError("Enter a valid end date"); return; }
            if (to.compareTo(from) < 0) { end.setError("End date must be on or after start date"); return; }
            TravelDataStore.Trip trip = existing == null ? new TravelDataStore.Trip() : existing;
            trip.title = tripTitle; trip.destination = place; trip.startDate = from; trip.endDate = to;
            trip.notes = value(notes); trip.activities = value(activities);
            List<TravelDataStore.Trip> saved = TravelDataStore.trips(this);
            if (existing == null) saved.add(0, trip);
            TravelDataStore.saveTrips(this, saved);
            dialog.dismiss(); renderPlanner();
        }));
        dialog.show();
    }

    private void confirmDeleteTrip(TravelDataStore.Trip trip) {
        new MaterialAlertDialogBuilder(this).setTitle("Delete this trip?")
                .setMessage("Expenses linked to this trip will be kept as ungrouped expenses.")
                .setNegativeButton(R.string.cancel, null).setPositiveButton("Delete", (d, w) -> {
                    List<TravelDataStore.Trip> trips = TravelDataStore.trips(this);
                    for (int i = trips.size() - 1; i >= 0; i--) if (trip.id.equals(trips.get(i).id)) trips.remove(i);
                    TravelDataStore.saveTrips(this, trips);
                    List<TravelDataStore.Expense> expenses = TravelDataStore.expenses(this);
                    for (TravelDataStore.Expense expense : expenses) if (trip.id.equals(expense.tripId)) expense.tripId = null;
                    TravelDataStore.saveExpenses(this, expenses);
                    renderPlanner();
                }).show();
    }

    // ---------------------------------------------------------------------
    // Expense tracker
    // ---------------------------------------------------------------------

    private void renderExpenses() {
        View page = LayoutInflater.from(this).inflate(R.layout.page_tool_expenses, pageHost, false);
        pageHost.addView(page);
        LinearLayout rows = page.findViewById(R.id.expenseRows);
        TextView totalView = page.findViewById(R.id.expenseTotal);
        TextView summaryView = page.findViewById(R.id.expenseSummary);
        page.findViewById(R.id.expenseAdd).setOnClickListener(v -> editExpense(null));
        List<TravelDataStore.Expense> expenses = TravelDataStore.expenses(this);
        BigDecimal total = BigDecimal.ZERO;
        Map<String, BigDecimal> categoryTotals = new LinkedHashMap<>();
        Map<String, List<TravelDataStore.Expense>> groups = new LinkedHashMap<>();
        for (String category : CATEGORIES) categoryTotals.put(category, BigDecimal.ZERO);
        for (TravelDataStore.Expense expense : expenses) {
            BigDecimal amount = decimal(expense.amount);
            total = total.add(amount);
            String category = CATEGORIES[Arrays.asList(CATEGORIES).indexOf(safeCategory(expense.category))];
            categoryTotals.put(category, categoryTotals.get(category).add(amount));
            String group = tripTitle(expense.tripId);
            groups.computeIfAbsent(group, key -> new ArrayList<>()).add(expense);
        }
        totalView.setText("Total  " + money(total));
        StringBuilder summary = new StringBuilder();
        for (Map.Entry<String, BigDecimal> row : categoryTotals.entrySet()) {
            if (row.getValue().signum() > 0) {
                if (summary.length() > 0) summary.append("  ·  ");
                summary.append(row.getKey()).append(" ").append(money(row.getValue()));
            }
        }
        summaryView.setText(summary.length() == 0 ? "Category totals will appear here." : summary.toString());
        if (expenses.isEmpty()) { addEmpty(rows, "No expenses recorded", "Add spending to keep a personal BDT total."); return; }
        for (Map.Entry<String, List<TravelDataStore.Expense>> group : groups.entrySet()) {
            addSectionTitle(rows, group.getKey());
            for (TravelDataStore.Expense expense : group.getValue()) {
                String body = safeCategory(expense.category) + "  ·  " + safe(expense.date, "")
                        + "\n" + money(decimal(expense.amount)) + "  ·  " + safe(expense.description, "");
                addRecordCard(rows, safe(expense.description, safeCategory(expense.category)), body,
                        () -> showExpenseDetails(expense));
            }
        }
    }

    private void showExpenseDetails(TravelDataStore.Expense expense) {
        new MaterialAlertDialogBuilder(this).setTitle(safe(expense.description, safeCategory(expense.category)))
                .setMessage(safeCategory(expense.category) + "\n" + money(decimal(expense.amount)) + "\n"
                        + safe(expense.date, "") + "\n" + tripTitle(expense.tripId))
                .setNegativeButton("Delete", (d, w) -> {
                    List<TravelDataStore.Expense> list = TravelDataStore.expenses(this);
                    for (int i = list.size() - 1; i >= 0; i--) if (expense.id.equals(list.get(i).id)) list.remove(i);
                    TravelDataStore.saveExpenses(this, list); renderExpenses();
                }).setPositiveButton("Edit", (d, w) -> editExpense(expense)).setNeutralButton(R.string.close, null).show();
    }

    private void editExpense(@Nullable TravelDataStore.Expense existing) {
        LinearLayout form = formColumn();
        EditText amount = field("Amount in BDT (up to 2 decimals)", existing == null ? "" : existing.amount);
        amount.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        EditText date = field("Expense date (YYYY-MM-DD)", existing == null ? new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date()) : existing.date);
        EditText description = field("Description", existing == null ? "" : existing.description);
        Spinner category = spinner(CATEGORIES);
        if (existing != null) category.setSelection(Math.max(0, Arrays.asList(CATEGORIES).indexOf(safeCategory(existing.category))));
        List<TravelDataStore.Trip> trips = TravelDataStore.trips(this);
        List<String> tripLabels = new ArrayList<>(); tripLabels.add("No linked trip");
        for (TravelDataStore.Trip trip : trips) tripLabels.add(trip.title + " · " + trip.destination);
        Spinner tripPicker = spinner(tripLabels.toArray(new String[0]));
        if (existing != null && existing.tripId != null) {
            for (int i = 0; i < trips.size(); i++) if (trips.get(i).id.equals(existing.tripId)) tripPicker.setSelection(i + 1);
        }
        form.addView(amount); form.addView(date); form.addView(description); form.addView(category); form.addView(tripPicker);
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle(existing == null ? "Add expense" : "Edit expense")
                .setView(scrollForm(form)).setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.save, null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            BigDecimal parsed;
            try { parsed = new BigDecimal(value(amount)).setScale(2, RoundingMode.UNNECESSARY); }
            catch (RuntimeException invalid) { amount.setError("Enter an amount with up to 2 decimal places"); return; }
            if (parsed.signum() <= 0) { amount.setError("Amount must be greater than zero"); return; }
            if (!validDate(value(date))) { date.setError("Enter a valid date"); return; }
            if (value(description).isEmpty()) { description.setError("Enter a description"); return; }
            TravelDataStore.Expense expense = existing == null ? new TravelDataStore.Expense() : existing;
            expense.amount = parsed.toPlainString(); expense.date = value(date); expense.description = value(description);
            expense.category = String.valueOf(category.getSelectedItem());
            int tripPosition = tripPicker.getSelectedItemPosition();
            expense.tripId = tripPosition <= 0 ? null : trips.get(tripPosition - 1).id;
            List<TravelDataStore.Expense> saved = TravelDataStore.expenses(this);
            if (existing == null) saved.add(0, expense);
            TravelDataStore.saveExpenses(this, saved); dialog.dismiss(); renderExpenses();
        }));
        dialog.show();
    }

    private String tripTitle(String tripId) {
        if (tripId == null) return "Ungrouped expenses";
        for (TravelDataStore.Trip trip : TravelDataStore.trips(this)) if (trip.id.equals(tripId)) return trip.title;
        return "Ungrouped expenses";
    }

    // ---------------------------------------------------------------------
    // Photo gallery
    // ---------------------------------------------------------------------

    private void renderGallery() {
        View page = LayoutInflater.from(this).inflate(R.layout.page_tool_gallery, pageHost, false);
        pageHost.addView(page);
        RecyclerView grid = page.findViewById(R.id.galleryGrid);
        TextView empty = page.findViewById(R.id.galleryEmpty);
        List<TravelDataStore.Photo> photos = TravelDataStore.photos(this);
        PhotoAdapter adapter = new PhotoAdapter(photos, this::editCaption, this::deletePhoto);
        grid.setLayoutManager(new GridLayoutManager(this, 2));
        grid.setAdapter(adapter);
        empty.setVisibility(photos.isEmpty() ? View.VISIBLE : View.GONE);
        page.findViewById(R.id.galleryAdd).setOnClickListener(v -> choosePhotos());
    }

    private void choosePhotos() {
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        picker.addCategory(Intent.CATEGORY_OPENABLE); picker.setType("image/*");
        picker.putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true);
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(picker, REQUEST_GALLERY);
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQUEST_GALLERY || resultCode != RESULT_OK || data == null) return;
        List<Uri> selected = new ArrayList<>();
        if (data.getClipData() != null) {
            for (int i = 0; i < data.getClipData().getItemCount(); i++) selected.add(data.getClipData().getItemAt(i).getUri());
        } else if (data.getData() != null) selected.add(data.getData());
        List<TravelDataStore.Photo> photos = TravelDataStore.photos(this);
        int added = 0;
        for (Uri uri : selected) {
            try {
                getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                boolean duplicate = false;
                for (TravelDataStore.Photo photo : photos) if (uri.toString().equals(photo.uri)) duplicate = true;
                if (!duplicate) { TravelDataStore.Photo photo = new TravelDataStore.Photo(); photo.uri = uri.toString(); photos.add(0, photo); added++; }
            } catch (SecurityException ignored) { }
        }
        TravelDataStore.savePhotos(this, photos); renderGallery();
        if (added == 0 && !selected.isEmpty()) toast("The selected photos could not be kept available.");
    }

    private void editCaption(TravelDataStore.Photo photo) {
        EditText input = field("Caption (optional)", photo.caption); input.setMinLines(1);
        new MaterialAlertDialogBuilder(this).setTitle("Photo caption").setView(input)
                .setNegativeButton(R.string.cancel, null).setNeutralButton("Delete photo", (d, w) -> deletePhoto(photo))
                .setPositiveButton(R.string.save, (d, w) -> {
                    photo.caption = value(input);
                    List<TravelDataStore.Photo> photos = TravelDataStore.photos(this);
                    for (int i = 0; i < photos.size(); i++) if (photos.get(i).id.equals(photo.id)) photos.set(i, photo);
                    TravelDataStore.savePhotos(this, photos); renderGallery();
                }).show();
    }

    private void deletePhoto(TravelDataStore.Photo photo) {
        List<TravelDataStore.Photo> photos = TravelDataStore.photos(this);
        for (int i = photos.size() - 1; i >= 0; i--) if (photo.id.equals(photos.get(i).id)) photos.remove(i);
        TravelDataStore.savePhotos(this, photos); renderGallery();
    }

    private interface PhotoAction { void run(TravelDataStore.Photo photo); }

    private final class PhotoAdapter extends RecyclerView.Adapter<PhotoAdapter.Holder> {
        private final List<TravelDataStore.Photo> photos;
        private final PhotoAction edit;
        private final PhotoAction remove;
        PhotoAdapter(List<TravelDataStore.Photo> items, PhotoAction edit, PhotoAction remove) { this.photos = items; this.edit = edit; this.remove = remove; }
        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_local_photo, parent, false));
        }
        @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
            TravelDataStore.Photo photo = photos.get(position);
            holder.caption.setText(photo.caption == null || photo.caption.trim().isEmpty() ? "Add a caption" : photo.caption);
            try { Glide.with(TravelToolsActivity.this).load(Uri.parse(photo.uri)).placeholder(R.drawable.bg_image_placeholder).error(R.drawable.bg_image_placeholder).centerCrop().into(holder.image); }
            catch (RuntimeException failure) { holder.image.setImageResource(R.drawable.bg_image_placeholder); }
            holder.itemView.setOnClickListener(v -> edit.run(photo));
            holder.itemView.setOnLongClickListener(v -> { remove.run(photo); return true; });
        }
        @Override public int getItemCount() { return photos.size(); }
        final class Holder extends RecyclerView.ViewHolder {
            final ImageView image; final TextView caption;
            Holder(View v) { super(v); image = v.findViewById(R.id.localPhotoImage); caption = v.findViewById(R.id.localPhotoCaption); }
        }
    }

    // ---------------------------------------------------------------------
    // Shareable itinerary
    // ---------------------------------------------------------------------

    private void renderShare() {
        View page = LayoutInflater.from(this).inflate(R.layout.page_tool_share, pageHost, false);
        pageHost.addView(page);
        sharePicker = page.findViewById(R.id.shareTripPicker);
        shareSummary = page.findViewById(R.id.shareTripSummary);
        shareEmpty = page.findViewById(R.id.shareTripEmpty);
        shareActions = page.findViewById(R.id.shareActions);
        shareTrips = TravelDataStore.trips(this);
        List<String> labels = new ArrayList<>();
        for (TravelDataStore.Trip trip : shareTrips) labels.add(trip.title + " · " + trip.destination);
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, labels);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        sharePicker.setAdapter(adapter);
        boolean hasTrips = !shareTrips.isEmpty();
        sharePicker.setVisibility(hasTrips ? View.VISIBLE : View.GONE);
        shareEmpty.setVisibility(hasTrips ? View.GONE : View.VISIBLE);
        shareSummary.setVisibility(hasTrips ? View.VISIBLE : View.GONE);
        shareActions.setVisibility(hasTrips ? View.VISIBLE : View.GONE);
        sharePicker.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                if (position >= 0 && position < shareTrips.size()) shareSummary.setText(itineraryText(shareTrips.get(position)));
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) { }
        });
        page.findViewById(R.id.shareCopy).setOnClickListener(v -> copySelectedItinerary());
        page.findViewById(R.id.shareSend).setOnClickListener(v -> shareSelectedItinerary());
    }

    private String itineraryText(TravelDataStore.Trip trip) {
        return "TRAVIXA ITINERARY\n\n" + trip.title + "\nDestination: " + trip.destination
                + "\nDates: " + trip.startDate + " to " + trip.endDate
                + "\n\nNotes\n" + safe(trip.notes, "No notes added")
                + "\n\nPlanned activities\n" + safe(trip.activities, "No activities added");
    }

    private void copySelectedItinerary() {
        TravelDataStore.Trip trip = selectedTrip(); if (trip == null) return;
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("TRAVIXA itinerary", itineraryText(trip)));
        toast("Itinerary copied");
    }

    private void shareSelectedItinerary() {
        TravelDataStore.Trip trip = selectedTrip(); if (trip == null) return;
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "TRAVIXA itinerary: " + trip.title)
                .putExtra(Intent.EXTRA_TEXT, itineraryText(trip));
        startActivity(Intent.createChooser(send, "Share itinerary"));
    }

    private void shareTrip(TravelDataStore.Trip trip) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_SUBJECT, "TRAVIXA itinerary: " + trip.title)
                .putExtra(Intent.EXTRA_TEXT, itineraryText(trip));
        startActivity(Intent.createChooser(send, "Share itinerary"));
    }

    private TravelDataStore.Trip selectedTrip() {
        int position = sharePicker == null ? -1 : sharePicker.getSelectedItemPosition();
        if (position < 0 || position >= shareTrips.size()) { toast("Create a trip first"); return null; }
        return shareTrips.get(position);
    }

    // ---------------------------------------------------------------------
    // Shared presentation helpers
    // ---------------------------------------------------------------------

    private void addRecordCard(LinearLayout parent, String title, String body, Runnable click) {
        MaterialCardView card = new MaterialCardView(this);
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.setMargins(0, dp(6), 0, dp(6));
        card.setLayoutParams(cardParams); card.setCardBackgroundColor(color(R.color.ivory_card));
        card.setRadius(dp(16)); card.setStrokeWidth(dp(1)); card.setStrokeColor(color(R.color.line));
        LinearLayout content = new LinearLayout(this); content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(16), dp(13), dp(16), dp(13));
        TextView heading = new TextView(this); heading.setText(title); heading.setTextColor(color(R.color.ink));
        heading.setTextSize(16); heading.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        TextView detail = new TextView(this); detail.setText(body); detail.setTextColor(color(R.color.ink_muted));
        detail.setTextSize(13); detail.setPadding(0, dp(4), 0, 0);
        content.addView(heading); content.addView(detail); card.addView(content);
        card.setClickable(true); card.setFocusable(true); card.setOnClickListener(v -> click.run());
        parent.addView(card);
    }

    private void addSectionTitle(LinearLayout parent, String title) {
        TextView heading = new TextView(this); heading.setText(title); heading.setTextColor(color(R.color.teal_700));
        heading.setTextSize(14); heading.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        heading.setPadding(dp(2), dp(14), dp(2), dp(5)); parent.addView(heading);
    }

    private void addEmpty(LinearLayout parent, String title, String body) {
        LinearLayout card = new LinearLayout(this); card.setOrientation(LinearLayout.VERTICAL); card.setGravity(Gravity.CENTER);
        card.setPadding(dp(22), dp(36), dp(22), dp(36));
        GradientDrawable bg = new GradientDrawable(); bg.setColor(color(R.color.ivory_sunk)); bg.setCornerRadius(dp(20)); card.setBackground(bg);
        TextView main = new TextView(this); main.setText(title); main.setTextColor(color(R.color.ink)); main.setTextSize(18); main.setGravity(Gravity.CENTER);
        main.setTypeface(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD);
        TextView hint = new TextView(this); hint.setText(body); hint.setTextColor(color(R.color.ink_muted)); hint.setTextSize(14); hint.setGravity(Gravity.CENTER); hint.setPadding(0, dp(7), 0, 0);
        card.addView(main); card.addView(hint); parent.addView(card);
    }

    private LinearLayout formColumn() {
        LinearLayout form = new LinearLayout(this); form.setOrientation(LinearLayout.VERTICAL);
        form.setPadding(dp(20), dp(8), dp(20), dp(8)); return form;
    }

    private android.widget.ScrollView scrollForm(View form) {
        android.widget.ScrollView scroll = new android.widget.ScrollView(this);
        scroll.setFillViewport(false); scroll.addView(form); return scroll;
    }

    private EditText field(String hint, String value) {
        EditText input = new EditText(this); input.setHint(hint); input.setText(value == null ? "" : value);
        input.setTextColor(color(R.color.ink)); input.setHintTextColor(color(R.color.ink_faint));
        input.setSingleLine(false); input.setPadding(dp(10), dp(9), dp(10), dp(9));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2); params.setMargins(0, dp(3), 0, dp(3));
        input.setLayoutParams(params); return input;
    }

    private Spinner spinner(String[] values) {
        Spinner spinner = new Spinner(this); ArrayAdapter<String> adapter = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, values);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item); spinner.setAdapter(adapter);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(48)); params.setMargins(0, dp(4), 0, dp(4));
        spinner.setLayoutParams(params); return spinner;
    }

    private boolean validDate(String value) {
        if (value == null || !value.matches("\\d{4}-\\d{2}-\\d{2}")) return false;
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", Locale.US); format.setLenient(false);
        ParsePosition position = new ParsePosition(0); Date parsed = format.parse(value, position);
        return parsed != null && position.getIndex() == value.length();
    }

    private String money(BigDecimal amount) {
        return "BDT " + (amount == null ? BigDecimal.ZERO : amount).setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private BigDecimal decimal(String value) {
        try { return value == null ? BigDecimal.ZERO : new BigDecimal(value); }
        catch (RuntimeException ignored) { return BigDecimal.ZERO; }
    }

    private String safeCategory(String value) {
        return value != null && Arrays.asList(CATEGORIES).contains(value) ? value : "Other";
    }

    private String value(EditText input) { return input.getText() == null ? "" : input.getText().toString().trim(); }
    private String safe(String value, String fallback) { return value == null || value.trim().isEmpty() ? fallback : value.trim(); }
    private int color(int resource) { return ContextCompat.getColor(this, resource); }
    private int dp(int value) { return (int) (value * getResources().getDisplayMetrics().density + 0.5f); }
    private void toast(String text) { Toast.makeText(this, text, Toast.LENGTH_SHORT).show(); }
}
