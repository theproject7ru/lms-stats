package com.lmsstats.bot.pojo;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class GetStatsResponse {

    private Totals totals;

    @Data
    public static class Totals {
        private int iterations;
        private int accepted;

        @JsonProperty("on_time_iterations")
        private int onTimeIterations;
    }
}
