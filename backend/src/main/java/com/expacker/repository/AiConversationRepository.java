package com.expacker.repository;

import com.expacker.entity.AiConversation;
import com.expacker.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AiConversationRepository extends JpaRepository<AiConversation, String> {

    List<AiConversation> findAllByUserOrderByUpdatedAtDesc(User user);

    Optional<AiConversation> findByIdAndUser(String id, User user);
}
