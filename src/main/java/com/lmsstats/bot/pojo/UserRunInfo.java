package com.lmsstats.bot.pojo;

import lombok.Data;
import org.springframework.http.HttpEntity;

import java.time.ZonedDateTime;

@Data
public class UserRunInfo {
    private String accessToken;
    private String lastName;
    private ZonedDateTime dateUntil;
    private HttpEntity<String> requestEntity;
}
