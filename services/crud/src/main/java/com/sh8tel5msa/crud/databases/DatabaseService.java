package com.sh8tel5msa.crud.databases;

import com.sh8tel5msa.crud.apps.appdatabase.AppDatabaseRepository;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExistsException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.common.kube.KubeService;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserService;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class DatabaseService {

    private final DatabaseRepository databaseRepository;
    private final AppDatabaseRepository appDatabaseRepository;
    private final UserService userService;
    private final KubeService kubeService;
    private final UserContext userContext;

    public DatabaseInstance createDatabase(DatabaseType dbType, String dbName) {
        if (databaseRepository.existsByDbName(dbName)) {
            throw new ResourceAlreadyExistsException(DatabaseInstance.class);
        }

        User user = userService.getCurrentUser();

        var db = new DatabaseInstance();

        db.setDbName(dbName);
        db.setDbType(dbType);

        var dbUsername = generateDbUsername(dbName);
        var dbPassword = generateDbPassword();

        db.setUsername(dbUsername);
        db.setPassword(dbPassword);

        db.setUser(user);

        switch (dbType) {
            case MYSQL -> {
                // TODO: Move into a const
                db.setHost("mysql-db.databases.svc.cluster.local");
                db.setPort(3306);

                kubeService.createMysqlDatabase(dbName, dbUsername, dbPassword);
            }
            case POSTGRES -> {
                db.setHost("postgres-db.databases.svc.cluster.local");
                db.setPort(5432);

                kubeService.createPostgresDatabase(
                    dbName,
                    dbUsername,
                    dbPassword
                );
            }
        }

        return databaseRepository.save(db);
    }

    public void deleteDatabase(Integer id) {
        var db = databaseRepository
            .findByIdAndUserUsername(id, userContext.getUsername())
            .orElseThrow(() ->
                new ResourceNotFoundException(DatabaseInstance.class, id)
            );

        var isUsed = appDatabaseRepository.existsByDbId(id);

        if (isUsed) {
            throw new IllegalStateException(
                "Database is still connected to one or more applications. Please disconnect them first."
            );
        }

        switch (db.getDbType()) {
            case MYSQL -> {
                kubeService.deleteMysqlDatabase(
                    db.getDbName(),
                    db.getUsername()
                );
            }
            case POSTGRES -> {
                kubeService.deletePostgresDatabase(
                    db.getDbName(),
                    db.getUsername()
                );
            }
        }

        databaseRepository.deleteById(id);
    }

    public List<DatabaseInstance> getUserDatabases() {
        return databaseRepository.findAllByUserUsername(
            userContext.getUsername()
        );
    }

    public DatabaseInstance getDatabase(Integer id) {
        return databaseRepository
            .findByIdAndUserUsername(id, userContext.getUsername())
            .orElseThrow(() ->
                new ResourceNotFoundException(DatabaseInstance.class, id)
            );
    }

    private String generateDbUsername(String dbName) {
        return "u_" + dbName;
    }

    private String generateDbPassword() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }
}
