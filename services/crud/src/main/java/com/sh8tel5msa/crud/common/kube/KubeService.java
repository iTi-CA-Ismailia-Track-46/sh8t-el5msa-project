package com.sh8tel5msa.crud.common.kube;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import io.fabric8.kubernetes.api.model.EnvVarBuilder;
import io.fabric8.kubernetes.api.model.apps.Deployment;
import io.fabric8.kubernetes.api.model.apps.DeploymentBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.ExecWatch;
import io.fabric8.kubernetes.client.dsl.base.PatchContext;
import io.fabric8.kubernetes.client.dsl.base.PatchType;
import io.fabric8.kubernetes.client.dsl.base.ResourceDefinitionContext;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.apache.commons.io.output.ByteArrayOutputStream;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class KubeService {

    private final KubernetesClient kubernetesClient;

    public boolean checkIfAppExistsInCluster(String namespace, String appName) {
        try {
            boolean deploymentExists =
                kubernetesClient
                    .apps()
                    .deployments()
                    .inNamespace(namespace)
                    .withName(appName)
                    .get() != null;

            boolean serviceExists =
                kubernetesClient
                    .services()
                    .inNamespace(namespace)
                    .withName(appName)
                    .get() != null;

            ResourceDefinitionContext routeContext =
                new ResourceDefinitionContext.Builder()
                    .withGroup("gateway.networking.k8s.io")
                    .withVersion("v1")
                    .withPlural("httproutes")
                    .withNamespaced(true)
                    .build();

            boolean routeExists =
                kubernetesClient
                    .genericKubernetesResources(routeContext)
                    .inNamespace(namespace)
                    .withName(appName)
                    .get() != null;

            return deploymentExists && serviceExists && routeExists;
        } catch (Exception e) {
            return false;
        }
    }

    public void patchDeploymentImageInCluster(
        String namespace,
        String deploymentName,
        String imageTag,
        List<com.sh8tel5msa.crud.apps.envvars.EnvVar> envVars
    ) {
        if (!checkIfAppExistsInCluster(namespace, deploymentName)) {
            throw new ResourceNotFoundException(App.class, deploymentName);
        }

        Deployment patch = new DeploymentBuilder()
            .withNewSpec()
            .withNewTemplate()
            .withNewSpec()
            .addNewContainer()
            .withName(deploymentName)
            .withImage(imageTag)
            .addAllToEnv(
                envVars
                    .stream()
                    .map(e ->
                        new EnvVarBuilder()
                            .withName(e.getName())
                            .withValue(e.getValue())
                            .build()
                    )
                    .toList()
            )
            .endContainer()
            .endSpec()
            .endTemplate()
            .endSpec()
            .build();

        PatchContext patchContext = new PatchContext.Builder()
            .withPatchType(PatchType.SERVER_SIDE_APPLY)
            // NOTE: Having 2 field managers results in a 409 from API server
            // so will use pipeline service's field manager name for now
            .withFieldManager("pipeline-service")
            .build();

        kubernetesClient
            .apps()
            .deployments()
            .inNamespace(namespace)
            .withName(deploymentName)
            .patch(patchContext, patch);
    }

    public void deleteAppFromCluster(String namespace, String appName) {
        if (!checkIfAppExistsInCluster(namespace, appName)) {
            throw new ResourceNotFoundException(App.class, appName);
        }
        kubernetesClient
            .apps()
            .deployments()
            .inNamespace(namespace)
            .withName(appName)
            .delete();

        kubernetesClient
            .services()
            .inNamespace(namespace)
            .withName(appName)
            .delete();

        ResourceDefinitionContext routeContext =
            new ResourceDefinitionContext.Builder()
                .withGroup("gateway.networking.k8s.io")
                .withVersion("v1")
                .withPlural("httproutes")
                .withNamespaced(true)
                .build();

        kubernetesClient
            .genericKubernetesResources(routeContext)
            .inNamespace(namespace)
            .withName(appName)
            .delete();


        ResourceDefinitionContext elastiServiceContext =
            new ResourceDefinitionContext.Builder()
                .withGroup("elasti.truefoundry.com")
                .withVersion("v1alpha1")
                .withPlural("elastiservices")
                .withNamespaced(true)
                .build();

        kubernetesClient
            .genericKubernetesResources(elastiServiceContext)
            .inNamespace(namespace)
            .withName(appName + "-elasti")
            .delete();
    }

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
