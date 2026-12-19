package ru.seko0716.abac.blog.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.seko0716.abac.blog.domain.AppUser;

import java.util.Optional;

public interface UserRepository extends JpaRepository<AppUser, Long> {

    Optional<AppUser> findByUsername(String username);
}
