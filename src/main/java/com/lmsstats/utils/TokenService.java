package com.lmsstats.utils;

import com.lmsstats.dto.AccessTokenRequest;
import com.lmsstats.dto.AccessTokenResponse;
import com.lmsstats.persistence.repository.SubscriptionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;

import java.net.URLDecoder;
import java.nio.charset.Charset;
import java.time.LocalDateTime;

@Component
@RequiredArgsConstructor
public class TokenService {

    private final SubscriptionRepository subscriptionRepository;
    private final RestTemplate restTemplate;

    @Value("${lms.oauth.token-url}")
    private String tokenUrl;

    @Value("${lms.oauth.client-id}")
    private String clientId;

    public AccessTokenResponse getAccessToken(String refreshToken) {
        AccessTokenRequest req = new AccessTokenRequest();
        req.setClientId(clientId);
        req.setRefreshToken(refreshToken);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<AccessTokenRequest> entity = new HttpEntity<>(req, headers);

        return restTemplate.exchange(URLDecoder.decode(tokenUrl, Charset.defaultCharset()),
            HttpMethod.POST, entity, AccessTokenResponse.class).getBody();
    }

    public String setRefreshToken(Long chatId, String refreshToken) {
        return setAccessToken(chatId, refreshToken);
    }

    public String refreshTokenIfNeeded(Long chatId) {
        var subscriptionEntity = subscriptionRepository.findByChatId(chatId).orElseThrow();

        if (!StringUtils.hasText(subscriptionEntity.getRefreshToken())) {
            return "Refresh token не задан";
        }

        if (subscriptionEntity.getAccessTokenExpires() != null
                && LocalDateTime.now().isBefore(subscriptionEntity.getAccessTokenExpires())) {
            return null;
        }

        return setAccessToken(chatId, subscriptionEntity.getRefreshToken());
    }

    private String setAccessToken(Long chatId, String refreshToken) {
        AccessTokenResponse accessTokenResponse;
        try {
            accessTokenResponse = getAccessToken(refreshToken);
        } catch (Exception ex) {
            return "Не удалось получить access-token используя сохранённый refresh-token. Попробуй обновить refresh-token. Ошибка: " + ex.getMessage();
        }

        if (accessTokenResponse == null || !StringUtils.hasText(accessTokenResponse.getAccessToken())) {
            return "Пустой ответ от сервера авторизации при обновлении токена.";
        }

        subscriptionRepository.findByChatId(chatId)
            .ifPresent(s -> {
                s.setAccessToken(accessTokenResponse.getAccessToken());
                if (StringUtils.hasText(accessTokenResponse.getRefreshToken())) {
                    s.setRefreshToken(accessTokenResponse.getRefreshToken());
                }

                long expiresIn = accessTokenResponse.getExpiresIn() != null ? accessTokenResponse.getExpiresIn() : 3600L;
                s.setAccessTokenExpires(LocalDateTime.now().plusSeconds(Math.max(60L, expiresIn - 60L)));
                subscriptionRepository.save(s);
            });

        return null;
    }
}
