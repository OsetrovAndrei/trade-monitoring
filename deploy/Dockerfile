# One Dockerfile for all services: SERVICE = market | core-api | assistant | workers
FROM eclipse-temurin:21-jdk AS build
ARG SERVICE
WORKDIR /src
COPY . .
RUN ./gradlew --no-daemon -Ptm.skipAndroid=true :server:service-${SERVICE}:installDist

FROM eclipse-temurin:21-jre
ARG SERVICE
WORKDIR /app
COPY --from=build /src/server/service-${SERVICE}/build/install/service-${SERVICE}/ /app/
RUN ln -s /app/bin/service-${SERVICE} /app/bin/run
USER 10001
ENTRYPOINT ["/app/bin/run"]
