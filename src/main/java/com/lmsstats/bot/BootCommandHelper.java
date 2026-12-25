package com.lmsstats.bot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.telegram.telegrambots.meta.api.objects.Update;
import com.lmsstats.persistence.entity.SubscriptionEntity;
import com.lmsstats.persistence.repository.SubscriptionRepository;
import com.lmsstats.utils.TokenService;

@Slf4j
@Component
@RequiredArgsConstructor
public class BootCommandHelper {

    private final SubscriptionRepository subscriptionRepository;
    private final TokenService tokenService;

    public boolean subscribeUserIfNeeded(Update update) {
        var chatId = update.getMessage().getChatId();
        if (subscriptionRepository.existsByChatId(chatId)) {
            return false;
        }

        var userName = update.getMessage().getChat().getUserName();
        var subscriptionEntity = SubscriptionEntity.builder()
                .chatId(chatId)
                .username(userName)
                .build();
        subscriptionRepository.save(subscriptionEntity);
        log.info("User subscribed name {}, chatId {}", userName, chatId);
        return true;
    }

    public String updateToken(Update update) {
        var chatId = update.getMessage().getChatId();
        var refreshToken = update.getMessage().getText();

        subscribeUserIfNeeded(update);
        String message = tokenService.setRefreshToken(chatId, refreshToken);

        return message != null ? message : "refresh-token успешно установлен";
    }
}
