# syntax=docker/dockerfile:1
#
# CamelBee Generator image.
#
#   docker build -t camelbee-generator .
#   docker run --rm -p 8090:8090 camelbee-generator
#
# The archetype is cloned from GitHub (ARCHETYPE_REF, default: main). To build against a local
# checkout instead, override the "archetype" stage with a named build context:
#
#   docker build --build-context archetype=../camelbee-archetype -t camelbee-generator .
#
# ARCHETYPE_VERSION must match the <version> in the archetype's pom.xml. The warm-up step below
# fails the build if it does not, so a mismatch never ships.

ARG ARCHETYPE_VERSION=4.2.0

# --- 1. Archetype sources --------------------------------------------------------------------
# Platform-independent stages run on the build machine's own architecture ($BUILDPLATFORM), so a
# multi-arch build only emulates the short runtime stage.
FROM --platform=$BUILDPLATFORM alpine/git:latest AS archetype-git
ARG ARCHETYPE_REF=main
RUN git clone --depth 1 --branch "${ARCHETYPE_REF}" https://github.com/camelbee/camelbee-archetype.git /src

FROM scratch AS archetype
COPY --from=archetype-git /src /

# --- 2. Build the generator (backend + UI) ---------------------------------------------------
FROM --platform=$BUILDPLATFORM maven:3.10-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY src src
RUN mvn -B -ntp package -DskipTests

# --- 3. Runtime ------------------------------------------------------------------------------
# Generation only expands templates (no compiling), so a JRE is enough. Maven is copied from the
# build stage instead of using the full maven image, which keeps the image several times smaller.
FROM eclipse-temurin:21-jre-alpine
ARG ARCHETYPE_VERSION
LABEL org.opencontainers.image.title="CamelBee Generator" \
      org.opencontainers.image.description="Web UI, REST API and MCP server that generates Apache Camel microservices (Quarkus / Spring Boot)" \
      org.opencontainers.image.source="https://github.com/camelbee/camelbee-generator" \
      org.opencontainers.image.url="https://github.com/camelbee/camelbee-generator" \
      org.opencontainers.image.licenses="Apache-2.0" \
      org.opencontainers.image.version="${ARCHETYPE_VERSION}"

# Maven's local repository for generations. It is filled at build time and must stay in the
# image: never mount a volume over it, or the archetype and the warmed plugins disappear.
ENV MAVEN_HOME=/opt/maven \
    CAMELBEE_M2=/opt/camelbee/m2 \
    PATH="/opt/maven/bin:${PATH}"

COPY --from=build /usr/share/maven /opt/maven

RUN adduser -S -D -u 10001 -h /home/camelbee camelbee \
    && mkdir -p /opt/camelbee "${CAMELBEE_M2}" \
    && chown -R camelbee /opt/camelbee
USER camelbee
WORKDIR /opt/camelbee

# Install the archetype into the image's Maven repository. The sources are bind-mounted for this
# step only (a COPY would leave them in a layer even after rm), and only pom.xml + src are used,
# so a local checkout's target/ or archetypeTest/ output never reaches the image.
RUN --mount=type=bind,from=archetype,target=/src \
    mkdir /tmp/camelbee-archetype \
    && cp -r /src/pom.xml /src/src /tmp/camelbee-archetype/ \
    && mvn -B -ntp -Dmaven.repo.local="${CAMELBEE_M2}" -f /tmp/camelbee-archetype/pom.xml \
      install -DskipTests -Darchetype.test.skip=true \
    && rm -rf /tmp/camelbee-archetype

# Warm the repository with Maven's own plugin closure by running one throwaway generation.
# archetype:generate only expands templates - it never resolves the generated project's
# dependencies - so this single run covers every framework / interface / backend combination,
# and the running container can generate without reaching a remote Maven repository.
RUN cd /tmp && mvn -B -ntp -Dmaven.repo.local="${CAMELBEE_M2}" archetype:generate \
      -DarchetypeGroupId=io.camelbee -DarchetypeArtifactId=camelbee-archetype \
      -DarchetypeVersion="${ARCHETYPE_VERSION}" \
      -DgroupId=warmup -DartifactId=warmup-service -Dversion=1.0.0-SNAPSHOT \
      -Dpackage=warmup.service -Dframework=QUARKUS -DserviceName=warmupService \
      -Dinterfaces=REST -DinterfacesDetails=JSON -DinterfacesOperations=CRO \
      -Dbackends=MOCK -DbackendsDetails=MOCK -DbackendsOperations=CRO \
      -DaiTools=all -Dpipelines=none -Ddeployment=none -DinteractiveMode=false \
    && rm -rf /tmp/warmup-service

COPY --from=build --chown=camelbee /build/target/quarkus-app /opt/camelbee/app

# Two JVMs share this container: the generator and the Maven build it forks per request.
# Cap both explicitly - percentage-based sizing lets the first starve the second.
ENV JAVA_OPTS="-Xms128m -Xmx512m" \
    MAVEN_OPTS="-Xmx1024m -XX:MaxMetaspaceSize=384m" \
    CAMELBEE_GENERATOR_MAVEN_COMMAND="mvn -ntp -Dmaven.repo.local=/opt/camelbee/m2" \
    CAMELBEE_GENERATOR_WORKSPACE_DIR=/tmp/camelbee-generator \
    CAMELBEE_GENERATOR_DEFAULT_VERSION=${ARCHETYPE_VERSION} \
    CAMELBEE_GENERATOR_SUPPORTED_VERSIONS=${ARCHETYPE_VERSION} \
    CAMELBEE_GENERATOR_CORS_ORIGINS=http://localhost:8090

EXPOSE 8090
HEALTHCHECK --interval=30s --timeout=5s --start-period=30s \
  CMD wget -q -O /dev/null http://localhost:8090/health || exit 1

ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -Dquarkus.http.host=0.0.0.0 -jar /opt/camelbee/app/quarkus-run.jar"]
