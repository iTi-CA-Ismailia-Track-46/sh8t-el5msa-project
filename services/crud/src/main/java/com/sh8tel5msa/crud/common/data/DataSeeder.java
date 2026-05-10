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
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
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
            log.info("Mock data already exists. Skipping seeder.");
            return;
        }

        log.info("No mock data found. Seeding database with development entities...");

        // 1. Create User
        var user = new User();
        user.setUsername(mockUsername);
        userRepository.save(user);

        // 2. Create App
        var app = new App();
        app.setUser(user);
        app.setAppName("My Mock App");
        app.setRepoUrl("https://github.com/example/mock-repo");
        app.setBranch("main");
        app.setAppType(AppType.SERVER);
        app.setPort(3000);
        app.setStatus(AppStatus.RUNNING);
        app.setUrl("http://my-mock-app.app.iti");
        app.setCurrentImage("zot.registry.svc.cluster.local:5000/my-mock-app:latest");
        appRepository.save(app);

        // 3. Create Deployment
        var deployment = new Deployment();
        deployment.setApp(app);
        deployment.setJobName("my-mock-app-abcdef12");
        deployment.setStatus(BuildStatus.SUCCESS);
        deployment.setTriggeredBy(TriggerType.INITIAL);
        deployment.setCommitSha("a1b2c3d4e5f6a1b2c3d4e5f6a1b2c3d4e5f6a1b2");
        deployment.setImageTag("zot.registry.svc.cluster.local:5000/my-mock-app:latest");
        deploymentRepository.save(deployment);

        log.info("Successfully seeded database for user '{}'", mockUsername);
    }
}
