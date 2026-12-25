package com.lmsstats.bot.event;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class CollectStatisticsEvent {

    private Long chatId;
}
