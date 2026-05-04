package apiErrors

import (
	"auth/utils"
	"net/http"
)

func UnAuthError(res http.ResponseWriter) {
	apiError := utils.APIResponse[any]{
		StatusCode: 401,
		Message:    "UnAuthorized",
	}
	utils.WriteJSON(res, apiError.StatusCode, apiError)
}

func ForbiddenError(res http.ResponseWriter) {
	apiError := utils.APIResponse[any]{
		StatusCode: 403,
		Message:    "Forbidden",
	}
	utils.WriteJSON(res, apiError.StatusCode, apiError)
}
