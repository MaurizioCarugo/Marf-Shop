package it.maurizioc.marf.repository;

import java.util.List;
import java.util.Optional;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

import it.maurizioc.marf.model.AccountActionToken;
import it.maurizioc.marf.model.AccountActionTokenPurpose;

public interface AccountActionTokenRepository extends JpaRepository<AccountActionToken, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<AccountActionToken> findByTokenHashAndPurposeAndConsumedAtIsNull(
            String tokenHash,
            AccountActionTokenPurpose purpose);

    List<AccountActionToken> findByUser_IdAndPurposeAndConsumedAtIsNull(
            Long userId,
            AccountActionTokenPurpose purpose);

    Optional<AccountActionToken> findFirstByUser_IdAndPurposeOrderByCreatedAtDesc(
            Long userId,
            AccountActionTokenPurpose purpose);
}
