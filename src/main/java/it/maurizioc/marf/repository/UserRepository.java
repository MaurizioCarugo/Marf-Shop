package it.maurizioc.marf.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import it.maurizioc.marf.model.User;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByGoogleId(String googleId);
}
