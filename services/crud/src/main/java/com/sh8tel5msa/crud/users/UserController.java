package com.sh8tel5msa.crud.users;

import com.sh8tel5msa.crud.common.auth.UserContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Slf4j
@RestController
@RequestMapping(value = "/users", produces = MediaType.APPLICATION_JSON_VALUE)
@RequiredArgsConstructor
@Tag(name = "Users", description = "Management of API users")
public class UserController {

    private final UserService userService;
    private final UserContext userContext;

    @PostMapping
    @Operation(
        summary = "Get or Create current user",
        description = "Checks the existence of the currently logged-in user in db and creates it if it doesn't exist."
    )
    @ApiResponses(
        value = {
            @ApiResponse(
                responseCode = "200",
                description = "Successfully created / checked user"
            ),
            @ApiResponse(
                responseCode = "401",
                description = "Unauthorized",
                content = @Content
            ),
        }
    )
    public void getOrCreateUser() {
        log.atInfo()
            .setMessage("Fetching or creating user")
            .addKeyValue("action", "get_or_create_users")
            .addKeyValue("username", userContext.getUsername())
            .log();

        userService.getOrCreate(userContext.getUsername());
    }
}
