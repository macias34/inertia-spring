# syntax=docker/dockerfile:1
# Build from the root of the repository: docker build -f examples/gallery/Dockerfile -t gallery .

FROM node:24-bookworm-slim AS frontend
WORKDIR /repository/examples/gallery/frontend
COPY examples/gallery/frontend/package.json examples/gallery/frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY examples/gallery/frontend/ ./
# The pages show the Kotlin files of their controllers, so the frontend build reads them.
COPY examples/gallery/src/main/kotlin/ ../src/main/kotlin/
RUN npm run build && npm run build:ssr && npm prune --omit=dev

FROM eclipse-temurin:25-jdk AS app
WORKDIR /repository
COPY . .
COPY --from=frontend /repository/examples/gallery/frontend/dist/ examples/gallery/frontend/dist/
# auto-download=false: build with the JDK of this image, not one that Gradle would download.
RUN --mount=type=cache,target=/root/.gradle \
    ./gradlew :examples:gallery:bootJar --no-daemon -Porg.gradle.java.installations.auto-download=false \
    && java -Djarmode=tools -jar examples/gallery/build/libs/gallery-*-SNAPSHOT.jar extract --destination /app --application-filename gallery.jar

FROM eclipse-temurin:25-jre
COPY --from=frontend /usr/local/bin/node /usr/local/bin/node
WORKDIR /app
COPY --from=app /app/ ./
COPY --from=frontend /repository/examples/gallery/frontend/package.json frontend/
COPY --from=frontend /repository/examples/gallery/frontend/node_modules/ frontend/node_modules/
COPY --from=frontend /repository/examples/gallery/frontend/dist-ssr/ frontend/dist-ssr/
COPY examples/gallery/scripts/container.sh ./
# Together with Node this stays under 1 GiB. The AOT cache needs the same garbage collector in both runs.
ENV JAVA_OPTS="-XX:+UseSerialGC -Xmx384m"
# A training run up to the ready context writes gallery.aot, which makes later starts faster.
RUN java $JAVA_OPTS -XX:AOTCacheOutput=gallery.aot -Dspring.context.exit=onRefresh -jar gallery.jar
ENV INERTIA_SSR=true SERVER_FORWARD_HEADERS_STRATEGY=native NODE_ENV=production
RUN useradd --system gallery
USER gallery
EXPOSE 8080
CMD ["./container.sh"]
