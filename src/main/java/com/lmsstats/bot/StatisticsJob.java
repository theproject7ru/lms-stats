package com.lmsstats.bot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import com.lmsstats.bot.event.CollectNewHomeworksEvent;
import com.lmsstats.bot.event.CollectStatisticsEvent;
import com.lmsstats.persistence.entity.SubscriptionEntity;
import com.lmsstats.persistence.repository.SubscriptionRepository;
import com.lmsstats.utils.Sleeper;
import com.lmsstats.utils.TokenService;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;


@Slf4j
@Component
@RequiredArgsConstructor
public class StatisticsJob {

    private final ExecutorService statisticsExecutor = Executors.newFixedThreadPool(2);
    private final ExecutorService pendingExecutor = Executors.newFixedThreadPool(4);

    private final StatsBot statsBot;
    private final StatisticsCollector statisticsCollector;
    private final SubscriptionRepository subscriptionRepository;
    private final TokenService tokenService;

    @EventListener
    public void handleCollectStatisticsEvent(CollectStatisticsEvent event) {
        collectAndSendStats(event.getChatId());
    }

    @EventListener
    public void handleCollectNewHomeworksEvent(CollectNewHomeworksEvent event) {
        Long chatId = event.getChatId();
        pendingExecutor.submit(() -> {
            try {
                // will never be null at this point
                var errorMessage = tokenService.refreshTokenIfNeeded(chatId);
                if (errorMessage != null) {
                    statsBot.sendMessage(errorMessage, chatId);
                } else {
                    statsBot.sendNewHomeworks(chatId, statisticsCollector.getNewWorks(chatId));
                }
            } catch (Exception ex) {
                log.error("Error occurred for chatId={}", chatId, ex);
                statsBot.sendErrorStatsMessage(ex.getMessage(), chatId);
            }
        });
    }

    /**
     * Scheduled cron job at 00:02 Moscow time each day.
     * Starts collecting statistics for all subscribed users
     */
    @Scheduled(cron = "0 2 0 * * *", zone = "Europe/Moscow")
    public void scheduleJob() {
        subscriptionRepository.findAll().stream()
            .map(SubscriptionEntity::getChatId)
            .forEach(chatId -> {
                collectAndSendStats(chatId);
                Sleeper.sleep(1); // to not ddos api
            });
    }

    public void collectAndSendStats(Long chatId) {
        statisticsExecutor.submit(() -> runCollectionWithErrorLog(chatId));
    }

    /**
     * Starts collection of statistics for the specified chatId.
     * <p>
     * Before start, makes a check if token is valid and can still be used.
     * If not, sends a message to the user that token have to be updated.
     * <p>
     * After successful collection sends statistics to the user
     */
    private void runCollectionWithErrorLog(Long chatId) {
        try {
            // will never be null at this point
            var errorMessage = tokenService.refreshTokenIfNeeded(chatId);
            if (errorMessage != null) {
                statsBot.sendMessage(errorMessage, chatId);
            } else {
                statsBot.sendStats(chatId, statisticsCollector.getStatistics(chatId));
            }
        } catch (Exception ex) {
            log.error("Error occurred for chatId={}", chatId, ex);
            statsBot.sendErrorStatsMessage(ex.getMessage(), chatId);
        }
    }
}
