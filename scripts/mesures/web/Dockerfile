# Image de mesure web reproductible RHConnect (Lighthouse + axe-core).
# Versions strictement figées pour assurer la comparabilité entre v0-baseline et v1-final.
FROM node:22.14.0-bookworm

ARG LIGHTHOUSE_VERSION=12.2.1

RUN apt-get update \
 && apt-get install -y --no-install-recommends \
      openjdk-17-jdk-headless maven chromium git curl jq ca-certificates \
 && rm -rf /var/lib/apt/lists/*

ENV PUPPETEER_SKIP_DOWNLOAD=true \
    PUPPETEER_EXECUTABLE_PATH=/usr/bin/chromium \
    CHROME_PATH=/usr/bin/chromium \
    JAVA_HOME=/usr/lib/jvm/java-17-openjdk-amd64

WORKDIR /opt/measure-web
COPY package.json /opt/measure-web/package.json
RUN npm install --no-audit --no-fund \
 && npm install -g "lighthouse@${LIGHTHOUSE_VERSION}"

COPY measure-web.mjs run-web-analysis.sh /opt/measure-web/
RUN chmod +x /opt/measure-web/run-web-analysis.sh \
 && git config --system --add safe.directory '*'

WORKDIR /work
ENTRYPOINT ["bash", "/opt/measure-web/run-web-analysis.sh"]
