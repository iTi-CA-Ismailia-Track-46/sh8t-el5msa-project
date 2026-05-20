package com.sh8tel5msa.crud.apps.controller;

import com.sh8tel5msa.crud.apps.AppMapper;
import com.sh8tel5msa.crud.apps.AppService;
import com.sh8tel5msa.crud.apps.dto.EnvVarDto;
import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping("/apps/{appId}/env")
@RequiredArgsConstructor
public class AppEnvVarController {

    private final AppService appService;
    private final AppMapper appMapper;

    @GetMapping
    public List<EnvVarDto> getEnvVars(@PathVariable Integer appId) {
        log.atDebug()
            .setMessage("Fetching environment variables")
            .addKeyValue("action", "get_env_vars")
            .addKeyValue("app_id", appId)
            .log();
        var envVars = appService
            .getEnvVarsForApp(appId)
            .stream()
            .map(appMapper::toDto)
            .toList();
        log.atInfo()
            .setMessage("Fetched environment variables")
            .addKeyValue("action", "get_env_vars_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("count", envVars.size())
            .log();
        return envVars;
    }

    @PutMapping
    public void setEnvVar(
        @PathVariable Integer appId,
        @RequestBody @Valid EnvVarDto envVar
    ) {
        log.atInfo()
            .setMessage("Setting environment variable")
            .addKeyValue("action", "set_env_var")
            .addKeyValue("app_id", appId)
            .addKeyValue("key", envVar.name())
            .log();
        appService.addEnvVar(appId, appMapper.fromDto(envVar));
        log.atInfo()
            .setMessage("Set environment variable")
            .addKeyValue("action", "set_env_var_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("key", envVar.name())
            .log();
    }

    @DeleteMapping("/{key}")
    @ResponseStatus(code = HttpStatus.NO_CONTENT)
    public void deleteEnvVar(
        @PathVariable Integer appId,
        @PathVariable String key
    ) {
        log.atInfo()
            .setMessage("Deleting environment variable")
            .addKeyValue("action", "delete_env_var")
            .addKeyValue("app_id", appId)
            .addKeyValue("key", key)
            .log();
        appService.deleteEnvVar(appId, key);
        log.atInfo()
            .setMessage("Deleted environment variable")
            .addKeyValue("action", "delete_env_var_success")
            .addKeyValue("app_id", appId)
            .addKeyValue("key", key)
            .log();
    }
}
