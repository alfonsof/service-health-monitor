FROM maven:3.9-eclipse-temurin-25-alpine AS build
WORKDIR /workspace
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B clean package -DskipTests \
 && for f in /workspace/target/service-health-monitor-*.jar; do \
      case "$f" in *-plain.jar) ;; *) cp "$f" /tmp/app.jar ;; esac; \
    done \
 && test -f /tmp/app.jar

FROM eclipse-temurin:25-alpine
WORKDIR /app
RUN addgroup -S monitor && adduser -S monitor -G monitor
COPY --from=build /tmp/app.jar /app/app.jar
USER monitor
EXPOSE 8080
HEALTHCHECK --interval=30s --timeout=3s --start-period=20s \
  CMD wget -qO- http://localhost:8080/health || exit 1
ENTRYPOINT ["java", "-XX:+UseZGC", "-jar", "/app/app.jar"]
