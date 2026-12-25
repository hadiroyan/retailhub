FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json ./
RUN npm ci
COPY . .
# Empty: Nginx serves the pages and /api on the same address
ENV VITE_API_BASE_URL=""
RUN npm run build

FROM nginx:stable-alpine
COPY nginx/default.conf.template /etc/nginx/templates/default.conf.template
COPY --chmod=755 nginx/reload-certificate.sh /docker-entrypoint.d/90-reload-certificate.sh
COPY --from=build /app/dist /usr/share/nginx/html
