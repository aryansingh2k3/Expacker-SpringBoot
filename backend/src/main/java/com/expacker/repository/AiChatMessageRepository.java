package com.expacker.repository;

import com.expacker.entity.AiChatMessage;
import com.expacker.entity.AiConversation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface AiChatMessageRepository extends JpaRepository<AiChatMessage, Long> {

    List<AiChatMessage> findAllByConversationOrderByCreatedAtAscIdAsc(AiConversation conversation);

    List<AiChatMessage> findTop12ByConversationOrderByCreatedAtDescIdDesc(AiConversation conversation);

    long countByConversation(AiConversation conversation);

    void deleteAllByConversation(AiConversation conversation);
}
