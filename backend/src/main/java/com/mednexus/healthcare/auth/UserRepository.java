package com.mednexus.healthcare.auth;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface UserRepository extends JpaRepository<User, UUID> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<User> findByHospitalIdOrderByCreatedAtDesc(UUID hospitalId);
    Optional<User> findByPasswordResetToken(String token);

    @Query("SELECT u FROM User u JOIN u.roles r WHERE r.code IN :roleCodes ORDER BY u.createdAt DESC")
    List<User> findByRoleCodes(List<String> roleCodes);

    long countByHospitalId(UUID hospitalId);
}
