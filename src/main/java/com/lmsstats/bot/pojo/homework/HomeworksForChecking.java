package com.lmsstats.bot.pojo.homework;

import java.time.Duration;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;

@AllArgsConstructor
@Getter
public class HomeworksForChecking {

    private final List<CourseForChecking> courses;

    public Collection<CourseForChecking> coursesSortByWait(Predicate<CourseForChecking> predicate) {
        return courses.stream()
            .sorted(Comparator.comparing(CourseForChecking::getWait))
            .filter(predicate)
            .collect(Collectors.toList());
    }

    public Collection<CourseForChecking> coursesSortByNearestDeadline(Predicate<CourseForChecking> predicate) {
        return courses.stream()
            .sorted(Comparator.comparing(CourseForChecking::getNearestDuration)
                .thenComparing(CourseForChecking::getWait))
            .filter(predicate)
            .collect(Collectors.toList());
    }

    @Builder
    @Getter
    public static class CourseForChecking {

        private final static String[] diplomaNames = {"диплом", "курсовая", "итоговый"};

        private final String id;
        private final String name;
        private final int danger;
        private final int wait;
        private final int fail;
        private final Boolean diploma;
        private List<Duration> durationsToNearestFail;

        public boolean hasDanger() {
            return danger > 0;
        }

        public boolean hasWait() {
            return wait > 0;
        }

        public boolean isDiploma() {
            if (diploma != null) {
                return diploma;
            }
            return name != null && Arrays.stream(diplomaNames)
                .anyMatch(n -> name.toLowerCase().contains(n));
        }

        public List<Duration> getDurationsToNearestFail(int amount) {
            return durationsToNearestFail.subList(0, Math.min(amount, durationsToNearestFail.size()));
        }

        public Duration getNearestDuration() {
            return durationsToNearestFail.stream().findFirst().orElse(Duration.ZERO);
        }

        public void setDurationsToNearestFail(List<Duration> durationsToNearestFail) {
            this.durationsToNearestFail =
                durationsToNearestFail != null ? durationsToNearestFail : Collections.emptyList();
        }

        public boolean hasDurationNearestFail() {
            return !durationsToNearestFail.isEmpty();
        }
    }
}
