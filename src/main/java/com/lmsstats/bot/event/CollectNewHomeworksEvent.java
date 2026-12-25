package com.lmsstats.bot.event;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class CollectNewHomeworksEvent {

    private Long chatId;
}
