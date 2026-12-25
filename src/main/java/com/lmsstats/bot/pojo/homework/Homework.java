package com.lmsstats.bot.pojo.homework;

import java.util.Collection;
import java.util.stream.Collectors;
import com.lmsstats.bot.pojo.homework.HomeworksForChecking.CourseForChecking;

public interface Homework {

    String getStatisticString();

    String singleLineStatistic(CourseForChecking course);

    default String listOfCoursesToStatistics(Collection<CourseForChecking> courses) {
        return courses.stream()
            .map(this::singleLineStatistic)
            .collect(Collectors.joining());
    }

}
