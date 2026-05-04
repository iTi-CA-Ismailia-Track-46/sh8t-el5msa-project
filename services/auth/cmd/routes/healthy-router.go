package routers

import (
	"auth/utils"
	"fmt"
	"net/http"
	"time"
)

type HealthRouter struct {
	authURL string
	client  *http.Client
}

func NewHealthRouter(config *utils.Config) *HealthRouter {
	return &HealthRouter{
		authURL: config.AuthURL,
		client: &http.Client{
			Timeout: 5 * time.Second,
		},
	}
}

func (h *HealthRouter) HealthyRouteHandler(res http.ResponseWriter, req *http.Request) {

	apiRes := utils.APIResponse[any]{
		StatusCode: 200,
		Message:    "Service is up and healthy",
	}
	utils.WriteJSON(res, apiRes.StatusCode, apiRes)
}

func (h *HealthRouter) ReadyRouteHandler(res http.ResponseWriter, req *http.Request) {
	resp, err := h.client.Get(h.authURL)
	if err != nil {

		apiRes := utils.APIResponse[any]{
			StatusCode: 503,
			Message:    "Service is up but not ready: Cant reach the Auth URL",
		}
		utils.WriteJSON(res, apiRes.StatusCode, apiRes)

		return
	}
	defer resp.Body.Close()

	if resp.StatusCode < 200 || resp.StatusCode >= 300 {
		err := fmt.Sprintf("Service is up but not ready: Auth URL returned status %d", resp.StatusCode)
		apiRes := utils.APIResponse[any]{
			StatusCode: 503,
			Message:    err,
		}
		utils.WriteJSON(res, apiRes.StatusCode, apiRes)
		return
	}

	apiRes := utils.APIResponse[any]{
		StatusCode: 200,
		Message:    "Service is up and ready to serve",
	}
	utils.WriteJSON(res, apiRes.StatusCode, apiRes)
}
