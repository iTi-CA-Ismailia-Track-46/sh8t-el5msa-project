package main

import (
	"auth/cmd/middlewares"
	routers "auth/cmd/routes"
	"auth/internals"
	"auth/utils"
	u "auth/utils"
	"net/http"

	"github.com/go-chi/chi/v5"
	"github.com/go-chi/chi/v5/middleware"
)

func handleNotFound(res http.ResponseWriter, req *http.Request) {
	apiError := utils.APIResponse[any]{
		StatusCode: 404,
		Message:    "Not found",
	}
	utils.WriteJSON(res, apiError.StatusCode, apiError)
}

func InitializeAPI(cfg *u.Config) *chi.Mux {
	router := chi.NewRouter()

	router.Use(middlewares.CorrelationIDMiddleware)
	router.Use(middlewares.StructuredLogger)
	router.Use(middleware.RealIP)
	router.Use(middleware.Recoverer)

	//Services
	tokenService := internals.NewJWTAuthenticator(cfg)
	authService := internals.NewAuthService(cfg)

	// middlewares
	authMiddleWare := middlewares.NewAuthMiddleware(tokenService)

	//Routers
	healRouter := routers.NewHealthRouter(cfg)
	authRouter := routers.NewAuthRouter(cfg, authService, tokenService)

	router.Route("/api/v1", func(r chi.Router) {
		r.Get("/healthy", healRouter.HealthyRouteHandler)
		r.Get("/ready", healRouter.ReadyRouteHandler)

		r.Route("/auth", func(r chi.Router) {
			r.Post("/", authRouter.LoginHandler)
			r.Post("/refresh", authRouter.RefreshToken)

			r.With(authMiddleWare.Authenticate).Get("/verify", authRouter.Verify)
		})
	})

	router.NotFound(handleNotFound)
	return router
}
