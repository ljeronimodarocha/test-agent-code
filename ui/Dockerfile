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
EXPOSE 80