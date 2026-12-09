FROM bellsoft/liberica-runtime-container:jre-25-stream-musl
LABEL maintainer="LSEMA - UTP Azuero <lsema@utp.ac.pa>"
LABEL description="SASEIPBACK - Microservicios SASEIP / LSEMA sobre JettraServer Java 25"

RUN if command -v apk > /dev/null; then \
        apk add --no-cache curl ca-certificates tzdata && rm -rf /var/cache/apk/*; \
    fi

WORKDIR /app
RUN mkdir -p /app/data /app/config && chown -R 1000:1000 /app

COPY target/SASEIPBACK-*-uber.jar /app/app.jar
COPY src/main/resources/cluster.config /app/config/cluster.config
COPY src/main/resources/META-INF/microprofile-config.properties /app/config/microprofile-config.properties

ENV TZ=America/Panama \
    SERVER_PORT=8084 \
    JAVA_OPTS="--enable-preview --enable-native-access=ALL-UNNAMED -XX:+UnlockExperimentalVMOptions -XX:+UseCompactObjectHeaders -XX:+UseZGC -XX:+UseContainerSupport -Xms128m -Xmx512m"

EXPOSE 8084
HEALTHCHECK --interval=15s --timeout=3s --start-period=5s --retries=3 \
  CMD curl -f http://localhost:8084/health || exit 1

USER 1000:1000
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
