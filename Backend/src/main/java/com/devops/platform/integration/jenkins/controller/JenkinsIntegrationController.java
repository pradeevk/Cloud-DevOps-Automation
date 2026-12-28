package com.devops.platform.integration.jenkins.controller;

import com.devops.platform.integration.jenkins.dto.JenkinsBuildRequest;
import com.devops.platform.integration.jenkins.dto.JenkinsBuildResponse;
import com.devops.platform.integration.jenkins.entity.JenkinsBuild;
import com.devops.platform.integration.jenkins.service.JenkinsIntegrationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import tools.jackson.databind.JsonNode;

import java.util.List;

@RestController
@RequestMapping("/api/jenkins")
@RequiredArgsConstructor
public class JenkinsIntegrationController {

    private final JenkinsIntegrationService jenkinsIntegrationService;

    @PostMapping("/builds")
    public ResponseEntity<JenkinsBuildResponse> triggerBuild(
            @Valid @RequestBody JenkinsBuildRequest request
    ) {
        return ResponseEntity.accepted()
                .body(jenkinsIntegrationService.triggerBuild(request));
    }

    @GetMapping("/builds")
    public ResponseEntity<JsonNode> getBuildHistory() {
        return ResponseEntity.ok(
                jenkinsIntegrationService.getBuildHistory()
        );
    }

    @GetMapping("/builds/{buildNumber}")
    public ResponseEntity<JsonNode> getBuildDetails(
            @PathVariable int buildNumber
    ) {
        return ResponseEntity.ok(
                jenkinsIntegrationService.getBuildDetails(buildNumber)
        );
    }

    @GetMapping(
            value = "/builds/{buildNumber}/console",
            produces = MediaType.TEXT_PLAIN_VALUE
    )
    public ResponseEntity<String> getConsoleOutput(
            @PathVariable int buildNumber
    ) {
        return ResponseEntity.ok(
                jenkinsIntegrationService.getConsoleOutput(buildNumber)
        );
    }

    @PostMapping("/builds/{buildNumber}/stop")
    public ResponseEntity<String> stopBuild(
            @PathVariable int buildNumber
    ) {
        return ResponseEntity.ok(
                jenkinsIntegrationService.stopBuild(buildNumber)
        );
    }

    @GetMapping("/builds/history")
    public ResponseEntity<List<JenkinsBuild>> getMyBuildHistory() {
        return ResponseEntity.ok(
                jenkinsIntegrationService.getMyBuildHistory()
        );
    }

    @GetMapping("/builds/history/{id}")
    public ResponseEntity<JenkinsBuild> getMyBuildRecord(
            @PathVariable String id
    ) {
        return ResponseEntity.ok(
                jenkinsIntegrationService.getMyBuildRecord(id)
        );
    }

    @PostMapping("/builds/history/{id}/sync")
    public ResponseEntity<JenkinsBuild> synchronizeBuild(
            @PathVariable String id
    ) {
        return ResponseEntity.ok(
                jenkinsIntegrationService.synchronizeBuild(id)
        );
    }
}