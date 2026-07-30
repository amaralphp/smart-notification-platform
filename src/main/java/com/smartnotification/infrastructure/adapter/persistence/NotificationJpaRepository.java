package com.smartnotification.infrastructure.adapter.persistence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface NotificationJpaRepository extends JpaRepository<NotificationEntity, UUID> {

    List<NotificationEntity> findByUserIdOrderByCreatedAtDesc(String userId);

    List<NotificationEntity> findByStatusOrderByCreatedAtDesc(String status);

    @Query("SELECT COUNT(n) FROM NotificationEntity n WHERE n.status = :status")
    long countByStatus(@Param("status") String status);

    @Query("SELECT n FROM NotificationEntity n WHERE n.userId = :userId AND n.status = :status ORDER BY n.createdAt DESC")
    List<NotificationEntity> findByUserIdAndStatus(@Param("userId") String userId, @Param("status") String status);
}
