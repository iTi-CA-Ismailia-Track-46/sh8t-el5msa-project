package com.sh8tel5msa.crud.apps.deployments;

import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeploymentRepository
    extends JpaRepository<Deployment, Integer>
{
    Optional<Deployment> findFirstByJobNameOrderByCreatedAtDesc(String jobName);
    Optional<Deployment> findFirstByAppIdAndAppUserUsernameOrderByCreatedAtDesc(
        Integer appId,
        String username
    );
    Optional<Deployment> findByIdAndAppIdAndAppUserUsername(
        Integer id,
        Integer appId,
        String username
    );
    Page<Deployment> findAllByAppIdAndAppUserUsername(
        Integer appId,
        String username,
        Pageable pageable
    );
}
