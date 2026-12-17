package com.mednexus.healthcare.token;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface TokenCounterRepository extends JpaRepository<TokenCounter, UUID> {

    Optional<TokenCounter> findByHospitalIdAndTargetTypeAndTargetIdAndTokenDate(
            UUID hospitalId, String targetType, UUID targetId, LocalDate tokenDate);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT tc FROM TokenCounter tc WHERE tc.hospitalId = :hospitalId AND tc.targetType = :targetType AND tc.targetId = :targetId AND tc.tokenDate = :tokenDate")
    Optional<TokenCounter> findLockedCounter(UUID hospitalId, String targetType, UUID targetId, LocalDate tokenDate);
}
