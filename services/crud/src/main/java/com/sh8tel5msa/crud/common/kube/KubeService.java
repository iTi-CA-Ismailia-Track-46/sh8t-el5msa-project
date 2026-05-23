package com.sh8tel5msa.crud.common.kube;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import io.fabric8.kubernetes.api.model.EnvVarBuilder;
import io.fabric8.kubernetes.api.model.apps.Deployment;
import io.fabric8.kubernetes.api.model.apps.DeploymentBuilder;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.base.PatchContext;
import io.fabric8.kubernetes.client.dsl.base.PatchType;
import io.fabric8.kubernetes.client.dsl.base.ResourceDefinitionContext;
import java.util.List;
import lombok.RequiredArgsConstructor;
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
    }
}
