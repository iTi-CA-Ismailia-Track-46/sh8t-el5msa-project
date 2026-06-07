package middlewares

import (
	log "log/slog"
	"net/http"
	"time"

	"github.com/go-chi/chi/v5/middleware"
)

func StructuredLogger(next http.Handler) http.Handler {
	return http.HandlerFunc(func(w http.ResponseWriter, r *http.Request) {
		start := time.Now()
		ww := middleware.NewWrapResponseWriter(w, r.ProtoMajor)

		defer func() {
			status := ww.Status()
			duration := time.Since(start)

			level := log.LevelInfo
			if status >= 500 {
				level = log.LevelError
			} else if status >= 400 {
				level = log.LevelWarn
			}

			log.Log(r.Context(), level, "Request completed",
				"method", r.Method,
				"path", r.URL.Path,
				"status", status,
				"duration", duration,
				"ip", r.RemoteAddr,
				"userAgent", r.UserAgent(),
				"correlationId", GetCorrelationID(r.Context()),
			)
		}()

		next.ServeHTTP(ww, r)
	})
}
