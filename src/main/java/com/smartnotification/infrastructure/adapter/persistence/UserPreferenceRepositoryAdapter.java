package com.smartnotification.infrastructure.adapter.persistence;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartnotification.application.port.output.UserPreferenceRepository;
import com.smartnotification.domain.entity.UserPreference;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class UserPreferenceRepositoryAdapter implements UserPreferenceRepository {

    private static final Logger log = LoggerFactory.getLogger(UserPreferenceRepositoryAdapter.class);

    private final UserPreferenceJpaRepository jpaRepository;
    private final ObjectMapper mapper;

    public UserPreferenceRepositoryAdapter(UserPreferenceJpaRepository jpaRepository) {
        this.jpaRepository = jpaRepository;
        this.mapper = new ObjectMapper();
    }

    @Override
    public Optional<UserPreference> findByUserId(String userId) {
        return jpaRepository.findByUserId(userId)
            .map(this::toDomain);
    }

    @Override
    public UserPreference save(UserPreference preference) {
        var entity = toEntity(preference);
        if (entity.getId() == null) {
            entity.setId(UUID.randomUUID());
        }
        var saved = jpaRepository.save(entity);
        return toDomain(saved);
    }

    private UserPreference toDomain(UserPreferenceEntity entity) {
        List<String> channels;
        try {
            channels = mapper.readValue(entity.getPreferredChannels(),
                new TypeReference<List<String>>() {});
        } catch (JsonProcessingException e) {
            log.warn("Failed to parse preferred channels for user {}: {}",
                entity.getUserId(), e.getMessage());
            channels = List.of("EMAIL");
        }

        return new UserPreference(
            entity.getUserId(),
            channels,
            entity.getQuietHoursStart(),
            entity.getQuietHoursEnd(),
            entity.getMaxRetries()
        );
    }

    private UserPreferenceEntity toEntity(UserPreference domain) {
        String channelsJson;
        try {
            channelsJson = mapper.writeValueAsString(domain.preferredChannels());
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize preferred channels: {}", e.getMessage());
            channelsJson = "[\"EMAIL\"]";
        }

        return new UserPreferenceEntity(
            UUID.randomUUID(),
            domain.userId(),
            channelsJson,
            domain.quietHoursStart(),
            domain.quietHoursEnd(),
            domain.maxRetries(),
            "en-US",
            "UTC"
        );
    }
}
