package it.maurizioc.marf.repository;

import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

import it.maurizioc.marf.model.CommissionQueueLock;

public interface CommissionQueueLockRepository extends JpaRepository<CommissionQueueLock, Long> {

    @Modifying
    @Query(value = "insert ignore into commission_queue_lock (id) values (1)", nativeQuery = true)
    void ensureSingletonExists();

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select guard from CommissionQueueLock guard where guard.id = 1")
    Optional<CommissionQueueLock> findSingletonForUpdate();
}
