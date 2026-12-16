# Stateless SimplePoint Push Relay container image (zero DB, env-only vendor credentials)
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY build/install/push-relay/ /app/
EXPOSE 8095
ENV PUSH_RELAY_PORT=8095
HEALTHCHECK --interval=30s --timeout=3s --start-period=10s \
  CMD wget -qO- http://127.0.0.1:8095/healthz || exit 1
ENTRYPOINT ["/app/bin/push-relay"]
