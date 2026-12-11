# Production Docker image for SACCO API using prebuilt target jar
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S sacco && adduser -S sacco -G sacco
USER sacco

COPY --chown=sacco:sacco target/*.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]