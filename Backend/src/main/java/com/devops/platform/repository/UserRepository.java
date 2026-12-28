package com.devops.platform.repository;

import com.devops.platform.entity.User;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.Optional;

public interface UserRepository extends MongoRepository<User, String> {

    Optional<User> findByEmailIgnoreCase(String email);

    Optional<User> findByGithubUsernameIgnoreCase(String githubUsername);

    boolean existsByEmailIgnoreCase(String email);
}