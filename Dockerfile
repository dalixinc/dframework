# The five App Decks' web versions, for a cloud host or any computer with a container service: one image, and
# DFRAMEWORK_APP_DECK says which one to run. It builds from a fresh copy of the repository. See docs/HOSTING.md.

# The pages.
FROM node:24-bookworm-slim AS pages
WORKDIR /src
COPY web/package.json web/package-lock.json web/
RUN cd web && npm ci --no-audit --no-fund
COPY . .
RUN cd web && npm run build

# The servers. Each one's folder gets its jars and its own page.
FROM eclipse-temurin:21-jdk AS servers
WORKDIR /src
COPY . .
COPY --from=pages /src/web/dist web/dist
RUN ./gradlew --no-daemon --no-configuration-cache \
      :dframework-tracker-web:installDist :dframework-dscribbler-web:installDist \
      :dframework-dvisualiser-web:installDist :dframework-dpaint-web:installDist \
      :dframework-office-web:installDist \
 && mkdir -p /app \
 && cp -r dframework-tracker-web/build/install/tracker-three-web /app/tracker-three \
 && cp -r dframework-dscribbler-web/build/install/dscribbler-web /app/dscribbler \
 && cp -r dframework-dvisualiser-web/build/install/dvisualiser-web /app/dvisualiser \
 && cp -r dframework-dpaint-web/build/install/dpaint-web /app/dpaint \
 && cp -r dframework-office-web/build/install/office-web /app/office \
 && rm -rf /app/*/bin

# What runs: Java, some fonts for DPaint's words, Office's documents and Tracker Three's reports, and the App Decks.
FROM eclipse-temurin:21-jre
RUN apt-get update \
 && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core fonts-liberation \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --uid 10001 --user-group --no-create-home --shell /usr/sbin/nologin appdeck \
 && mkdir /data && chown appdeck:appdeck /data
COPY --from=servers /app /app
COPY --chmod=755 container/start.sh /app/start.sh

# Running this image is choosing hosted mode. It still needs its web address, and an owner's name and password.
ENV DFRAMEWORK_HOSTED=yes DFRAMEWORK_DATA=/data DFRAMEWORK_MEMORY_MB=512 PORT=8080
EXPOSE 8080
USER appdeck
ENTRYPOINT ["/app/start.sh"]
