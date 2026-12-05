package com.utm.campushub.identity.user;

import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByMatricNo(String matricNo);
    boolean existsByMatricNo(String matricNo);
    boolean existsByEmail(String email);
}
