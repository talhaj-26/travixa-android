package com.project.travixa.util;

import android.content.Context;

/** Device-local notification preferences. Delivery itself requires FCM setup. */
public final class NotificationPreferences {

    private static final String PREFS = "travixa_notification_prefs";
    private static final String KEY_BOOKING = "booking_updates";
    private static final String KEY_CHAT = "support_replies";

    private NotificationPreferences() {
        // Utility class.
    }

    public static boolean bookingUpdates(Context context) {
        return preferences(context).getBoolean(KEY_BOOKING, true);
    }

    public static void setBookingUpdates(Context context, boolean enabled) {
        preferences(context).edit().putBoolean(KEY_BOOKING, enabled).apply();
    }

    public static boolean supportReplies(Context context) {
        return preferences(context).getBoolean(KEY_CHAT, true);
    }

    public static void setSupportReplies(Context context, boolean enabled) {
        preferences(context).edit().putBoolean(KEY_CHAT, enabled).apply();
    }

    private static android.content.SharedPreferences preferences(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
