# syntax=docker/dockerfile:1

# ---------- build ----------
FROM node:26-alpine AS build
WORKDIR /app

COPY package.json package-lock.json ./
RUN npm ci

COPY . .
RUN npm run build

# ---------- runtime ----------
FROM nginx:1.31-alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist/opsmanager-web/browser /usr/share/nginx/html

EXPOSE 80
