package com.lmsstats.bot.pojo.homework;

import java.util.Collection;
import com.lmsstats.bot.pojo.homework.HomeworksForChecking.CourseForChecking;

public class DiplomaHomework implements Homework {

    private final HomeworksForChecking homeworksForChecking;

    public DiplomaHomework(HomeworksForChecking homeworksForChecking) {
        this.homeworksForChecking = homeworksForChecking;
    }

    @Override
    public String getStatisticString() {
        if (!hasAnyDiploma()) {
            return "";
        }

        Collection<CourseForChecking> diplomaHomeworks = homeworksForChecking
            .coursesSortByWait(h -> h.hasWait() && h.isDiploma());
        String diplomasLines = listOfCoursesToStatistics(diplomaHomeworks);

        return String.format("%nНа проверку дипломов: \uD83D\uDCD6 %d%n",
            diplomaHomeworks.stream().mapToLong(CourseForChecking::getWait).sum())
            + (diplomasLines.isEmpty() ? "Все дипломы проверены!\uD83D\uDC4D" + System.lineSeparator()
            : diplomasLines);
    }

    private boolean hasAnyDiploma() {
        return homeworksForChecking
            .getCourses()
            .stream()
            .anyMatch(CourseForChecking::isDiploma);
    }

    @Override
    public String singleLineStatistic(CourseForChecking course) {
        return String.format("`%2d` %s%n",
            course.getWait(),
            course.getName());
    }


}
