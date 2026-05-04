package internals

import (
	"auth/utils"
	"errors"
	"fmt"
	log "log/slog"
	"net/http"
	"net/http/cookiejar"
	"net/url"
	"strings"
	"time"

	"github.com/PuerkitoBio/goquery"
)

var (
	AuthServerError             = errors.New("Can't reach the auth server")
	CredentialsAreNotValidError = errors.New("User name or password is wrong")
)

/**
* So Basically we will send POST to the ITI app auth service
* The auth service takes N inputs I will make them flexible from the config so
* the app can handle changes
* How we check if it success login or not?
* This is classic MVC APS.NET app where Login is a Form application so when it is success it will send us to specific
* success page otherwise wise will redirect us to the login page with likely an error in the URL query
 */
type AuthServiceConfig struct {
	LoginData      *utils.LoginData
	AuthURL        string
	AuthSuccessURL string
}
type AuthService struct {
	config *AuthServiceConfig
}

func NewAuthService(cfg *utils.Config) IAuthService {
	return &AuthService{
		config: &AuthServiceConfig{
			LoginData:      cfg.LoginData,
			AuthURL:        cfg.AuthURL,
			AuthSuccessURL: cfg.AuthSuccessURL,
		},
	}

}

func (a *AuthService) Login(dto *LoginDTO) error {
	httpClient := &http.Client{
		Timeout: 20 * time.Second,
		CheckRedirect: func(req *http.Request, via []*http.Request) error {
			return http.ErrUseLastResponse
		},
	}
	jar, _ := cookiejar.New(nil)
	httpClient.Jar = jar
	//userAgent := "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

	var err error
	var security *utils.SecurityLoginData = &a.config.LoginData.Security
	const maxRetries = 3
	for i := 0; i < maxRetries; i++ {
		security, err = a.getSecurityData(httpClient)
		if err == nil {
			break
		}
	}

	if err != nil {
		return AuthServerError
	}

	formData := url.Values{}
	fmt.Println(dto.UserName, dto.Password)
	formData.Add(a.config.LoginData.UserNameId, dto.UserName)
	formData.Add(a.config.LoginData.PasswordId, dto.Password)
	formData.Add(security.Button.Id, security.Button.Value)

	formData.Add(security.ViewState.Id, security.ViewState.Value)
	formData.Add(security.ViewStateGenerator.Id, security.ViewStateGenerator.Value)
	formData.Add(security.EventValidation.Id, security.EventValidation.Value)

	// it will ALWAYS return 200 cause it is MVC app the 302 is handled by the redirect http client
	resp, err := httpClient.PostForm(a.config.AuthURL, formData)
	// req, _ := http.NewRequest("POST", a.config.AuthURL, strings.NewReader(formData.Encode()))
	// req.Header.Set("Content-Type", "application/x-www-form-urlencoded")
	// req.Header.Set("Accept", "*/*")
	// req.Header.Set("Connection", "keep-alive")
	// req.Header.Set("User-Agent", userAgent)

	// cookies := a.httpClient.Jar.Cookies(req.URL)
	// for _, cookie := range cookies {
	// 	req.AddCookie(cookie)
	// }
	// resp, err := a.httpClient.Do(req)
	// someData, _ := httputil.DumpRequest(resp.Request, true)
	// fmt.Print(string(someData))

	if err != nil {
		log.Error(err.Error())
		return AuthServerError
	}
	defer resp.Body.Close()
	// html, _ := io.ReadAll(resp.Body)
	// fmt.Print(string(html))

	if resp.StatusCode >= 300 && resp.StatusCode <= 399 {
		location := resp.Header.Get("Location")
		if strings.Contains(a.config.AuthSuccessURL, location) {
			return nil
		}
	}
	return CredentialsAreNotValidError
}

// Get Security Data
// ASP send some security data with the request like __VIEWSTATE, __EVENTVALIDATION and others
// So we will get the initial login page get those values from the HTML (this is ASP MVC) t
func (a *AuthService) getSecurityData(httpClient *http.Client) (*utils.SecurityLoginData, error) {
	// Query the url
	res, err := httpClient.Get(a.config.AuthURL)
	if err != nil {
		log.Error(AuthServerError.Error(), "Error: ", err.Error())
		return nil, AuthServerError
	}
	defer res.Body.Close()
	if res.StatusCode != 200 {
		log.Error("Can't reach the auth server:", "Status code: ", res.StatusCode, "Status: ", res.Status)
		return nil, AuthServerError
	}
	// Parse the body
	doc, err := goquery.NewDocumentFromReader(res.Body)
	if err != nil {
		log.Error("Error at parse the body", "Error:", err.Error())

		return nil, AuthServerError
	}
	// Get each Id and value if not default to the default value
	security := a.config.LoginData.Security
	value, exists := doc.Find(fmt.Sprintf("#%s", a.config.LoginData.Security.ViewState.Id)).Attr("value")
	if exists {
		security.ViewState.Value = value
	}

	value, exists = doc.Find(fmt.Sprintf("#%s", a.config.LoginData.Security.ViewStateGenerator.Id)).Attr("value")
	if exists {
		security.ViewStateGenerator.Value = value
	}

	value, exists = doc.Find(fmt.Sprintf("#%s", a.config.LoginData.Security.EventValidation.Id)).Attr("value")
	if exists {
		security.EventValidation.Value = value
	}

	// return
	return &security, nil
}
