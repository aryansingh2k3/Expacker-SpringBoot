package com.expacker.dto.ai;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiConversationSummaryDto {
    private String id;
    private String title;
    private long messageCount;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
