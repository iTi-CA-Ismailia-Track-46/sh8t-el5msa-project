package com.sh8tel5msa.crud.apps.deployments;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DeploymentRepository
    extends JpaRepository<Deployment, Integer>
{
    Optional<Deployment> findByJobName(String jobName);
    Optional<Deployment> findFirstByAppIdAndAppUserUsernameOrderByCreatedAtDesc(
        Integer appId,
        String username
    );
    List<Deployment> findAllByAppIdAndAppUserUsername(
        Integer appId,
        String username
    );
}
