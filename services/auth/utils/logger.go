package utils

import (
	log "log/slog"
	"os"
)

func InitLogger() {
	logFormat := os.Getenv("LOG_FORMAT")
	logLevelStr := os.Getenv("LOG_LEVEL")

	var logLevel log.Level
	switch logLevelStr {
	case "debug":
		logLevel = log.LevelDebug
	case "warn":
		logLevel = log.LevelWarn
	case "error":
		logLevel = log.LevelError
	default:
		logLevel = log.LevelInfo
	}

	opts := &log.HandlerOptions{
		Level: logLevel,
	}

	var handler log.Handler
	if logFormat == "json" {
		handler = log.NewJSONHandler(os.Stdout, opts)
	} else {
		handler = log.NewTextHandler(os.Stdout, opts)
	}

	logger := log.New(handler)
	log.SetDefault(logger)
}
