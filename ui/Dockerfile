# UI front-end (Fase 9 / task 05, D-021/ADR-014): multi-stage.
# Stage 1 (node): npm ci + build (tsc + vite) -> dist/ estatico.
# Stage 2 (nginx): serve o dist/ + proxy /api/ -> http://gateway:8088/
# (remove o prefixo /api; o gateway e o service intra-cluster "gateway").
# Build: docker build -t estudo/ui:local ui/
FROM node:20-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:alpine
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/dist /usr/share/nginx/html
# Fase 11 / task 09: nginx non-root (UID 101). Dirs de cache/log/config gravaveis
# pelo usuario nginx; listen em 8080 (porta nao privilegiada) no nginx.conf.
# pid muda de /run/nginx.pid para /tmp (gravavel sem root).
RUN chown -R 101:101 /var/cache/nginx /var/log/nginx /etc/nginx \
    && sed -i 's|^pid .*|pid /tmp/nginx.pid;|' /etc/nginx/nginx.conf
# Porta 8080 (nao privilegiada) — o container roda como nao-root (task 09).
EXPOSE 8080