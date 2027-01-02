# syntax=docker/dockerfile:1

# ---------- 1. aşama: derleme (JDK + Maven wrapper) ----------
FROM eclipse-temurin:21-jdk AS build
WORKDIR /workspace

# Önce sadece wrapper ve pom.xml kopyalanır: kaynak kod değişince bağımlılık katmanı yeniden indirilmez.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
COPY scripts/fetch-maven.sh scripts/
RUN --mount=type=cache,target=/root/.m2 \
    scripts/fetch-maven.sh && ./mvnw -B -q dependency:go-offline

COPY src/ src/
# Testler imaj içinde çalıştırılmaz: CI'da imajdan önce Unit, Integration ve Selenium E2E işlerinde
# koşarlar (E2E için imajda Chrome da yoktur). Bu aşama sadece çalıştırılabilir jar'ı üretir.
RUN --mount=type=cache,target=/root/.m2 \
    ./mvnw -B -q package -DskipTests -Djacoco.skip=true \
    && cp target/cvlens-*.jar cvlens.jar \
    # Spring Boot katmanlarına ayır: kod değişince sadece küçük "application" katmanı değişir.
    && java -Djarmode=tools -jar cvlens.jar extract --layers --destination extracted

# ---------- 2. aşama: çalışma (sadece JRE) ----------
FROM eclipse-temurin:21-jre
WORKDIR /app

# Uygulama root olarak çalışmaz.
RUN groupadd --system cvlens && useradd --system --gid cvlens --create-home cvlens

COPY --from=build /workspace/extracted/dependencies/ ./
COPY --from=build /workspace/extracted/spring-boot-loader/ ./
COPY --from=build /workspace/extracted/snapshot-dependencies/ ./
COPY --from=build /workspace/extracted/application/ ./

USER cvlens
# Konteynerin içinde 8080; application.properties'teki yerel port (8090) burada geçerli değildir.
ENV SERVER_PORT=8080
EXPOSE 8080

# Geçmişteki analiz saatleri Türkiye saatiyle görünsün (varsayılan UTC). Değiştirmek için: docker run -e TZ=...
ENV TZ=Europe/Istanbul

# Konteynerin bellek sınırına göre heap ayarlanır.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=75"

# GEMINI_API_KEY imaja gömülmez; çalışırken ortam değişkeni olarak verilir (bkz. docker-compose.yml).
HEALTHCHECK --interval=10s --timeout=3s --start-period=40s --retries=3 \
    CMD curl -fsS http://127.0.0.1:8080/health || exit 1

ENTRYPOINT ["java", "-jar", "cvlens.jar"]
