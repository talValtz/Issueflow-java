package com.att.tdp.issueflow.repository;

import com.att.tdp.issueflow.model.entity.Project;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, String> {

    List<Project> findByDeletedFalse();

    Optional<Project> findByIdAndDeletedFalse(String id);

    List<Project> findByDeletedTrue();

    Optional<Project> findByIdAndDeletedTrue(String id);
}