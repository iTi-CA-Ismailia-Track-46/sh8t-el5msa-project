package com.sh8tel5msa.crud.common.kube;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.common.errors.ResourceNotFoundException;
import io.fabric8.kubernetes.client.KubernetesClient;
import io.fabric8.kubernetes.client.dsl.base.ResourceDefinitionContext;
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

    public void patchDeploymentImageInCluster(String namespace, String deploymentName, String imageTag) {

        if (!checkIfAppExistsInCluster(namespace, deploymentName)) {
            throw new ResourceNotFoundException(App.class, deploymentName);
        }

        String imagePatch = "{\"spec\":{\"template\":{\"spec\":{\"containers\":[{\"name\":\"" + deploymentName + "\",\"image\":\"" + imageTag + "\"}]}}}}";
        kubernetesClient.apps().deployments().inNamespace(namespace)
        .withName(deploymentName).patch(imagePatch);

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
