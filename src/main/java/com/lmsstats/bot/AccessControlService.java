package com.lmsstats.bot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.telegram.telegrambots.meta.api.objects.Update;
import com.lmsstats.persistence.repository.SubscriptionRepository;

import javax.annotation.PostConstruct;
import java.util.Arrays;
import java.util.Collections;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class AccessControlService {

    private final SubscriptionRepository subscriptionRepository;

    @Value("${bot.allowed-chat-ids:}")
    private String allowedChatIdsRaw;

    @Value("${bot.allowed-usernames:}")
    private String allowedUsernamesRaw;

    @Value("${bot.auto-lock-first-user:true}")
    private boolean autoLockFirstUser;

    private Set<Long> allowedChatIds = Collections.emptySet();
    private Set<String> allowedUsernames = Collections.emptySet();

    @PostConstruct
    public void init() {
        if (StringUtils.hasText(allowedChatIdsRaw)) {
            allowedChatIds = Arrays.stream(allowedChatIdsRaw.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(Long::parseLong)
                .collect(Collectors.toSet());
        }

        if (StringUtils.hasText(allowedUsernamesRaw)) {
            allowedUsernames = Arrays.stream(allowedUsernamesRaw.split(","))
                .map(String::trim)
                .filter(StringUtils::hasText)
                .map(name -> name.startsWith("@") ? name.substring(1) : name)
                .map(name -> name.toLowerCase(Locale.ROOT))
                .collect(Collectors.toSet());
        }

        if (!allowedChatIds.isEmpty() || !allowedUsernames.isEmpty()) {
            log.info("Access control: strict whitelist enabled (chatIds={}, usernames={})",
                allowedChatIds, allowedUsernames);
        } else if (autoLockFirstUser) {
            log.info("Access control: auto-lock-first-user enabled (first user to send /start becomes sole owner)");
        } else {
            log.warn("Access control: no whitelist configured and auto-lock disabled — all users will be denied!");
        }
    }

    public boolean isAllowed(Update update) {
        if (update == null || !update.hasMessage()) {
            return false;
        }

        Long chatId = update.getMessage().getChatId();
        String username = extractUsername(update);

        boolean hasWhitelist = !allowedChatIds.isEmpty() || !allowedUsernames.isEmpty();
        if (hasWhitelist) {
            boolean allowedById = allowedChatIds.contains(chatId);
            boolean allowedByUsername = username != null && allowedUsernames.contains(username.toLowerCase(Locale.ROOT));
            if (allowedById || allowedByUsername) {
                return true;
            }
            log.warn("Unauthorized Telegram access attempt blocked: chatId={}, username={}", chatId, username);
            return false;
        }

        if (autoLockFirstUser) {
            if (subscriptionRepository.count() == 0) {
                log.info("No owner registered yet — allowing first user: chatId={}, username={}", chatId, username);
                return true;
            }
            if (subscriptionRepository.existsByChatId(chatId)) {
                return true;
            }
            log.warn("Unauthorized Telegram access attempt blocked (bot already locked to owner): chatId={}, username={}",
                chatId, username);
            return false;
        }

        log.warn("Unauthorized Telegram access attempt blocked (fail-closed): chatId={}, username={}", chatId, username);
        return false;
    }

    private String extractUsername(Update update) {
        if (update.getMessage().getFrom() != null && StringUtils.hasText(update.getMessage().getFrom().getUserName())) {
            return update.getMessage().getFrom().getUserName();
        }
        if (update.getMessage().getChat() != null && StringUtils.hasText(update.getMessage().getChat().getUserName())) {
            return update.getMessage().getChat().getUserName();
        }
        return null;
    }
}
