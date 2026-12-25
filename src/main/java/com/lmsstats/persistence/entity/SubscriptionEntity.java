package com.lmsstats.persistence.entity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.Id;
import java.time.LocalDateTime;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@Data
@Entity
public class SubscriptionEntity {

    @Id
    private Long chatId;
    private String username;

    @Column(length = 5000)
    private String refreshToken;

    @Column(length = 5000)
    private String accessToken;

    private LocalDateTime accessTokenExpires;
}
