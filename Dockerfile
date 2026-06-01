# Stage 1: Build the application using Maven and JDK 21
FROM maven:3.9.6-eclipse-temurin-21-alpine AS build
WORKDIR /app

# Copy pom.xml and cache dependencies in Docker layers
COPY pom.xml .
RUN mvn dependency:go-offline -B

# Copy source code and build the production jar
COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Minimal runtime image using eclipse-temurin JRE 21
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Copy packaged jar from the build stage
COPY --from=build /app/target/resquegrid-backend-1.0.0-SNAPSHOT.jar app.jar

# Run the application under a secure non-root user
RUN addgroup -S resquegroup && adduser -S resqueuser -G resquegroup
RUN chown -R resqueuser:resquegroup /app
USER resqueuser

EXPOSE 8081

# Configure JVM properties for high concurrency and performance
ENTRYPOINT ["java", "-XX:+UseG1GC", "-jar", "app.jar"]
