package com.project.travixa.local;

import android.content.Context;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;
import com.project.travixa.network.model.UserResponse;
import com.project.travixa.session.SessionManager;

import java.lang.reflect.Type;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public final class TravelDataStore {
    private static final String PREFS = "travixa_personal_travel_data";
    private static final Gson GSON = new Gson();
    private static final Type TRIPS = new TypeToken<ArrayList<Trip>>() { }.getType();
    private static final Type EXPENSES = new TypeToken<ArrayList<Expense>>() { }.getType();
    private static final Type PHOTOS = new TypeToken<ArrayList<Photo>>() { }.getType();

    private TravelDataStore() { }

    public static final class Trip {
        public String id = UUID.randomUUID().toString();
        public String title;
        public String destination;
        public String startDate;
        public String endDate;
        public String notes;
        public String activities;
    }

    public static final class Expense {
        public String id = UUID.randomUUID().toString();
        public String tripId;
        public String category;
        public String amount;
        public String date;
        public String description;
    }

    public static final class Photo {
        public String id = UUID.randomUUID().toString();
        public String uri;
        public String caption;
    }

    public static List<Trip> trips(Context context) { return read(context, "trips", TRIPS); }
    public static List<Expense> expenses(Context context) { return read(context, "expenses", EXPENSES); }
    public static List<Photo> photos(Context context) { return read(context, "photos", PHOTOS); }
    public static void saveTrips(Context c, List<Trip> v) { write(c, "trips", v); }
    public static void saveExpenses(Context c, List<Expense> v) { write(c, "expenses", v); }
    public static void savePhotos(Context c, List<Photo> v) { write(c, "photos", v); }

    private static <T> List<T> read(Context context, String key, Type type) {
        String json = preferences(context).getString(key, "[]");
        try {
            List<T> value = GSON.fromJson(json, type);
            return value == null ? new ArrayList<>() : new ArrayList<>(value);
        } catch (RuntimeException ignored) { return new ArrayList<>(); }
    }

    private static void write(Context context, String key, List<?> value) {
        preferences(context).edit()
                .putString(key, GSON.toJson(value == null ? new ArrayList<>() : value)).apply();
    }

    private static android.content.SharedPreferences preferences(Context context) {
        UserResponse user = SessionManager.get(context).getUser();
        String account = user == null ? "guest" : user.getId() == null
                ? Integer.toHexString(user.getEmail() == null ? 0 : user.getEmail().toLowerCase(java.util.Locale.ROOT).hashCode())
                : String.valueOf(user.getId());
        return context.getSharedPreferences(PREFS + "_" + account, Context.MODE_PRIVATE);
    }
}
