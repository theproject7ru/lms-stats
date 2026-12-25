package com.lmsstats.bot.pojo;


import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.Map;

@Data
@AllArgsConstructor
public class NewHomeworks {

    private final Map<String, Integer> numberOfWorks;
}
