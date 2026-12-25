package com.lmsstats.persistence.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import com.lmsstats.persistence.entity.SubscriptionEntity;

import java.util.Optional;

public interface SubscriptionRepository extends JpaRepository<SubscriptionEntity, Long> {

    boolean existsByChatId(Long chatId);

    Optional<SubscriptionEntity> findByChatId(Long chatId);
}
