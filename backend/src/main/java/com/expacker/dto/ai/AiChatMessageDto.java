package com.expacker.dto.ai;

import lombok.*;

import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AiChatMessageDto {
    private Long id;
    private String role;
    private String message;
    private Map<String, Object> metadata;
    private LocalDateTime createdAt;
}
