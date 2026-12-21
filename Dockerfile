# The REST API (module bootstrap) as one container, for hosts that run Java through Docker,
# such as Render. Build and run it locally with:
#   docker build -t ronsm-api .
#   docker run -p 8080:8080 -e SPRING_DATASOURCE_URL=... -e SPRING_DATASOURCE_PASSWORD=... ronsm-api
#
# The host provides these as environment variables. Never write their values in this file:
#   SPRING_DATASOURCE_URL                  jdbc:postgresql://<host>/<database>?sslmode=require
#   SPRING_DATASOURCE_USERNAME
#   SPRING_DATASOURCE_PASSWORD
#   PLATFORM_SETUP_ADMINISTRATOR_CONTACT   the first administrator, created once (A-12)
#   PLATFORM_SETUP_ADMINISTRATOR_PASSWORD
#   PORT                                   set by the host; 8080 when absent
#   PLATFORM_STORAGE_ENDPOINT              file storage (A-37): https://<account>.r2.cloudflarestorage.com
#   PLATFORM_STORAGE_BUCKET                the R2 bucket, such as ronsm-content
#   PLATFORM_STORAGE_ACCESS_KEY            an R2 API token's access key id
#   PLATFORM_STORAGE_SECRET_KEY            and its secret; without these four, files answer 503

# 1. Build: Maven and the full JDK, used only to produce the jar.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY . .
# The tests need Docker to start their own PostgreSQL, which a build container does not have, so
# they run in GitHub Actions on every push (.github/workflows/tests.yml). maven.test.skip also skips
# compiling them.
RUN mvn --batch-mode --no-transfer-progress -Dmaven.test.skip=true --projects bootstrap --also-make package \
 && cp bootstrap/target/bootstrap-*.jar app.jar

# 2. Run: only the Java runtime and the jar, as a user without root rights.
FROM eclipse-temurin:21-jre
RUN groupadd --system app && useradd --system --gid app app
WORKDIR /app
COPY --from=build /build/app.jar app.jar
# The web app's screens, served at this address too (A-46): some networks cannot reach their usual host
COPY frontend/src site
ENV PLATFORM_WEB_FILES=/app/site
USER app
# Sized for a 512 MB container, the smallest that hosts such as Render and Cloud Run offer:
#   MaxRAMPercentage=70   the heap gets 70% of the container's memory; the rest is for the JVM itself
#   UseSerialGC           the garbage collector that needs the least memory and threads
#   Xss512k               smaller thread stacks
#   ExitOnOutOfMemoryError  restart cleanly instead of limping on
ENV JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC -Xss512k -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dserver.port=${PORT:-8080} -jar app.jar"]
