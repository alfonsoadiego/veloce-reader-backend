package com.veloce.reader.repository;

import com.veloce.reader.domain.entity.UserSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for UserSettings entity.
 * Each user has their own settings row, identified by userId.
 */
@Repository
public interface UserSettingsRepository extends JpaRepository<UserSettings, Long> {

    /**
     * Find settings by user ID.
     *
     * @param userId The user's identifier
     * @return Optional containing the user settings if exists
     */
    Optional<UserSettings> findByUserId(String userId);

    /**
     * Get the settings for a user or create default if none exists.
     *
     * @param userId The user's identifier
     * @return The user settings (existing or newly created)
     */
    default UserSettings getOrCreateSettings(String userId) {
        return findByUserId(userId).orElseGet(() -> save(UserSettings.builder().userId(userId).build()));
    }

    /**
     * @deprecated Use {@link #getOrCreateSettings(String)} with userId parameter instead.
     */
    @Deprecated
    default Optional<UserSettings> getSettings() {
        return findAll().stream().findFirst();
    }

    /**
     * @deprecated Use {@link #getOrCreateSettings(String)} with userId parameter instead.
     */
    @Deprecated
    default UserSettings getOrCreateSettings() {
        return getSettings().orElseGet(() -> save(UserSettings.builder().build()));
    }
}
