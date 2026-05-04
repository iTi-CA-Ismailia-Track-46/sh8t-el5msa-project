package internals

import (
	"auth/utils"
	"fmt"
	"time"

	"github.com/golang-jwt/jwt/v5"
)

func NewJWTAuthenticator(cfg *utils.Config) *JWTAuth {
	return &JWTAuth{
		secret:                 cfg.JWTSecret,
		aud:                    cfg.JWTAudience,
		iss:                    cfg.JWTIssuer,
		refreshSecret:          cfg.RefreshTokenSecret,
		accessExpireInMinutes:  cfg.AccessTokenExpireInMinutes,
		refreshExpireInMinutes: cfg.RefreshExpireInMinutes,
	}
}

func (a *JWTAuth) GenerateTokenPair(UserName string) (*TokenPair, error) {
	// 1. Create Access Token
	accessExpireTime := time.Now().Add(time.Duration(a.accessExpireInMinutes) * time.Minute)
	accessClaims := CustomClaims{
		UserName: UserName,
		RegisteredClaims: jwt.RegisteredClaims{
			ExpiresAt: jwt.NewNumericDate(accessExpireTime),
			Issuer:    a.iss,
			Audience:  jwt.ClaimStrings{a.aud},
			IssuedAt:  jwt.NewNumericDate(time.Now()),
		},
	}
	accessToken := jwt.NewWithClaims(jwt.SigningMethodHS256, accessClaims)
	accessTokenString, err := accessToken.SignedString([]byte(a.secret))
	if err != nil {
		return nil, err
	}

	// 2. Create Refresh Token
	refreshExpireTime := time.Now().Add(time.Duration(a.refreshExpireInMinutes) * time.Minute)
	refreshClaims := jwt.RegisteredClaims{
		Subject:   UserName,
		ExpiresAt: jwt.NewNumericDate(time.Now().Add(time.Duration(a.refreshExpireInMinutes) * time.Minute)),
		Issuer:    a.iss,
		Audience:  jwt.ClaimStrings{a.aud},
		IssuedAt:  jwt.NewNumericDate(time.Now()),
	}
	refreshToken := jwt.NewWithClaims(jwt.SigningMethodHS256, refreshClaims)
	refreshTokenString, err := refreshToken.SignedString([]byte(a.refreshSecret))
	if err != nil {
		return nil, err
	}

	return &TokenPair{
		RefreshToken:      refreshTokenString,
		AccessToken:       accessTokenString,
		RefreshExpireTime: refreshExpireTime,
		AccessExpireTime:  accessExpireTime,
	}, nil
}

func (a *JWTAuth) ValidateAccessToken(tokenString string) (*jwt.Token, error) {
	return jwt.ParseWithClaims(tokenString, &CustomClaims{}, a.jwtCallBack,
		jwt.WithExpirationRequired(),
		jwt.WithAudience(a.aud),
		jwt.WithIssuer(a.iss),
		jwt.WithValidMethods([]string{jwt.SigningMethodHS256.Name}),
	)
}

func (a *JWTAuth) ValidateRefreshToken(tokenString string) (*jwt.Token, error) {
	return jwt.ParseWithClaims(tokenString, &jwt.RegisteredClaims{}, a.jwtRefreshCallBack,
		jwt.WithExpirationRequired(),
		jwt.WithAudience(a.aud),
		jwt.WithIssuer(a.iss),
		jwt.WithValidMethods([]string{jwt.SigningMethodHS256.Name}),
	)
}

func (a *JWTAuth) jwtCallBack(t *jwt.Token) (any, error) {
	_, ok := t.Method.(*jwt.SigningMethodHMAC)
	if !ok {
		return nil, fmt.Errorf("unexpected signing method %v", t.Header["alg"])
	}
	return []byte(a.secret), nil
}

func (a *JWTAuth) jwtRefreshCallBack(t *jwt.Token) (any, error) {
	_, ok := t.Method.(*jwt.SigningMethodHMAC)
	if !ok {
		return nil, fmt.Errorf("unexpected signing method %v", t.Header["alg"])
	}
	return []byte(a.refreshSecret), nil
}
