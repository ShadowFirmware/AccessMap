# ---------- Etapa 1: compilar y probar ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Primero solo el pom: las dependencias quedan en caché mientras no cambie.
COPY pom.xml .
# El servidor compartido tiene poca RAM y sin swap: Maven y las pruebas corren en un solo JVM acotado.
ENV MAVEN_OPTS="-Xmx400m -XX:+UseSerialGC -XX:TieredStopAtLevel=1"
RUN mvn -B -q dependency:go-offline

COPY src ./src
# Las pruebas corren aquí (H2 en memoria, sin internet). El pipeline falla si alguna no pasa.
ARG SKIP_TESTS=false
RUN mvn -B package -DforkCount=0 -DskipTests=${SKIP_TESTS}

# ---------- Etapa 2: imagen de ejecución ----------
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

RUN addgroup -S app && adduser -S app -G app
COPY --from=build /app/target/accessmap-backend-*.jar app.jar
USER app

ENV SPRING_PROFILES_ACTIVE=mysql \
    JAVA_OPTS="-XX:MaxRAMPercentage=70 -XX:+UseSerialGC"

# Solo se expone dentro de la red de Docker: el proxy inverso es el único que entra.
EXPOSE 8080

HEALTHCHECK --interval=30s --timeout=5s --start-period=90s --retries=5 \
  CMD wget -qO- http://localhost:8080/api/categories > /dev/null || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
