package com.lmsstats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;
import lombok.Data;

@Data
public final class HomeworksToCheckResponse {

    @JsonProperty("total_done")
    private int totalDone;
    @JsonProperty("total_fail")
    private int totalFail;
    @JsonProperty("total_wait")
    private int totalWait;
    @JsonProperty("total_danger")
    private int totalDanger;
    private List<CourseToCheck> courses;

    @Data
    public final static class CourseToCheck {

        private String id;
        private String name;
        private int danger;
        private int wait;
        private int fail;
        private int done;
    }


}