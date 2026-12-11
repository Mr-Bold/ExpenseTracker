package com.personal.expensetracker.data;

import androidx.lifecycle.LiveData;

public final class ProfileRepository {
    private static final long PROFILE_ID = 1L;
    private static final int MAX_NAME_LENGTH = 80;
    private static final int MAX_PHONE_LENGTH = 32;

    private final ProfileDao profileDao;

    public ProfileRepository(AppDatabase database) {
        profileDao = database.profileDao();
    }

    public LiveData<UserProfileEntity> observeProfile() {
        return profileDao.observeProfile();
    }

    public void saveProfile(String displayName, String phoneNumber) {
        String normalizedName = displayName.trim();
        String normalizedPhone = phoneNumber.trim();
        if (normalizedName.isEmpty()) {
            throw new IllegalArgumentException("Enter your name.");
        }
        if (normalizedName.length() > MAX_NAME_LENGTH) {
            throw new IllegalArgumentException("Name is too long.");
        }
        if (normalizedPhone.length() > MAX_PHONE_LENGTH) {
            throw new IllegalArgumentException("Phone number is too long.");
        }

        profileDao.save(new UserProfileEntity(
                PROFILE_ID,
                normalizedName,
                normalizedPhone,
                System.currentTimeMillis()));
    }
}
