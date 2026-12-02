# syntax=docker/dockerfile:1
#
# Generic image for every Angular frontend: builds the app and serves it with nginx over HTTPS.
# Build context = repo root, e.g.:
#   docker build -f infra/docker/angular.Dockerfile \
#     --build-arg APP_PATH=parking/parking-frontend --build-arg APP_NAME=parking-frontend .
#
# The nginx config comes from infra/nginx/default.conf.template (values are filled from env vars at startup).

# node 24 ships npm 11 (npm 10.9.x fails to install Angular 21 dependencies)
FROM node:24-alpine AS build
ARG APP_PATH
WORKDIR /app
COPY ${APP_PATH}/package.json ${APP_PATH}/package-lock.json ./
RUN --mount=type=cache,target=/root/.npm npm ci --no-audit --no-fund
COPY ${APP_PATH}/ ./
RUN npx ng build --configuration production

FROM nginx:1.29-alpine
ARG APP_NAME
COPY --from=build /app/dist/${APP_NAME}/browser /usr/share/nginx/html
COPY infra/nginx/default.conf.template /etc/nginx/templates/default.conf.template
