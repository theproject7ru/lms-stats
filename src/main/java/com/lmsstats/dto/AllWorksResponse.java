package com.lmsstats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.ZonedDateTime;
import java.util.List;

@Data
public class AllWorksResponse {

    private String next;
    private List<Result> results;

    @Data
    @AllArgsConstructor
    @NoArgsConstructor
    public static class Result {
        public static final Result EMPTY = new Result("0", 0, "empty", "empty", ZonedDateTime.now().plusYears(10));
        private String id;
        private int iteration;
        private String status;
        @JsonProperty("check_status")
        private String checkStatus;

        @JsonProperty("last_active_at")
        private ZonedDateTime lastActiveAt;
    }
}
