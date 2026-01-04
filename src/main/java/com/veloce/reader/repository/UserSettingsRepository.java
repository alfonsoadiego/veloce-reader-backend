package com.veloce.reader.repository;

import com.veloce.reader.domain.entity.UserSettings;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Repository for UserSettings entity.
 * Since UserSettings is a singleton entity, provides methods to get the single settings row.
 */
@Repository
public interface UserSettingsRepository extends JpaRepository<UserSettings, Long> {

    /**
     * Get the first (and only) settings record.
     *
     * @return Optional containing the user settings if exists
     */
    default Optional<UserSettings> getSettings() {
        return findAll().stream().findFirst();
    }

    /**
     * Get the settings or create default if none exists.
     *
     * @return The user settings (existing or newly created)
     */
    default UserSettings getOrCreateSettings() {
        return getSettings().orElseGet(() -> save(UserSettings.builder().build()));
    }
}
