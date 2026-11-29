# --- Build: compile and package the Spring Boot jar ---
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app

# Maven wrapper and pom first, so dependencies are cached between builds
COPY mvnw pom.xml ./
COPY .mvn .mvn
# mvnw may be checked out with Windows line endings and without the executable bit
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src src
# Tests need an embedded PostgreSQL; run them in CI, not in the image build
RUN ./mvnw -B -q package -DskipTests && cp target/*.jar app.jar

# --- Run: JRE only ---
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 ledgiq
COPY --from=build /app/app.jar app.jar
USER ledgiq

# The app listens on $PORT (default 8090); Render sets PORT for you
ENV PORT=8090
EXPOSE 8090
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
