package com.lmsstats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

import java.time.ZonedDateTime;
import java.util.List;

@Data
public class HomeworkResponse {

    private String next;
    private List<Result> results;

    @Data
    public static class Result {
        @JsonProperty("created_at")
        private ZonedDateTime createdAt;

        @JsonProperty("message_type")
        private String messageType;

        private User user;
    }

    @Data
    public static class User {

        @JsonProperty("last_name")
        private String lastName;
    }
}
