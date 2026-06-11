FROM oven/bun:1.3-slim AS builder

WORKDIR /app

COPY package.json bun.lock ./
RUN bun install --frozen-lockfile

COPY . .
RUN bun build --compile --outfile server src/index.ts

FROM debian:bookworm-slim

WORKDIR /app
ENV NODE_ENV=production
RUN apt-get update && apt-get install -y ca-certificates && rm -rf /var/lib/apt/lists/*

COPY --from=builder /app/server ./server

EXPOSE 3001

CMD ["./server"]
