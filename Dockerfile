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

# Parche de seguridad de glibc: la imagen base de Temurin tarda en reconstruirse y el escaneo Trivy del
# pipeline (falla con HIGH/CRITICAL) se pone en rojo por CVE ya corregidos en los repositorios de Ubuntu.
# Solo se actualizan estos paquetes (no un upgrade completo) para no cambiar el resto de la imagen.
RUN apt-get update \
    && apt-get install -y --no-install-recommends --only-upgrade libc6 libc-bin libc-gconv-modules-extra locales \
    && rm -rf /var/lib/apt/lists/*

# Usuario sin privilegios: si alguien vulnera la app no obtiene root en el contenedor.
RUN useradd --system --uid 10001 galileo
USER galileo

COPY --from=build /workspace/target/*.jar app.jar

# Puerto por defecto de la API (server.port = ${PORT:9090}); si se cambia PORT, ajustar el mapeo -p.
EXPOSE 9090
ENV SPRING_PROFILES_ACTIVE=prod
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
