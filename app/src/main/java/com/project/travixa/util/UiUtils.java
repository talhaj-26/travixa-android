package com.project.travixa.util;

import android.content.Context;
import android.graphics.Color;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;

import com.google.android.material.snackbar.Snackbar;
import com.project.travixa.R;
import com.project.travixa.network.model.BookingResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Presentation helpers shared by all screens. */
public final class UiUtils {

    private static final Locale LOCALE = Locale.US;

    private UiUtils() {
        // Utility class.
    }

    public static void toast(View anchor, String message) {
        if (anchor == null || message == null) {
            return;
        }
        Snackbar.make(anchor, message, Snackbar.LENGTH_LONG).show();
    }

    public static void hideKeyboard(View view) {
        if (view == null) {
            return;
        }
        InputMethodManager manager = (InputMethodManager)
                view.getContext().getSystemService(Context.INPUT_METHOD_SERVICE);
        if (manager != null) {
            manager.hideSoftInputFromWindow(view.getWindowToken(), 0);
        }
    }

    // ------------------------------------------------------------------
    // Money and dates
    // ------------------------------------------------------------------

    /** Formats a server amount as BDT with two decimals, e.g. {@code BDT 9,000.00}. */
    public static String money(BigDecimal amount) {
        if (amount == null) {
            return "—";
        }
        BigDecimal scaled = amount.setScale(2, RoundingMode.HALF_UP);
        return "BDT " + String.format(LOCALE, "%,.2f", scaled);
    }

    public static String money(String amount) {
        if (amount == null || amount.trim().isEmpty()) {
            return "—";
        }
        try {
            return money(new BigDecimal(amount.trim()));
        } catch (NumberFormatException exception) {
            return "BDT " + amount;
        }
    }

    /** Formats ISO {@code yyyy-MM-dd} as {@code 12 Mar 2026}. */
    public static String date(String isoDate) {
        if (isoDate == null || isoDate.length() < 10) {
            return "—";
        }
        SimpleDateFormat input = new SimpleDateFormat("yyyy-MM-dd", LOCALE);
        input.setLenient(false);
        SimpleDateFormat output = new SimpleDateFormat("d MMM yyyy", LOCALE);
        try {
            Date parsed = input.parse(isoDate.substring(0, 10));
            return parsed == null ? isoDate : output.format(parsed);
        } catch (ParseException exception) {
            return isoDate;
        }
    }

    /** Formats a {@link Calendar} as the backend's ISO date string. */
    public static String isoDate(Calendar calendar) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", LOCALE);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(calendar.getTime());
    }

    public static Calendar fromPickerMillis(long utcMillis) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), LOCALE);
        calendar.setTimeInMillis(utcMillis);
        return calendar;
    }

    public static Calendar today() {
        Calendar calendar = Calendar.getInstance();
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        return calendar;
    }

    /**
     * Midnight today (UTC) plus an optional day offset.
     *
     * <p>Material date pickers exchange UTC milliseconds, and the backend
     * expects {@code yyyy-MM-dd} calendar dates. Working entirely in UTC keeps
     * the picked date and the submitted date identical regardless of the
     * device time zone.</p>
     */
    public static Calendar utcToday(int plusDays) {
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"), LOCALE);
        calendar.set(Calendar.HOUR_OF_DAY, 0);
        calendar.set(Calendar.MINUTE, 0);
        calendar.set(Calendar.SECOND, 0);
        calendar.set(Calendar.MILLISECOND, 0);
        if (plusDays != 0) {
            calendar.add(Calendar.DAY_OF_MONTH, plusDays);
        }
        return calendar;
    }

    /** Formats a UTC calendar as the backend's ISO date string. */
    public static String isoDateOf(Calendar calendar) {
        if (calendar == null) {
            return null;
        }
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd", LOCALE);
        format.setTimeZone(TimeZone.getTimeZone("UTC"));
        return format.format(calendar.getTime());
    }

    public static long nightsBetween(Calendar checkIn, Calendar checkOut) {
        long millis = checkOut.getTimeInMillis() - checkIn.getTimeInMillis();
        return millis / (24L * 60L * 60L * 1000L);
    }

    // ------------------------------------------------------------------
    // Status presentation
    // ------------------------------------------------------------------

    public static String bookingStatusLabel(BookingResponse booking) {
        if (booking == null || booking.getStatus() == null) {
            return "—";
        }
        switch (booking.getStatus().toUpperCase(LOCALE)) {
            case "CONFIRMED":
                return "Confirmed";
            case "PENDING_PAYMENT":
                return "Pending payment";
            case "CANCELLED":
                return "Cancelled";
            default:
                return booking.getStatus();
        }
    }

    public static void styleBookingStatus(TextView view, BookingResponse booking) {
        if (view == null || booking == null) {
            return;
        }
        String status = booking.getStatus() == null ? "" : booking.getStatus().toUpperCase(LOCALE);
        switch (status) {
            case "CONFIRMED":
                view.setBackgroundResource(R.drawable.bg_status_confirmed);
                view.setTextColor(Color.parseColor("#1F7A4D"));
                break;
            case "CANCELLED":
                view.setBackgroundResource(R.drawable.bg_status_cancelled);
                view.setTextColor(Color.parseColor("#A8332B"));
                break;
            default:
                view.setBackgroundResource(R.drawable.bg_status_pending);
                view.setTextColor(Color.parseColor("#8A6114"));
                break;
        }
        view.setText(bookingStatusLabel(booking));
    }

    public static String initials(String fullName) {
        if (fullName == null || fullName.trim().isEmpty()) {
            return "T";
        }
        String[] parts = fullName.trim().split("\\s+");
        StringBuilder builder = new StringBuilder();
        for (String part : parts) {
            if (!part.isEmpty() && builder.length() < 2) {
                builder.append(Character.toUpperCase(part.charAt(0)));
            }
        }
        return builder.length() == 0 ? "T" : builder.toString();
    }

    public static String accommodationType(String rawType) {
        if (rawType == null || rawType.trim().isEmpty()) {
            return "Stay";
        }
        String value = rawType.trim().toLowerCase(LOCALE).replace('_', ' ');
        return Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    public static String safe(String value, String fallback) {
        return value == null || value.trim().isEmpty() ? fallback : value;
    }
}
