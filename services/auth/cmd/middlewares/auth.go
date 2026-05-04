package middlewares

import (
	apiErrors "auth/cmd/apiErrors"
	"auth/internals"
	"context"
	"net/http"
	"strings"
)

type contextKey string

const AuthCtxKey contextKey = "authKey"

type AuthMiddleware struct {
	tokenService *internals.JWTAuth
}

func NewAuthMiddleware(authenticator *internals.JWTAuth) *AuthMiddleware {
	return &AuthMiddleware{
		tokenService: authenticator,
	}
}

func (m *AuthMiddleware) Authenticate(next http.Handler) http.Handler {
	return http.HandlerFunc(func(res http.ResponseWriter, req *http.Request) {
		authHeader := req.Header.Get("Authorization")
		if authHeader == "" {
			apiErrors.UnAuthError(res)
			return
		}

		parts := strings.Split(authHeader, " ")
		if len(parts) != 2 || parts[0] != "Bearer" {
			apiErrors.UnAuthError(res)
			return
		}

		jwtToken, err := m.tokenService.ValidateAccessToken(parts[1])
		if err != nil || !jwtToken.Valid {
			apiErrors.UnAuthError(res)
			return
		}

		claims, ok := jwtToken.Claims.(*internals.CustomClaims)
		if !ok {
			apiErrors.UnAuthError(res)
			return
		}

		ctx := context.WithValue(req.Context(), AuthCtxKey, &internals.UserJwtDTO{
			UserName: claims.UserName,
		})

		next.ServeHTTP(res, req.WithContext(ctx))
	})
}

func UserFromContext(ctx context.Context) (*internals.UserJwtDTO, bool) {
	u, ok := ctx.Value(AuthCtxKey).(*internals.UserJwtDTO)
	return u, ok
}
