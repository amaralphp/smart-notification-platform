package com.smartnotification.application.port.output;

import com.smartnotification.domain.entity.UserPreference;

import java.util.Optional;

public interface UserPreferenceRepository {
    Optional<UserPreference> findByUserId(String userId);

    UserPreference save(UserPreference preference);
}
