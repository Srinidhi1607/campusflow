FROM node:22-alpine AS frontend
WORKDIR /ui
COPY frontend/package*.json ./
RUN npm ci
COPY frontend/ ./
RUN npm run build

FROM maven:3.9-eclipse-temurin-17 AS backend
WORKDIR /app
COPY backend/pom.xml ./
RUN mvn -q dependency:go-offline -DexcludeScope=test
COPY backend/src/main ./src/main
COPY --from=frontend /ui/dist ./src/main/resources/static
RUN mvn -q -Dmaven.test.skip=true package

FROM eclipse-temurin:17-jre-alpine
RUN addgroup -S campusflow && adduser -S campusflow -G campusflow
WORKDIR /app
COPY --from=backend /app/target/campusflow-1.0.0.jar app.jar
USER campusflow
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=65 -XX:+UseSerialGC"
EXPOSE 8080
ENTRYPOINT ["java","-jar","app.jar"]
