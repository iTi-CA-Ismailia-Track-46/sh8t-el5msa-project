package com.sh8tel5msa.crud.databases;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface DatabaseRepository
    extends JpaRepository<DatabaseInstance, Integer>
{
    boolean existsByDbName(String dbName);

    Optional<DatabaseInstance> findByIdAndUserUsername(
        Integer id,
        String username
    );

    List<DatabaseInstance> findAllByUserUsername(String username);
}
