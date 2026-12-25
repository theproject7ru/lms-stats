package com.lmsstats.dto;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Data;

@Data
public class CurrentUserResponse {

    @JsonProperty("last_name")
    private String lastName;
}
