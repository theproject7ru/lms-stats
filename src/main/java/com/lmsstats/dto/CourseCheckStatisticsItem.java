package com.lmsstats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class CourseCheckStatisticsItem {

    private String id;
    private String name;
    private String slug;

    @JsonProperty("homeworks_count")
    private int homeworksCount;

    @JsonProperty("homeworks_count_danger")
    private int homeworksCountDanger;

    @JsonProperty("is_diploma")
    private Boolean isDiploma;
}
