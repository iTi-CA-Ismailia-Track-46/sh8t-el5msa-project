package com.sh8tel5msa.crud.databases;

import com.sh8tel5msa.crud.apps.appdatabase.AppDatabaseRepository;
import com.sh8tel5msa.crud.common.auth.UserContext;
import com.sh8tel5msa.crud.common.errors.ResourceAlreadyExistsException;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import com.sh8tel5msa.crud.common.logging.CorrelationIdContext;
import com.sh8tel5msa.crud.common.momiji.CreateDatabaseRequest;
import com.sh8tel5msa.crud.common.momiji.MomijiService;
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
    private final MomijiService momijiService;
    private final UserContext userContext;
    private final com.sh8tel5msa.crud.organizations.OrganizationRepository organizationRepository;
    private final com.sh8tel5msa.crud.organizations.OrganizationMemberRepository organizationMemberRepository;

    public DatabaseInstance createDatabase(
        DatabaseType dbType,
        String dbName
    ) {
        return createDatabase(dbType, dbName, null);
    }

    public DatabaseInstance createDatabase(
        DatabaseType dbType,
        String dbName,
        Integer organizationId
    ) {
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

        if (organizationId != null) {
            var org = organizationRepository
                .findByIdAndUserId(organizationId, user.getId())
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        com.sh8tel5msa.crud.organizations.Organization.class,
                        organizationId
                    )
                );
            db.setOrganization(org);
        }

        switch (dbType) {
            case MYSQL -> {
                // TODO: Move into a const
                db.setHost("mysql-db.databases.svc.cluster.local");
                db.setPort(3306);
            }
            case POSTGRES -> {
                db.setHost("postgres-db.databases.svc.cluster.local");
                db.setPort(5432);
            }
        }

        var request = new CreateDatabaseRequest(
            dbName,
            dbUsername,
            dbPassword,
            dbType
        );
        momijiService.createDatabase(
            CorrelationIdContext.getOrCreate(),
            request
        );

        return databaseRepository.save(db);
    }

    public void deleteDatabase(Integer id) {
        String username = userContext.getUsername();
        var db = databaseRepository
            .findByIdAndUserUsername(id, username)
            .or(() ->
                databaseRepository.findAccessibleByIdAndUsername(id, username)
            )
            .orElseThrow(() ->
                new ResourceNotFoundException(DatabaseInstance.class, id)
            );

        if (db.getOrganization() != null) {
            boolean isCreator =
                db.getUser() != null &&
                username.equals(db.getUser().getUsername());
            boolean isAdmin =
                organizationMemberRepository.existsByOrganization_IdAndUser_UsernameAndAdminTrue(
                    db.getOrganization().getId(),
                    username
                );
            if (!isCreator && !isAdmin) {
                throw new org.springframework.security.authorization.AuthorizationDeniedException(
                    "Only team admins or the database creator can delete team databases"
                );
            }
        }

        var isUsed = appDatabaseRepository.existsByDbId(id);

        if (isUsed) {
            throw new IllegalStateException(
                "Database is still connected to one or more applications. Please disconnect them first."
            );
        }

        momijiService.deleteDatabase(
            CorrelationIdContext.getOrCreate(),
            db.getDbName(),
            db.getUsername(),
            db.getDbType()
        );

        databaseRepository.deleteById(id);
    }

    public List<DatabaseInstance> getUserDatabases() {
        return getUserDatabases(null);
    }

    public List<DatabaseInstance> getUserDatabases(Integer organizationId) {
        if (organizationId != null) {
            User user = userService.getCurrentUser();
            organizationRepository
                .findByIdAndUserId(organizationId, user.getId())
                .orElseThrow(() ->
                    new ResourceNotFoundException(
                        com.sh8tel5msa.crud.organizations.Organization.class,
                        organizationId
                    )
                );
            return databaseRepository.findAllByOrganization_Id(organizationId);
        }
        return databaseRepository.findAllByUserUsernameAndOrganizationIsNull(
            userContext.getUsername()
        );
    }

    public DatabaseInstance getDatabase(Integer id) {
        String username = userContext.getUsername();
        return databaseRepository
            .findAccessibleByIdAndUsername(id, username)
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
