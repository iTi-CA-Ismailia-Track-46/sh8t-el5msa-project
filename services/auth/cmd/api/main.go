package main

import (
	u "auth/utils"
	"fmt"
	log "log/slog"
	"net/http"
	"os"
	"os/signal"
	"syscall"
)

func main() {
	u.InitLogger()
	config := u.NewConfig()
	handlers := InitializeAPI(config)

	var startListen string = fmt.Sprintf("%s:%d", config.Host, config.Port)
	log.Info("Server starting", "address", startListen)

	err := http.ListenAndServe(startListen, handlers)
	if err != nil {
		log.Error("Server stopped unexpectedly", "error", err)
		os.Exit(1)
	}
	quit := make(chan os.Signal, 1)
	signal.Notify(quit, syscall.SIGINT, syscall.SIGTERM)
	<-quit
}
