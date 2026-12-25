package com.lmsstats.bot;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.util.Pair;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.client.RestTemplate;
import com.lmsstats.bot.pojo.GetStatsRequest;
import com.lmsstats.bot.pojo.GetStatsResponse;
import com.lmsstats.bot.pojo.Statistics;
import com.lmsstats.bot.pojo.UserRunInfo;
import com.lmsstats.bot.pojo.homework.HomeworksForChecking;
import com.lmsstats.bot.pojo.homework.HomeworksForChecking.CourseForChecking;
import com.lmsstats.dto.AllWorksResponse;
import com.lmsstats.dto.AllWorksResponse.Result;
import com.lmsstats.dto.CourseCheckStatisticsItem;
import com.lmsstats.dto.CurrentUserResponse;
import com.lmsstats.dto.HomeworkResponse;
import com.lmsstats.persistence.repository.SubscriptionRepository;

import java.net.URLDecoder;
import java.nio.charset.Charset;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class StatisticsCollector {

    private static final String USER_INFO_PATH = "/api/v3/users/current/";
    private static final String COURSE_CHECK_STATS_PATH =
        "/api/v3/teachers/current/courses/check-statistics/?user_homework_status=%s";
    private static final String COURSE_PATH =
        "/api/v3/teachers/courses/%s/homeworks/?ordering=-status_updated_at&status=%s";
    private static final String HOMEWORK_PATH =
        "/api/v3/teachers/user-homeworks/%s/messages/?ordering=-created_at";
    private static final String STATS_PATH = "/api/v3/teachers/statistics/chart/";

    private static final ZoneOffset ZONE_OFFSET = ZoneOffset.ofHours(3);

    private final RestTemplate restTemplate;
    private final SubscriptionRepository subscriptionRepository;

    @Value("${lms.api.base-url}")
    private String apiBaseUrl;

    @Value("${lms.auth.header:Authorization}")
    private String authHeader;

    private String apiUrl(String path) {
        String base = apiBaseUrl.endsWith("/") ? apiBaseUrl.substring(0, apiBaseUrl.length() - 1) : apiBaseUrl;
        return base + path;
    }

    public HomeworksForChecking getNewWorks(Long chatId) {
        var subscriptionEntity = subscriptionRepository.findByChatId(chatId).orElseThrow();
        log.info("Started collecting new works for user {} and chatId {}", subscriptionEntity.getUsername(),
            subscriptionEntity.getChatId());

        var userRunInfo = new UserRunInfo();
        userRunInfo.setAccessToken(subscriptionEntity.getAccessToken());
        userRunInfo.setDateUntil(LocalDateTime.now().minusDays(7).atZone(ZONE_OFFSET));
        updateAuth(userRunInfo);

        List<CourseCheckStatisticsItem> waitCourses = fetchCoursesForStatus("wait", userRunInfo);
        List<CourseForChecking> courseForCheckingList = new ArrayList<>(waitCourses.size());

        for (CourseCheckStatisticsItem course : waitCourses) {
            courseForCheckingList.add(CourseForChecking.builder()
                .id(course.getId())
                .name(course.getName())
                .danger(course.getHomeworksCountDanger())
                .wait(course.getHomeworksCount())
                .fail(0)
                .diploma(course.getIsDiploma())
                .durationsToNearestFail(Collections.emptyList())
                .build());
        }

        courseForCheckingList.parallelStream()
            .filter(courseForChecking -> courseForChecking.getWait() - courseForChecking.getDanger() > 0)
            .filter(Predicate.not(CourseForChecking::isDiploma))
            .forEach(c -> {
                var lastUpdatedWaitHomework = getHomeworks(c.getId(), "wait", userRunInfo,
                    ZonedDateTime.now().minusDays(2));

                List<Duration> durations = lastUpdatedWaitHomework.stream()
                    .filter(r -> "ok".equals(r.getCheckStatus()) || "warning".equals(r.getCheckStatus()))
                    .sorted(Comparator.comparing(Result::getLastActiveAt))
                    .map(r -> Duration.between(ZonedDateTime.now(), r.getLastActiveAt().plusDays(1)))
                    .collect(Collectors.toList());

                c.setDurationsToNearestFail(durations);
            });

        return new HomeworksForChecking(courseForCheckingList);
    }

    public Pair<Statistics, Statistics> getStatistics(Long chatId) {
        var subscriptionEntity = subscriptionRepository.findByChatId(chatId).orElseThrow();
        log.info("Started collecting stats for user {} and chatId {}", subscriptionEntity.getUsername(),
            subscriptionEntity.getChatId());

        final var dateUntil = LocalDate.now().withDayOfMonth(1).minusMonths(2).atStartOfDay().atZone(ZONE_OFFSET);

        var userRunInfo = new UserRunInfo();
        userRunInfo.setAccessToken(subscriptionEntity.getAccessToken());
        userRunInfo.setDateUntil(dateUntil);
        updateAuth(userRunInfo);

        var lastName = performRequest(apiUrl(USER_INFO_PATH), userRunInfo, CurrentUserResponse.class).getLastName();
        userRunInfo.setLastName(lastName);

        List<CourseCheckStatisticsItem> courses = fetchAllUniqueCourses(userRunInfo);

        var homeworks = courses.stream()
            .filter(Predicate.not(this::isDiplomaCourse))
            .collect(Collectors.toUnmodifiableList());

        var diplomas = courses.stream()
            .filter(this::isDiplomaCourse)
            .collect(Collectors.toUnmodifiableList());

        var homeworkStatistics = collectStatisticsForCourses(homeworks, userRunInfo, GetStatsRequest.forHomework());
        var diplomasStatistics = collectStatisticsForCourses(diplomas, userRunInfo, GetStatsRequest.forDiploma());

        log.info("Finished collecting stats for user {} and chatId {}", subscriptionEntity.getUsername(),
            subscriptionEntity.getChatId());
        return Pair.of(homeworkStatistics, diplomasStatistics);
    }

    private List<CourseCheckStatisticsItem> fetchAllUniqueCourses(UserRunInfo userRunInfo) {
        Map<String, CourseCheckStatisticsItem> uniqueById = new LinkedHashMap<>();
        for (String status : List.of("wait", "done", "fail")) {
            try {
                for (CourseCheckStatisticsItem item : fetchCoursesForStatus(status, userRunInfo)) {
                    if (item != null && item.getId() != null) {
                        uniqueById.putIfAbsent(item.getId(), item);
                    }
                }
            } catch (Exception ex) {
                log.warn("Could not fetch course check statistics for status '{}': {}", status, ex.getMessage());
            }
        }
        return new ArrayList<>(uniqueById.values());
    }

    private List<CourseCheckStatisticsItem> fetchCoursesForStatus(String status, UserRunInfo userRunInfo) {
        String url = String.format(apiUrl(COURSE_CHECK_STATS_PATH), status);
        CourseCheckStatisticsItem[] items = performRequest(url, userRunInfo, CourseCheckStatisticsItem[].class);
        return items != null ? Arrays.asList(items) : Collections.emptyList();
    }

    private boolean isDiplomaCourse(CourseCheckStatisticsItem course) {
        if (course.getIsDiploma() != null) {
            return course.getIsDiploma();
        }
        if (course.getName() == null) {
            return false;
        }
        String lower = course.getName().toLowerCase();
        return lower.contains("итоговый") || lower.contains("диплом") || lower.contains("курсовая");
    }

    private Statistics collectStatisticsForCourses(List<CourseCheckStatisticsItem> courses, UserRunInfo userRunInfo,
                                                   GetStatsRequest getStatsRequest) {
        List<HomeworkResponse.Result> allResponses = new ArrayList<>();
        for (CourseCheckStatisticsItem course : courses) {
            allResponses.addAll(getAllHomeworksResponses(course.getId(), "wait", userRunInfo));
            allResponses.addAll(getAllHomeworksResponses(course.getId(), "fail", userRunInfo));
            allResponses.addAll(getAllHomeworksResponses(course.getId(), "done", userRunInfo));
        }

        var allIterations = allResponses.stream()
            .filter(r -> r.getUser() != null
                && userRunInfo.getLastName() != null
                && userRunInfo.getLastName().equals(r.getUser().getLastName()))
            .filter(r -> "accept".equals(r.getMessageType()) || "decline".equals(r.getMessageType()))
            .collect(Collectors.toList());

        var iterationsPerMonth = allIterations.stream()
            .sorted(Comparator.comparing(HomeworkResponse.Result::getCreatedAt))
            .collect(Collectors.groupingBy(t -> t.getCreatedAt().getYear() + " " + t.getCreatedAt().getMonth(),
                LinkedHashMap::new,
                Collectors.counting()));
        var iterationsPerMonthAccepted = allIterations.stream()
            .filter(r -> "accept".equals(r.getMessageType()))
            .sorted(Comparator.comparing(HomeworkResponse.Result::getCreatedAt))
            .collect(Collectors.groupingBy(t -> t.getCreatedAt().getYear() + " " + t.getCreatedAt().getMonth(),
                LinkedHashMap::new,
                Collectors.counting()));

        var dayOfWeekStats = allIterations.stream()
            .sorted(Comparator.comparing(HomeworkResponse.Result::getCreatedAt))
            .collect(Collectors.groupingBy(t -> t.getCreatedAt().getDayOfWeek(),
                LinkedHashMap::new,
                Collectors.counting()));

        var simpleDateFormat = DateTimeFormatter.ofPattern("dd.MM");
        var last15Days = LocalDate.now().minusDays(15).atStartOfDay().atZone(ZONE_OFFSET);
        var countPerDate = allIterations.stream()
            .filter(t -> t.getCreatedAt().isAfter(last15Days))
            .sorted(Comparator.comparing(HomeworkResponse.Result::getCreatedAt))
            .collect(Collectors.groupingBy(t -> t.getCreatedAt().format(simpleDateFormat),
                LinkedHashMap::new,
                Collectors.counting()));
        var countPerDateAccepted = allIterations.stream()
            .filter(f -> "accept".equals(f.getMessageType()))
            .filter(t -> t.getCreatedAt().isAfter(last15Days))
            .sorted(Comparator.comparing(HomeworkResponse.Result::getCreatedAt))
            .collect(Collectors.groupingBy(t -> t.getCreatedAt().format(simpleDateFormat),
                LinkedHashMap::new,
                Collectors.counting()));

        GetStatsResponse stats =
            performStatsRequest(apiUrl(STATS_PATH), userRunInfo, getStatsRequest, GetStatsResponse.class);

        return new Statistics(iterationsPerMonth, iterationsPerMonthAccepted, dayOfWeekStats, countPerDate,
            countPerDateAccepted, stats);
    }

    private List<HomeworkResponse.Result> getAllHomeworksResponses(String courseId, String worksStatus,
                                                                   UserRunInfo userRunInfo) {
        var dateUntil = userRunInfo.getDateUntil();
        List<AllWorksResponse.Result> allWorks = getHomeworks(courseId, worksStatus, userRunInfo, dateUntil);

        List<HomeworkResponse.Result> allResponses = new ArrayList<>();
        for (AllWorksResponse.Result work : allWorks) {
            var homework = performRequest(String.format(apiUrl(HOMEWORK_PATH), work.getId()), userRunInfo,
                HomeworkResponse.class);
            if (homework == null || homework.getResults() == null) {
                continue;
            }
            var firstHomeworks = filterCurrentMonth(homework, dateUntil);

            allResponses.addAll(firstHomeworks);
            if (firstHomeworks.size() == homework.getResults().size()) {
                while (StringUtils.hasText(homework.getNext())) {
                    homework = performRequest(homework.getNext(), userRunInfo, HomeworkResponse.class);
                    if (homework == null || homework.getResults() == null) {
                        break;
                    }
                    List<HomeworkResponse.Result> results = filterCurrentMonth(homework, dateUntil);
                    allResponses.addAll(results);

                    if (homework.getResults().size() != results.size()) {
                        break;
                    }
                }
            }
        }

        return allResponses;
    }

    private List<AllWorksResponse.Result> getHomeworks(String courseId, String worksStatus, UserRunInfo userRunInfo,
                                                       ZonedDateTime dateUntil) {
        var url = String.format(apiUrl(COURSE_PATH), courseId, worksStatus);

        var works = performRequest(url, userRunInfo, AllWorksResponse.class);
        if (works == null || works.getResults() == null) {
            return Collections.emptyList();
        }
        var filteredFirstPage = filterCurrentMonth(works, dateUntil);
        List<AllWorksResponse.Result> allWorks = new ArrayList<>(filteredFirstPage);
        if (filteredFirstPage.size() == works.getResults().size()) {
            while (StringUtils.hasText(works.getNext())) {
                works = performRequest(works.getNext(), userRunInfo, AllWorksResponse.class);
                if (works == null || works.getResults() == null) {
                    break;
                }
                List<AllWorksResponse.Result> results = filterCurrentMonth(works, dateUntil);
                allWorks.addAll(results);

                if (works.getResults().size() != results.size()) {
                    break;
                }
            }
        }
        return allWorks;
    }

    private List<HomeworkResponse.Result> filterCurrentMonth(HomeworkResponse homework, ZonedDateTime lastMonth) {
        return homework.getResults().stream()
            .filter(r -> r.getCreatedAt() != null && r.getCreatedAt().isAfter(lastMonth))
            .collect(Collectors.toList());
    }

    private List<AllWorksResponse.Result> filterCurrentMonth(AllWorksResponse exchange, ZonedDateTime lastMonth) {
        return exchange.getResults().stream()
            .filter(w -> w.getLastActiveAt() != null)
            .filter(w -> w.getLastActiveAt().isAfter(lastMonth))
            .collect(Collectors.toList());
    }

    private <T> T performRequest(String url, UserRunInfo userRunInfo, Class<T> responseClass) {
        try {
            return restTemplate.exchange(URLDecoder.decode(url, Charset.defaultCharset()),
                HttpMethod.GET, userRunInfo.getRequestEntity(), responseClass).getBody();
        } catch (Exception exception) {
            updateAuth(userRunInfo);
            return restTemplate.exchange(URLDecoder.decode(url, Charset.defaultCharset()),
                HttpMethod.GET, userRunInfo.getRequestEntity(), responseClass).getBody();
        }
    }

    private <T> T performStatsRequest(String url, UserRunInfo userRunInfo, GetStatsRequest request,
                                      Class<T> responseClass) {
        try {
            HttpEntity<String> requestEntity = userRunInfo.getRequestEntity();
            HttpEntity<GetStatsRequest> entity = new HttpEntity<>(request, requestEntity.getHeaders());

            return restTemplate.exchange(URLDecoder.decode(url, Charset.defaultCharset()),
                HttpMethod.POST, entity, responseClass).getBody();
        } catch (Exception exception) {
            updateAuth(userRunInfo);

            HttpEntity<String> requestEntity = userRunInfo.getRequestEntity();
            HttpEntity<GetStatsRequest> entity = new HttpEntity<>(request, requestEntity.getHeaders());
            return restTemplate.exchange(URLDecoder.decode(url, Charset.defaultCharset()),
                HttpMethod.POST, entity, responseClass).getBody();
        }
    }

    private void updateAuth(UserRunInfo userRunInfo) {
        var accessToken = userRunInfo.getAccessToken();

        var httpHeaders = new HttpHeaders();
        httpHeaders.set(authHeader, "Bearer " + accessToken);
        HttpEntity<String> entity = new HttpEntity<>(null, httpHeaders);
        userRunInfo.setRequestEntity(entity);
    }
}
