package com.expacker.dto.ai;

import lombok.*;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiChatResponse {
    private String conversationId;
    private String title;
    private String reply;
    private List<String> insights;
    private List<String> suggestions;
    private Map<String, Object> visualData;
    private boolean fallbackUsed;
    private LocalDateTime timestamp;
}
