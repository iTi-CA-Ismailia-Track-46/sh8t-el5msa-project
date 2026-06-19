FROM oven/bun:1.3-slim AS builder

WORKDIR /app

COPY package.json bun.lock ./
RUN bun install --frozen-lockfile

COPY . .
RUN bun build --compile --outfile server src/index.ts

FROM debian:bookworm-slim

WORKDIR /app

ENV NODE_ENV=production

RUN apt-get update && apt-get install -y \
    ca-certificates \
    curl \
  && \
  # 1. Kustomize (Using official installation script to avoid URL drift)
  curl -s "https://raw.githubusercontent.com/kubernetes-sigs/kustomize/master/hack/install_kustomize.sh" | bash \
  && mv kustomize /usr/local/bin/ \
  && \
  # 2. Kapp (Fixed repository URL to carvel-dev/kapp)
  curl -L "https://github.com/carvel-dev/kapp/releases/latest/download/kapp-linux-amd64" \
    -o /usr/local/bin/kapp \
  && chmod +x /usr/local/bin/kapp \
  && \
  # 3. Helm
  curl https://raw.githubusercontent.com/helm/helm/main/scripts/get-helm-3 | bash \
  && \
  # Cleanup
  apt-get remove -y curl && apt-get autoremove -y && rm -rf /var/lib/apt/lists/*

COPY --from=builder /app/server ./server

EXPOSE 3001

CMD ["./server"]
