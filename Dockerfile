# syntax=docker/dockerfile:1
# Imagen de producción del backend (JVM), para arm64 (Oracle Ampere A1) y amd64 (Oracle E2.1.Micro).

# El .jar es igual en todas las arquitecturas: se compila una vez, en la del runner, y solo la imagen final es
# por arquitectura (así no hace falta emular Maven).
FROM --platform=$BUILDPLATFORM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 \
    mvn -B -ntp package -DskipTests -pl app -am

FROM eclipse-temurin:25-jre-noble
LABEL org.opencontainers.image.source="https://github.com/rbnicodev/aljawas-backend" \
      org.opencontainers.image.description="Backend de Aljawas"
RUN groupadd --system --gid 10001 aljawas && useradd --system --uid 10001 --gid aljawas --home /app aljawas \
    && mkdir -p /datos/adjuntos && chown -R aljawas:aljawas /datos
WORKDIR /app
COPY --from=build --chown=aljawas:aljawas /src/app/target/quarkus-app/ ./
USER aljawas
# Hora de España para todo: "hoy", plazos, cuotas, avisos y las fechas que guarda la BBDD (la conexión usa la zona de la JVM).
# Sin esto el contenedor va en UTC, una o dos horas por detrás.
ENV TZ=Europe/Madrid
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError" \
    ALJAWAS_ADJUNTOS_DIR=/datos/adjuntos \
    ALJAWAS_DETRAS_DE_PROXY=true \
    QUARKUS_HTTP_HOST=0.0.0.0
EXPOSE 8080
# Comprueba /q/health/ready sin curl ni wget (no vienen en la imagen)
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /q/health/ready HTTP/1.0\r\n\r\n" >&3 && grep -q "200 OK" <&3'
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar quarkus-run.jar"]
