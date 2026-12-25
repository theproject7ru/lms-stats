package com.lmsstats.bot.pojo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;
import lombok.RequiredArgsConstructor;

@Data
@RequiredArgsConstructor
public class GetStatsRequest {

    @JsonProperty("course_type")
    private final String courseType;

    @JsonProperty("period")
    private final String period = "this_month";

    public static GetStatsRequest forDiploma() {
        return new GetStatsRequest("diploma");
    }

    public static GetStatsRequest forHomework() {
        return new GetStatsRequest("course");
    }
}
