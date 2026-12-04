package com.project.travixa.data.catalog;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertFalse;

import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.google.firebase.FirebaseApp;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.storage.FirebaseStorage;

import org.junit.Test;
import org.junit.runner.RunWith;

@RunWith(AndroidJUnit4.class)
public class FirebaseInitializationTest {
    @Test
    public void googleServicesConfigurationAutoInitializesFirebase() {
        FirebaseApp app = FirebaseApp.getInstance();
        assertNotNull(app);
        assertFalse(app.getOptions().getApplicationId().trim().isEmpty());
        assertNotNull(FirebaseFirestore.getInstance(app));
        assertNotNull(FirebaseStorage.getInstance(app));
    }
}
