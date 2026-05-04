package utils

import (
	log "log/slog"
	"os"
	"strconv"

	"github.com/joho/godotenv"
)

type LoginDataKey struct {
	Id    string
	Value string
}

// TODO Make this more flexible by convert this to array
type SecurityLoginData struct {
	ViewState          LoginDataKey
	ViewStateGenerator LoginDataKey
	EventValidation    LoginDataKey
	Button             LoginDataKey
}

type LoginData struct {
	UserNameId string
	PasswordId string
	Security   SecurityLoginData
}

type Config struct {
	Host                       string
	Port                       int
	AuthURL                    string
	AuthSuccessURL             string
	LoginData                  *LoginData
	JWTSecret                  string
	JWTAudience                string
	JWTIssuer                  string
	AccessTokenExpireInMinutes int
	RefreshTokenSecret         string
	RefreshExpireInMinutes     int
}

func NewConfig() *Config {
	if err := godotenv.Load(); err != nil {
		log.Warn("No .env file found, reading from environment variables")
	}
	return &Config{
		Host:                       getValue("HOST", "0.0.0.0"),
		Port:                       getValueAsInt("PORT", 8000),
		AuthURL:                    getValue("AUTH_URL", "https://apps.iti.gov.eg/ManagementSystem/intlogin.aspx"),
		AuthSuccessURL:             getValue("AUTH_SUCCESS_URL", "https://apps.iti.gov.eg/ManagementSystem/Student/CourseEval.aspx"),
		JWTSecret:                  getValue("JWT_SECRET", ""),
		JWTAudience:                getValue("JWT_AUDIENCE", ""),
		JWTIssuer:                  getValue("JWT_ISSUER", ""),
		RefreshTokenSecret:         getValue("REFRESH_TOKEN_SECRET", ""),
		AccessTokenExpireInMinutes: getValueAsInt("ACCESS_TOKEN_EXPIRE_IN_MINUTES", 15),
		RefreshExpireInMinutes:     getValueAsInt("REFRESH_EXPIRE_IN_MINUTES", 140),
		LoginData: &LoginData{
			UserNameId: getValue("LOGIN_DATA_USERNAME_ID", "txtUsername"),
			PasswordId: getValue("LOGIN_DATA_PASSWORD_ID", "txtpassword"),
			Security: SecurityLoginData{
				Button: LoginDataKey{
					Id:    getValue("LOGIN_DATA_BTN_ID", "btnlogin"),
					Value: getValue("LOGIN_DATA_BTN_VALUE", "Login"),
				},
				ViewState: LoginDataKey{
					Id:    getValue("LOGIN_DATA_VIEWSTATE_ID", "__VIEWSTATE"),
					Value: getValue("LOGIN_DATA_VIEWSTATE_VALUE", ""),
				},
				ViewStateGenerator: LoginDataKey{
					Id:    getValue("LOGIN_DATA_VIEWSTATE_GENERATOR_ID", "__VIEWSTATEGENERATOR"),
					Value: getValue("LOGIN_DATA_VIEWSTATE_GENERATOR_VALUE", ""),
				},
				EventValidation: LoginDataKey{
					Id:    getValue("LOGIN_DATA_EVENT_VALIDATION_ID", "__EVENTVALIDATION"),
					Value: getValue("LOGIN_DATA_EVENT_VALIDATION_VALUE", ""),
				},
			},
		},
	}
}

func getValue(key string, fallback string) string {
	value, exists := os.LookupEnv(key)
	if !exists && fallback != "" {
		return fallback
	}
	return value
}

func getValueAsInt(key string, fallback int) int {
	value, exists := os.LookupEnv(key)
	if !exists {
		return fallback
	}
	n, err := strconv.Atoi(value)
	if err != nil {
		return fallback
	}
	return n
}
