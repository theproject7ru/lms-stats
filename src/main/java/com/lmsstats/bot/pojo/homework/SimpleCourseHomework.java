package com.lmsstats.bot.pojo.homework;

import com.lmsstats.bot.pojo.homework.HomeworksForChecking.CourseForChecking;

import java.util.Collection;
import java.util.stream.Collectors;

public class SimpleCourseHomework implements Homework {


    private final static int hoursUntilAttentionIconShow = 2;
    private final static int maxDurationsToFails = 3;

    private final HomeworksForChecking homeworksForChecking;

    public SimpleCourseHomework(HomeworksForChecking homeworksForChecking) {
        this.homeworksForChecking = homeworksForChecking;
    }

    @Override
    public String getStatisticString() {
        Collection<CourseForChecking> simpleHomeworks = homeworksForChecking
            .coursesSortByNearestDeadline(h -> h.hasWait() && !h.isDiploma());

        String simpleCoursesLines = listOfCoursesToStatistics(simpleHomeworks);

        return String.format("по всем курсам: %d %nпросрочек: %s%d%n",
            simpleHomeworks.stream().mapToLong(CourseForChecking::getWait).sum(),
            simpleHomeworks.stream().anyMatch(CourseForChecking::hasDanger) ? "❗️" : "",
            simpleHomeworks.stream().mapToLong(CourseForChecking::getDanger).sum())
            + (simpleCoursesLines.isEmpty() ? "Все работы проверены!\uD83D\uDC4D" + System.lineSeparator()
            : simpleCoursesLines);
    }

    @Override
    public String singleLineStatistic(CourseForChecking course) {
        return String.format(" ▫️ %s%n `%2d /%2d` %s%n%n",
            course.getName(),
            course.getWait(),
            course.getDanger(),
            getDurationNearestFailString(course)
        );
    }

    private String getDurationNearestFailString(CourseForChecking course) {
        if (course.hasDurationNearestFail()) {
            return course.getDurationsToNearestFail(maxDurationsToFails)
                .stream()
                .map(this::formatDuration)
                .collect(Collectors.joining(" "));
        }

        return "";
    }

    private String formatDuration(java.time.Duration d) {
        return String.format("%s`%dч%dм`",
            d.toHoursPart() < hoursUntilAttentionIconShow ? "⚡️" : "▫️",
            d.toHoursPart(),
            d.toMinutesPart());
    }

}
