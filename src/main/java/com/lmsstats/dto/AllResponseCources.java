package com.lmsstats.dto;

import lombok.Data;

import java.util.List;

@Data
public class AllResponseCources {

    private List<Courses> courses;

    @Data
    public static class Courses {
        private String id;
        private String name;
    }
}
