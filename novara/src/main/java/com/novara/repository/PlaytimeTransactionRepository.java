package com.novara.repository;

import com.novara.entity.PlaytimeTransaction;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

import java.util.Optional;

public interface PlaytimeTransactionRepository extends Repository<PlaytimeTransaction, Long> {
    PlaytimeTransaction save(PlaytimeTransaction entity);

    Optional<PlaytimeTransaction> findById(Long id);

    Optional<PlaytimeTransaction> findByIdAndStudentId(long id, long studentId);

    Optional<PlaytimeTransaction> findByStudentIdAndRequestKey(long studentId, String requestKey);

    @Query("select coalesce(sum(t.secondsDelta), 0) from PlaytimeTransaction t where t.student.id = ?1")
    long balanceSeconds(long studentId);
}
