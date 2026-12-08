# ---- Etapa 1: compilación ------------------------------------------------------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Primero solo lo necesario para resolver dependencias: Docker reutiliza esta capa
# en caché mientras el pom.xml no cambie, acelerando los builds del pipeline.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -q dependency:go-offline

COPY src/ src/
# Los tests se ejecutan en el pipeline de CI antes de construir la imagen.
RUN ./mvnw -B -q package -DskipTests

# ---- Etapa 2: imagen final (solo JRE, sin herramientas de build) ---------------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Usuario sin privilegios: si alguien vulnera la app no obtiene root en el contenedor.
RUN useradd --system --uid 10001 galileo
USER galileo

COPY --from=build /workspace/target/*.jar app.jar

# Puerto por defecto de la API (server.port = ${PORT:9090}); si se cambia PORT, ajustar el mapeo -p.
EXPOSE 9090
ENV SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
