package com.devops.platform.integration.jenkins.repository;

import com.devops.platform.integration.jenkins.entity.JenkinsBuild;
import com.devops.platform.integration.jenkins.enums.BuildStatus;
import org.springframework.data.mongodb.repository.MongoRepository;

import java.util.List;
import java.util.Optional;

public interface JenkinsBuildRepository extends MongoRepository<JenkinsBuild, String> {

    List<JenkinsBuild> findAllByUserIdOrderByCreatedAtDesc(String userId);

    Optional<JenkinsBuild> findByIdAndUserId(String id, String userId);

    List<JenkinsBuild> findByStatusIn(List<BuildStatus> statuses);
}