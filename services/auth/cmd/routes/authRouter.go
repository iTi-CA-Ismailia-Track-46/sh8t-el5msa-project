package routers

import (
	"auth/cmd/apiErrors"
	middleware "auth/cmd/middlewares"
	"auth/internals"
	"auth/utils"
	"errors"
	log "log/slog"
	"net/http"
	"strings"
	"time"

	"github.com/golang-jwt/jwt/v5"
)

type AuthRouter struct {
	authService  internals.IAuthService
	tokenService *internals.JWTAuth
	SecureCookie bool
}

func NewAuthRouter(cfg *utils.Config, authService internals.IAuthService, tokenService *internals.JWTAuth) *AuthRouter {
	return &AuthRouter{
		authService:  authService,
		tokenService: tokenService,
	}
}

func (a *AuthRouter) LoginHandler(res http.ResponseWriter, req *http.Request) {
	var loginDTO internals.LoginDTO
	if err := utils.ReadJSON(res, req, &loginDTO); err != nil {
		apiError := utils.APIResponse[any]{
			StatusCode: 400,
			Message:    "Invalid request",
		}
		utils.WriteJSON(res, apiError.StatusCode, apiError)
		return
	}

	// I dont know username and password criteria so just make small protection
	loginDTO.UserName = strings.Trim(loginDTO.UserName, "")
	loginDTO.Password = strings.Trim(loginDTO.Password, "")

	if len(loginDTO.UserName) <= 4 || len(loginDTO.Password) <= 4 {
		apiError := utils.APIResponse[any]{
			StatusCode: 403,
			Message:    internals.CredentialsAreNotValidError.Error(),
		}
		log.Info("Login attempt failed", "User:", loginDTO.UserName)
		utils.WriteJSON(res, apiError.StatusCode, apiError)
		return
	}
	if err := a.authService.Login(&loginDTO); err != nil {
		if errors.Is(err, internals.CredentialsAreNotValidError) {
			apiError := utils.APIResponse[any]{
				StatusCode: 403,
				Message:    internals.CredentialsAreNotValidError.Error(),
			}
			log.Info("Login attempt failed", "User:", loginDTO.UserName)
			utils.WriteJSON(res, apiError.StatusCode, apiError)
			return
		}

		apiError := utils.APIResponse[any]{
			StatusCode: 500,
			Message:    internals.AuthServerError.Error(),
		}
		utils.WriteJSON(res, apiError.StatusCode, apiError)
		return
	}

	a.generateToken(loginDTO.UserName, res, "Login successful")
}

func (a *AuthRouter) RefreshToken(res http.ResponseWriter, req *http.Request) {
	var token string = ""
	cookie, err := req.Cookie("refresh_token")
	if err != nil {
		var dto internals.JwtRefreshDTO
		err := utils.ReadJSON(res, req, &dto)
		if err != nil {
			apiError := utils.APIResponse[any]{
				StatusCode: 400,
				Message:    "Enter valid refresh token",
			}
			utils.WriteJSON(res, apiError.StatusCode, apiError)
			return
		} else {
			token = dto.RefreshToken
		}
	} else {
		token = cookie.Value
	}

	refreshToken, err := a.tokenService.ValidateRefreshToken(token)
	if err != nil || !refreshToken.Valid {
		apiErrors.UnAuthError(res)
		return
	}

	claims, ok := refreshToken.Claims.(*jwt.RegisteredClaims)
	if !ok {
		apiErrors.UnAuthError(res)
		return
	}

	a.generateToken(claims.Subject, res, "Token was refreshed successfully")
}

func (a *AuthRouter) Verify(res http.ResponseWriter, req *http.Request) {
	user, ok := middleware.UserFromContext(req.Context())
	if !ok {
		apiErrors.ForbiddenError(res)
		return
	}
	apiError := utils.APIResponse[any]{
		StatusCode: 200,
		Message:    "Token is verified successfully",
		Data:       user,
	}
	utils.WriteJSON(res, apiError.StatusCode, apiError)
}

func (a *AuthRouter) generateToken(UserName string, res http.ResponseWriter, successMessage string) {
	tokens, err := a.tokenService.GenerateTokenPair(UserName)
	if err != nil {
		apiError := utils.APIResponse[any]{
			StatusCode: 500,
			Message:    "Error happened during generating jwt tokens",
		}
		utils.WriteJSON(res, apiError.StatusCode, apiError)
	}

	http.SetCookie(res, &http.Cookie{
		Name:     "refresh_token",
		Value:    tokens.RefreshToken,
		HttpOnly: true,
		Secure:   a.SecureCookie,
		Path:     "/api/v1/auth/refresh",
		MaxAge:   int(time.Until(tokens.RefreshExpireTime).Seconds()),
		SameSite: http.SameSiteStrictMode,
	})

	apiError := utils.APIResponse[any]{
		StatusCode: 200,
		Message:    successMessage,
		Data:       tokens,
	}
	utils.WriteJSON(res, apiError.StatusCode, apiError)
}
