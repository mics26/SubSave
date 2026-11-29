FROM node:24-bookworm-slim AS frontend
WORKDIR /build
COPY package.json package-lock.json ./
RUN npm ci
COPY index.html vite.config.js ./
COPY src ./src
RUN npm run build

FROM eclipse-temurin:21-jdk-jammy AS backend
WORKDIR /build/backend
COPY backend/.mvn ./.mvn
COPY backend/mvnw backend/pom.xml ./
RUN sed -i 's/\r$//' mvnw && chmod +x mvnw
COPY backend/src ./src
COPY --from=frontend /build/dist ./src/main/resources/static
COPY database/migrations ./src/main/resources/db
RUN ./mvnw -B -DskipTests package

FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
ENV SPRING_PROFILES_ACTIVE=railway
COPY --from=backend /build/backend/target/subsave-0.1.0.jar ./subsave.jar
USER 10001
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=55.0", "-jar", "/app/subsave.jar"]
