package com.sh8tel5msa.crud.common.kube;

import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.ExecWatch;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import lombok.RequiredArgsConstructor;
import org.apache.commons.io.output.ByteArrayOutputStream;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class KubeService {

    private final KubernetesClient kubernetesClient;

    public void createMysqlDatabase(
        String dbName,
        String dbUsername,
        String dbPassword
    ) {
        if (
            !dbName.matches("^[a-zA-Z0-9_]+$") ||
            !dbUsername.matches("^[a-zA-Z0-9_]+$")
        ) {
            throw new IllegalArgumentException(
                "Invalid database name or username format."
            );
        }

        var pod = kubernetesClient
            .pods()
            .inNamespace("databases")
            .withName("mysql-db-0");

        var secret = kubernetesClient
            .secrets()
            .inNamespace("databases")
            .withName("mysql-db-secret");

        var password = new String(
            Base64.getDecoder().decode(
                secret.get().getData().get("MYSQL_ROOT_PASSWORD")
            ),
            StandardCharsets.UTF_8
        );

        String command = String.format(
            "mysql -u root -p\"%s\" -e " +
                "\"CREATE DATABASE %s; CREATE USER '%s'@'%%' IDENTIFIED BY '%s'; GRANT ALL PRIVILEGES ON %s.* TO '%s'@'%%';\"",
            password,
            dbName,
            dbUsername,
            dbPassword,
            dbName,
            dbUsername
        );

        try (
            var out = new ByteArrayOutputStream();
            var err = new ByteArrayOutputStream();
            ExecWatch watch = pod
                .writingOutput(out)
                .writingError(err)
                .exec("sh", "-c", command)
        ) {
            watch.exitCode().join();

            String errors = err.toString(Charset.defaultCharset());
            if (!errors.isEmpty()) {
                System.err.println("Database creation error: " + errors);
            }
        } catch (Exception e) {
            throw new RuntimeException(
                "Failed to execute database creation inside the pod",
                e
            );
        }
    }

    public void deleteMysqlDatabase(String dbName, String dbUsername) {
        if (
            !dbName.matches("^[a-zA-Z0-9_]+$") ||
            !dbUsername.matches("^[a-zA-Z0-9_]+$")
        ) {
            throw new IllegalArgumentException(
                "Invalid database name or username format."
            );
        }

        var pod = kubernetesClient
            .pods()
            .inNamespace("databases")
            .withName("mysql-db-0");

        var secret = kubernetesClient
            .secrets()
            .inNamespace("databases")
            .withName("mysql-db-secret");

        String rootPassword = new String(
            Base64.getDecoder().decode(
                secret.get().getData().get("MYSQL_ROOT_PASSWORD")
            ),
            StandardCharsets.UTF_8
        );

        String command = String.format(
            "mysql -u root -p\"%s\" -e " +
                "\"DROP DATABASE IF EXISTS %s; DROP USER IF EXISTS '%s'@'%%';\"",
            rootPassword,
            dbName,
            dbUsername
        );

        try (
            var out = new ByteArrayOutputStream();
            var err = new ByteArrayOutputStream();
            ExecWatch watch = pod
                .writingOutput(out)
                .writingError(err)
                .exec("sh", "-c", command)
        ) {
            watch.exitCode().join();

            String errors = err.toString(Charset.defaultCharset());
            if (!errors.isEmpty()) {
                System.err.println("MySQL database deletion error: " + errors);
            }
        } catch (Exception e) {
            throw new RuntimeException(
                "Failed to execute MySQL database deletion inside the pod",
                e
            );
        }
    }

    public void createPostgresDatabase(
        String dbName,
        String dbUsername,
        String dbPassword
    ) {
        if (
            !dbName.matches("^[a-zA-Z0-9_]+$") ||
            !dbUsername.matches("^[a-zA-Z0-9_]+$")
        ) {
            throw new IllegalArgumentException(
                "Invalid database name or username format."
            );
        }

        var pod = kubernetesClient
            .pods()
            .inNamespace("databases")
            .withName("postgres-db-0");

        var secret = kubernetesClient
            .secrets()
            .inNamespace("databases")
            .withName("postgres-db-secret");

        var secretData = secret.get().getData();

        String adminUser = new String(
            Base64.getDecoder().decode(secretData.get("POSTGRES_USER")),
            StandardCharsets.UTF_8
        );
        String adminPassword = new String(
            Base64.getDecoder().decode(secretData.get("POSTGRES_PASSWORD")),
            StandardCharsets.UTF_8
        );

        String command = String.format(
            "export PGPASSWORD='%s'; " +
                "psql -U %s -d postgres -c \"CREATE DATABASE %s;\" " +
                "-c \"CREATE USER %s WITH PASSWORD '%s';\" " +
                "-c \"GRANT ALL PRIVILEGES ON DATABASE %s TO %s;\"",
            adminPassword,
            adminUser,
            dbName,
            dbUsername,
            dbPassword,
            dbName,
            dbUsername
        );

        try (
            var out = new ByteArrayOutputStream();
            var err = new ByteArrayOutputStream();
            ExecWatch watch = pod
                .writingOutput(out)
                .writingError(err)
                .exec("sh", "-c", command)
        ) {
            watch.exitCode().join();

            String errors = err.toString(Charset.defaultCharset());
            if (!errors.isEmpty()) {
                System.err.println("Database creation error: " + errors);
            }
        } catch (Exception e) {
            throw new RuntimeException(
                "Failed to execute database creation inside the pod",
                e
            );
        }
    }

    public void deletePostgresDatabase(String dbName, String dbUsername) {
        if (
            !dbName.matches("^[a-zA-Z0-9_]+$") ||
            !dbUsername.matches("^[a-zA-Z0-9_]+$")
        ) {
            throw new IllegalArgumentException(
                "Invalid database name or username format."
            );
        }

        var pod = kubernetesClient
            .pods()
            .inNamespace("databases")
            .withName("postgres-db-0");

        var secret = kubernetesClient
            .secrets()
            .inNamespace("databases")
            .withName("postgres-db-secret");

        var secretData = secret.get().getData();

        String adminUser = new String(
            Base64.getDecoder().decode(secretData.get("POSTGRES_USER")),
            StandardCharsets.UTF_8
        );
        String adminPassword = new String(
            Base64.getDecoder().decode(secretData.get("POSTGRES_PASSWORD")),
            StandardCharsets.UTF_8
        );

        String command = String.format(
            "export PGPASSWORD='%s'; " +
                "psql -U %s -d postgres -c \"DROP DATABASE IF EXISTS %s;\" " +
                "-c \"DROP USER IF EXISTS %s;\"",
            adminPassword,
            adminUser,
            dbName,
            dbUsername
        );

        try (
            var out = new ByteArrayOutputStream();
            var err = new ByteArrayOutputStream();
            ExecWatch watch = pod
                .writingOutput(out)
                .writingError(err)
                .exec("sh", "-c", command)
        ) {
            watch.exitCode().join();

            String errors = err.toString(Charset.defaultCharset());
            if (!errors.isEmpty()) {
                System.err.println(
                    "PostgreSQL database deletion error: " + errors
                );
            }
        } catch (Exception e) {
            throw new RuntimeException(
                "Failed to execute PostgreSQL database deletion inside the pod",
                e
            );
        }
    }
}
