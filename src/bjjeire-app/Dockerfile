FROM node:26-alpine AS build

WORKDIR /app

ENV HUSKY=0

COPY src/bjjeire-app/package.json src/bjjeire-app/package-lock.json ./
RUN npm ci

COPY src/bjjeire-app/ .

ARG NODE_ENV=production
ENV NODE_ENV=${NODE_ENV}

# Organisation name, logo and the other public settings come from /config.json at container start
# (ADR-0026). They are not build arguments.
RUN npm run build

FROM caddy:2.11.9-alpine
ARG APP_VERSION=dev
LABEL org.opencontainers.image.version="${APP_VERSION}"

RUN setcap -r /usr/bin/caddy || true

COPY Caddyfile /etc/caddy/Caddyfile
COPY --from=build /app/dist /srv
COPY tools/images/processed /srv/images
COPY src/bjjeire-app/docker-entrypoint.sh /docker-entrypoint.sh
RUN chmod 755 /docker-entrypoint.sh

EXPOSE 80

ENTRYPOINT ["/docker-entrypoint.sh"]
CMD ["caddy", "run", "--config", "/etc/caddy/Caddyfile", "--adapter", "caddyfile"]
