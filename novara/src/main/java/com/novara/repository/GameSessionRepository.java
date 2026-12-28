package com.novara.repository;

import com.novara.entity.GameSession;
import org.springframework.data.repository.Repository;

import java.util.List;
import java.util.Optional;

public interface GameSessionRepository extends Repository<GameSession, Long> {
    GameSession save(GameSession entity);

    Optional<GameSession> findById(Long id);

    Optional<GameSession> findByIdAndStudentId(long id, long studentId);

    Optional<GameSession> findByStudentIdAndRequestKey(long studentId, String requestKey);

    List<GameSession> findByStudentIdAndStatusOrderByStartedAtDesc(long studentId, String status);
}
