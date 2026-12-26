FROM gcr.io/distroless/java21-debian13:nonroot
LABEL org.opencontainers.image.source="https://github.com/gscalbi/cantina"
WORKDIR /app
COPY server/build/container/lib/ /app/lib/
ENV CANTINA_PRODUCTION=true
USER 65532:65532
EXPOSE 8080
ENTRYPOINT ["/usr/bin/java", "-XX:-UsePerfData", "-cp", "/app/lib/*", "ar.com.cfbc.cantina.server.ApplicationKt"]
