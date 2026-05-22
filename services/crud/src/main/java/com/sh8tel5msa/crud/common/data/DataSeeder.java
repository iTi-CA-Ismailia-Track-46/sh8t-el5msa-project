package com.sh8tel5msa.crud.common.data;

import com.sh8tel5msa.crud.apps.App;
import com.sh8tel5msa.crud.apps.AppRepository;
import com.sh8tel5msa.crud.apps.AppStatus;
import com.sh8tel5msa.crud.apps.AppType;
import com.sh8tel5msa.crud.apps.deployments.BuildStatus;
import com.sh8tel5msa.crud.apps.deployments.Deployment;
import com.sh8tel5msa.crud.apps.deployments.DeploymentRepository;
import com.sh8tel5msa.crud.apps.deployments.TriggerType;
import com.sh8tel5msa.crud.users.User;
import com.sh8tel5msa.crud.users.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
@Profile("dev")
@RequiredArgsConstructor
@Slf4j
public class DataSeeder implements CommandLineRunner {

    private final UserRepository userRepository;
    private final AppRepository appRepository;
    private final DeploymentRepository deploymentRepository;

    @Override
    @Transactional
    public void run(String... args) {
        String mockUsername = "MoCl48254";
        if (userRepository.findByUsername(mockUsername).isPresent()) {
            log.atInfo()
                .setMessage("Mock data already exists")
                .addKeyValue("action", "seed_data_skipped")
                .addKeyValue("username", mockUsername)
                .log();
            return;
        }

        log.atInfo()
            .setMessage("Seeding development data")
            .addKeyValue("action", "seed_data_started")
            .addKeyValue("username", mockUsername)
            .log();

        // 1. Create User
        var user = new User();
        user.setUsername(mockUsername);
        userRepository.save(user);

        // 2. Create Apps
        var serverApp = new App();
        serverApp.setUser(user);
        serverApp.setAppName("my-mock-server-app");
        serverApp.setRepoUrl("https://github.com/example/mock-server-repo");
        serverApp.setBranch("main");
        serverApp.setAppType(AppType.SERVER);
        serverApp.setPort(3000);
        serverApp.setStatus(AppStatus.RUNNING);
        serverApp.setUrl("http://my-mock-server-app.sh8t-el5msa.opik.net");
        serverApp.setCurrentSha("a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2");
        appRepository.save(serverApp);

        var staticApp = new App();
        staticApp.setUser(user);
        staticApp.setAppName("my-mock-static-app");
        staticApp.setRepoUrl("https://github.com/example/mock-static-repo");
        staticApp.setBranch("master");
        staticApp.setAppType(AppType.STATIC);
        staticApp.setBuildCommand("bun run build");
        staticApp.setOutDir("out");
        staticApp.setStatus(AppStatus.RUNNING);
        staticApp.setUrl("http://my-mock-static-app.sh8t-el5msa.opik.net");
        staticApp.setCurrentSha("a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2");
        appRepository.save(staticApp);

        // 3. Create Deployments
        for (int i = 0; i < 50; i++) {
            var deployment = new Deployment();
            deployment.setApp(serverApp);
            deployment.setJobName("my-mock-server-app-job-" + i);
            deployment.setStatus(
                i % 3 == 0 ? BuildStatus.FAILED : BuildStatus.SUCCESS
            );
            deployment.setTriggeredBy(
                i % 2 == 0 ? TriggerType.MANUAL : TriggerType.PUSH
            );
            deployment.setCommitSha(
                "sha" + i + "b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2"
            );
            deployment.setImageTag(
                "zot.registry.svc.cluster.local:5000/my-mock-app:v" + i
            );
            deployment.setCommitMessage("feat: new feature");
            deployment.setAuthorName("kofta999");
            deployment.setAuthorAvatarUrl("https://github.com/kofta999.png");
            deploymentRepository.save(deployment);
        }

        var staticDeployment = new Deployment();
        staticDeployment.setApp(staticApp);
        staticDeployment.setJobName("my-mock-static-app-abcdef12");
        staticDeployment.setStatus(BuildStatus.SUCCESS);
        staticDeployment.setTriggeredBy(TriggerType.INITIAL);
        staticDeployment.setCommitSha(
            "a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2"
        );
        staticDeployment.setImageTag(
            "zot.registry.svc.cluster.local:5000/my-mock-app:latest"
        );
        deploymentRepository.save(staticDeployment);

        log.atInfo()
            .setMessage("Seeded development data")
            .addKeyValue("action", "seed_data_completed")
            .addKeyValue("username", mockUsername)
            .log();
    }
}
