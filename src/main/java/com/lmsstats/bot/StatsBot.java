package com.lmsstats.bot;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.util.Pair;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;
import org.telegram.telegrambots.bots.DefaultBotOptions;
import org.telegram.telegrambots.bots.TelegramLongPollingBot;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.exceptions.TelegramApiException;
import com.lmsstats.bot.event.CollectNewHomeworksEvent;
import com.lmsstats.bot.event.CollectStatisticsEvent;
import com.lmsstats.bot.pojo.GetStatsResponse;
import com.lmsstats.bot.pojo.Statistics;
import com.lmsstats.bot.pojo.homework.DiplomaHomework;
import com.lmsstats.bot.pojo.homework.HomeworksForChecking;
import com.lmsstats.bot.pojo.homework.SimpleCourseHomework;

import java.text.DecimalFormat;
import java.util.Optional;

@Slf4j
@Component
public class StatsBot extends TelegramLongPollingBot {

    public static final String INFO_COMMAND = "/info";
    public static final String STATS_COMMAND = "/stats";
    public static final String PENDING_COMMAND = "/pending";
    public static final String START_COMMAND = "/start";
    public static final String MYID_COMMAND = "/myid";

    @Value("${bot.botname}")
    private String botName;

    @Value("${bot.apikey}")
    private String apikey;

    private final BootCommandHelper commandHelper;
    private final ApplicationEventPublisher eventPublisher;
    private final AccessControlService accessControlService;

    public StatsBot(DefaultBotOptions botOptions,
                    BootCommandHelper commandHelper,
                    ApplicationEventPublisher eventPublisher,
                    AccessControlService accessControlService) {
        super(botOptions);
        this.commandHelper = commandHelper;
        this.eventPublisher = eventPublisher;
        this.accessControlService = accessControlService;
    }

    @Override
    public void onUpdateReceived(Update update) {
        if (!update.hasMessage() || !update.getMessage().hasText()) {
            return;
        }

        var chatId = update.getMessage().getChatId();
        if (!accessControlService.isAllowed(update)) {
            sendMessage("⛔ Доступ запрещён. Это приватный бот.", chatId);
            return;
        }

        var messageText = update.getMessage().getText().trim();
        if (messageText.equals(START_COMMAND)) {
            subscriptionCommand(update);
        }

        if (messageText.equals(INFO_COMMAND)) {
            infoCommand(update);
        }

        if (messageText.equals(MYID_COMMAND)) {
            sendMessage("Твой Telegram chatId: `" + chatId + "`\nМожно закрепить его в `.env`: `ALLOWED_CHAT_IDS=" + chatId + "`", chatId);
        }

        if (messageText.startsWith("def")) {
            updateTokenCommand(update);
        }

        if (messageText.equals(STATS_COMMAND)) {
            commandHelper.subscribeUserIfNeeded(update);
            sendMessage("Собираю статистику...", chatId);
            eventPublisher.publishEvent(new CollectStatisticsEvent(chatId));
        }

        if (messageText.equals(PENDING_COMMAND)) {
            commandHelper.subscribeUserIfNeeded(update);
            eventPublisher.publishEvent(new CollectNewHomeworksEvent(chatId));
        }
    }

    private void subscriptionCommand(Update update) {
        var chatId = update.getMessage().getChatId();
        boolean subscribedNow = commandHelper.subscribeUserIfNeeded(update);
        var text = """
            Добро пожаловать!
            Отправь мне свой Refresh Token сообщением (начинается с `def...`). Его можно скопировать в 1 клик через расширение из папки `firefox-extension/`.
            Твой chatId: `%d` (для жёсткой привязки в `.env`: `ALLOWED_CHAT_IDS=%d`)

            Доступные команды:
                /info – помощь и информация о боте
                /pending – непроверенные работы и ближайшие дедлайны
                /stats – собрать статистику за 2 месяца + текущий
                /myid – показать твой Telegram chatId
            """.formatted(chatId, chatId);
        if (subscribedNow) {
            sendMessage(text, chatId);
        } else {
            sendMessage("Бот уже активирован для твоего аккаунта.\n\n" + text, chatId);
        }
    }

    private void infoCommand(Update update) {
        var text = """
            Чтобы начать, отправь мне Refresh Token (начинается с `def...`).
            Удобнее всего скопировать его через расширение из папки `firefox-extension/`.

            Доступные команды:
                /info – помощь и информация о боте
                /pending – непроверенные работы и ближайшие дедлайны
                /stats – собрать статистику за 2 месяца + текущий
                /myid – показать твой Telegram chatId
            """;
        sendMessage(text, update.getMessage().getChatId());
    }

    private void updateTokenCommand(Update update) {
        var chatId = update.getMessage().getChatId();
        String response = commandHelper.updateToken(update);
        sendMessage(response, chatId);
    }

    public void sendMessage(String text, Long chatId) {
        SendMessage message = new SendMessage(chatId.toString(), text);
        message.enableMarkdown(true);

        try {
            execute(message);
        } catch (TelegramApiException e) {
            log.error("Error occurred for telegram api", e);
        }
    }

    public void sendErrorStatsMessage(String errorMessage, Long chatId) {
        sendMessage("""
            Возникла ошибка при сборе статистики, текст ошибки будет ниже.
            Если в ошибке есть что-то про токен, обнови refresh-token через Firefox-плагин и отправь его боту заново.

            Сообщение из ошибки:
            """ + errorMessage, chatId);
    }

    public void sendStats(Long chatId, Pair<Statistics, Statistics> statisticsPair) {
        var homeworkStatistics = statisticsPair.getFirst();
        var diplomasStatistics = statisticsPair.getSecond();

        constructAndSendStats(chatId, homeworkStatistics, "Статистика по домашним работам за последние 2 месяца + текущий месяц:");
        constructAndSendStats(chatId, diplomasStatistics, "Статистика по дипломам за последние 2 месяца + текущий месяц:");
    }

    public void sendNewHomeworks(Long chatId, HomeworksForChecking homeworksState) {
        sendMessage(convertToReport(homeworksState), chatId);
    }

    private String convertToReport(HomeworksForChecking homeworksState) {
        StringBuilder stringBuilder = new StringBuilder("*Количество домашних на проверку*")
            .append(System.lineSeparator());

        return stringBuilder
            .append(new SimpleCourseHomework(homeworksState).getStatisticString())
            .append(new DiplomaHomework(homeworksState).getStatisticString())
            .toString();
    }

    private void constructAndSendStats(Long chatId, Statistics stats, String header) {
        if (CollectionUtils.isEmpty(stats.getCountPerDate()) && CollectionUtils.isEmpty(stats.getIterationsPerMonth())) {
            return;
        }

        var stringBuilder = new StringBuilder(header)
            .append(System.lineSeparator());

        stringBuilder.append("Общее количество итераций по месяцам:")
            .append(System.lineSeparator());
        var iterationsPerMonthAccepted = stats.getIterationsPerMonthAccepted();
        stats.getIterationsPerMonth().forEach((k, v) -> stringBuilder.append(k)
            .append(": ")
            .append(v)
            .append(" (принятых ").append(fromNullable(iterationsPerMonthAccepted.get(k))).append(")")
            .append(System.lineSeparator()));

        stringBuilder.append(System.lineSeparator())
            .append(System.lineSeparator());

        var countPerDateAccepted = stats.getCountPerDateAccepted();
        var countPerDate = stats.getCountPerDate();
        countPerDate.forEach((k, v) -> stringBuilder.append(k)
            .append(": ")
            .append(v)
            .append(" (принятых ").append(fromNullable(countPerDateAccepted.get(k))).append(")")
            .append(System.lineSeparator()));

        if (stats.getPlatformStats() != null && stats.getPlatformStats().getTotals() != null) {
            DecimalFormat df = new DecimalFormat("#.##");
            GetStatsResponse.Totals totals = stats.getPlatformStats().getTotals();
            stringBuilder.append(System.lineSeparator())
                .append("Статистика просрочек")
                .append(System.lineSeparator())
                .append("Процент просрочек: ")
                .append(df.format(calculatePercentage(totals)))
                .append("%")
                .append(System.lineSeparator());

            stringBuilder.append("Итераций в срок/всего: ")
                .append(totals.getOnTimeIterations())
                .append("/")
                .append(totals.getIterations());
        }

        sendMessage(stringBuilder.toString(), chatId);
    }

    private double calculatePercentage(GetStatsResponse.Totals totals) {
        if (totals == null || totals.getIterations() <= 0) {
            return 0.0;
        }
        return (1 - 1.0 * totals.getOnTimeIterations() / totals.getIterations()) * 100;
    }

    @Override
    public String getBotUsername() {
        return botName;
    }

    @Override
    public String getBotToken() {
        return apikey;
    }

    private Long fromNullable(Long from) {
        return Optional.ofNullable(from).orElse(0L);
    }
}
