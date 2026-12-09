FROM node:22-alpine AS build
WORKDIR /app
COPY package.json package-lock.json* ./
RUN npm ci
COPY . .
RUN npm run build

FROM nginx:alpine
ENV BACKEND_URL=http://backend:8080
ENV NGINX_ENVSUBST_FILTER=^BACKEND_URL$
COPY nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=build /app/dist/tesla-fin-ai-frontend/browser /usr/share/nginx/html
EXPOSE 80
CMD ["/bin/sh", "-c", "case \"$BACKEND_URL\" in http://*|https://*) ;; *) export BACKEND_URL=\"http://$BACKEND_URL\";; esac; exec /docker-entrypoint.sh nginx -g 'daemon off;'"]
