package com.lmsstats.bot.pojo;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.time.DayOfWeek;
import java.util.Map;

@Data
@AllArgsConstructor
public class Statistics {
    private final Map<String, Long> iterationsPerMonth;
    private final Map<String, Long> iterationsPerMonthAccepted;
    private final Map<DayOfWeek, Long> dayOfWeekStats;
    private final Map<String, Long> countPerDate;
    private final Map<String, Long> countPerDateAccepted;
    private final GetStatsResponse platformStats;
}
