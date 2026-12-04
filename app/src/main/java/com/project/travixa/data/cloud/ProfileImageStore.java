package com.project.travixa.data.cloud;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Local, account-scoped storage for the profile avatar plus bounded JPEG
 * compression. The compressed bytes are what get uploaded; device file paths
 * are never stored as the permanent cloud reference.
 */
public final class ProfileImageStore {

    private static final int MAX_DIMENSION = 512;
    private static final int JPEG_QUALITY = 82;
    private static final int MAX_BYTES = 700 * 1024;

    private ProfileImageStore() {
        // Utility class.
    }

    /** Compresses a picked image to a bounded JPEG suitable for cloud storage. */
    public static byte[] compress(Context context, Uri uri) throws IOException {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Unable to open the selected image.");
            }
            BitmapFactory.decodeStream(input, null, bounds);
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            throw new IOException("The selected file is not a readable image.");
        }

        int sample = 1;
        while (bounds.outWidth / (sample * 2) >= MAX_DIMENSION
                && bounds.outHeight / (sample * 2) >= MAX_DIMENSION) {
            sample *= 2;
        }

        BitmapFactory.Options decode = new BitmapFactory.Options();
        decode.inSampleSize = sample;
        Bitmap bitmap;
        try (InputStream input = context.getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Unable to open the selected image.");
            }
            bitmap = BitmapFactory.decodeStream(input, null, decode);
        }
        if (bitmap == null) {
            throw new IOException("The selected image could not be decoded.");
        }

        Bitmap scaled = scaleDown(bitmap);
        try {
            byte[] bytes = encode(scaled);
            if (bytes.length <= MAX_BYTES) {
                return bytes;
            }
            // Retry once with a smaller edge and lower quality.
            Bitmap smaller = scaleTo(scaled, 384);
            try {
                return encode(smaller);
            } finally {
                if (smaller != scaled) {
                    smaller.recycle();
                }
            }
        } finally {
            if (scaled != bitmap) {
                scaled.recycle();
            }
            bitmap.recycle();
        }
    }

    /** Saves the avatar in app-private storage for the current account. */
    public static Uri saveLocal(Context context, String accountKey, byte[] bytes) throws IOException {
        File directory = new File(context.getFilesDir(), "profile");
        if (!directory.exists() && !directory.mkdirs()) {
            throw new IOException("Unable to create the profile directory.");
        }
        File file = new File(directory, fileName(accountKey));
        try (FileOutputStream output = new FileOutputStream(file)) {
            output.write(bytes);
            output.flush();
        }
        return Uri.fromFile(file);
    }

    /** @return the cached avatar file, or {@code null} when none exists. */
    public static Uri loadLocal(Context context, String accountKey) {
        File file = new File(new File(context.getFilesDir(), "profile"), fileName(accountKey));
        return file.exists() && file.length() > 0 ? Uri.fromFile(file) : null;
    }

    /** Deletes the cached avatar. */
    public static void clearLocal(Context context, String accountKey) {
        File file = new File(new File(context.getFilesDir(), "profile"), fileName(accountKey));
        if (file.exists()) {
            //noinspection ResultOfMethodCallIgnored
            file.delete();
        }
    }

    private static String fileName(String accountKey) {
        String safe = accountKey == null ? "guest" : accountKey.replaceAll("[^A-Za-z0-9_-]", "");
        if (safe.isEmpty()) {
            safe = "guest";
        }
        return "avatar-" + safe + ".jpg";
    }

    private static Bitmap scaleDown(Bitmap source) {
        int width = source.getWidth();
        int height = source.getHeight();
        int largest = Math.max(width, height);
        if (largest <= MAX_DIMENSION) {
            return source;
        }
        return scaleTo(source, MAX_DIMENSION);
    }

    private static Bitmap scaleTo(Bitmap source, int maxEdge) {
        int width = source.getWidth();
        int height = source.getHeight();
        int largest = Math.max(width, height);
        if (largest <= maxEdge) {
            return source;
        }
        float ratio = maxEdge / (float) largest;
        int targetWidth = Math.max(1, Math.round(width * ratio));
        int targetHeight = Math.max(1, Math.round(height * ratio));
        return Bitmap.createScaledBitmap(source, targetWidth, targetHeight, true);
    }

    private static byte[] encode(Bitmap bitmap) {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output);
        return output.toByteArray();
    }
}

