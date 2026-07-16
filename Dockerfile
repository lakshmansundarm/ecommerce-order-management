# --- Stage 1: Build the application using Maven ---
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app

# Copy Maven wrapper and pom.xml first (better Docker layer caching —
# dependencies only re-download if pom.xml actually changes)
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .
RUN chmod +x mvnw
RUN ./mvnw dependency:go-offline -B

# Now copy the actual source code and build the jar
COPY src src
RUN ./mvnw clean package -DskipTests -B

# --- Stage 2: Run the built jar in a lightweight image ---
FROM eclipse-temurin:17-jre
WORKDIR /app

# Copy only the built jar from the previous stage — keeps the final
# image small since it doesn't include Maven, source code, or build tools
COPY --from=build /app/target/*.jar app.jar

# Railway sets $PORT dynamically; Spring Boot reads it via server.port
# already configured in application.properties as ${PORT:8080}
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "app.jar"]