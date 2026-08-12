package com.srealm.contentstudio.api.controller;

import com.srealm.contentstudio.api.dto.CreateVideoProjectRequest;
import com.srealm.contentstudio.api.dto.ProjectTransitionSettingsRequest;
import com.srealm.contentstudio.api.dto.VideoProjectResponse;
import com.srealm.contentstudio.service.VideoProjectService;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/projects")
public class ProjectController {

  private final VideoProjectService projectService;

  public ProjectController(VideoProjectService projectService) {
    this.projectService = projectService;
  }

  @PostMapping
  public ResponseEntity<VideoProjectResponse> createProject(@Valid @RequestBody CreateVideoProjectRequest request) {
    return ResponseEntity.status(HttpStatus.CREATED).body(projectService.createProject(request));
  }

  @GetMapping
  public List<VideoProjectResponse> listProjects() {
    return projectService.listProjects();
  }

  @GetMapping("/{id}")
  public VideoProjectResponse getProject(@PathVariable Long id) {
    return projectService.getProject(id);
  }

  @PutMapping("/{id}/transitions")
  public VideoProjectResponse updateTransitions(
      @PathVariable Long id, @Valid @RequestBody ProjectTransitionSettingsRequest request) {
    return projectService.updateTransitions(id, request);
  }

  @DeleteMapping("/{id}")
  public ResponseEntity<Void> deleteProject(@PathVariable Long id) {
    projectService.deleteProject(id);
    return ResponseEntity.noContent().build();
  }
}
