package internals

import (
	"time"

	"github.com/golang-jwt/jwt/v5"
)

type JWTAuth struct {
	secret                 string
	refreshSecret          string
	aud                    string
	iss                    string
	accessExpireInMinutes  int
	refreshExpireInMinutes int
}

type TokenPair struct {
	RefreshToken      string    `json:"refreshToken"`
	RefreshExpireTime time.Time `json:"refreshTokenExpireTime"`
	AccessToken       string    `json:"accessToken"`
	AccessExpireTime  time.Time `json:"accessTokenExpireTime"`
}

type CustomClaims struct {
	UserName string `json:"userName"`
	jwt.RegisteredClaims
}
