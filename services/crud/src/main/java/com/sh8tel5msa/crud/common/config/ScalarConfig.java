package com.sh8tel5msa.crud.common.config;

import com.scalar.maven.webmvc.ScalarWebMvcController;
import com.scalar.maven.webmvc.SpringBootScalarProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
@EnableConfigurationProperties(SpringBootScalarProperties.class)
@ConditionalOnProperty(
    prefix = "scalar",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true
)
public class ScalarConfig {

    @Bean
    public ScalarWebMvcController scalarWebMvcController() {
        return new ScalarWebMvcController();
    }
}
