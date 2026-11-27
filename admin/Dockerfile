# ===================================================================
# Kkumz Admin Nginx Web Server (Hybrid Multi-Stage)
# ===================================================================
FROM node:22.14-alpine AS builder
WORKDIR /app
RUN corepack enable && corepack prepare pnpm@9.12.1 --activate
COPY admin/ ./
RUN if [ ! -f dist/index.html ]; then \
      (pnpm install --frozen-lockfile || npm install --legacy-peer-deps) && \
      (pnpm run build || npm run build); \
    fi

FROM nginx:1.27-alpine
ENV TZ=Asia/Seoul
RUN echo 'server { \
    listen 80; \
    server_name _; \
    root /usr/share/nginx/html; \
    index index.html; \
    gzip on; \
    gzip_types text/plain text/css application/json application/javascript text/xml application/xml application/xml+rss text/javascript; \
    location /api/v1/kkumz/ { \
        proxy_pass http://kkumz-server:8080/api/v1/kkumz/; \
        proxy_set_header Host $host; \
        proxy_set_header X-Real-IP $remote_addr; \
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for; \
    } \
    location ^~ /assets/ { \
        try_files $uri =404; \
        add_header Cache-Control "public, max-age=31536000, immutable"; \
    } \
    location ^~ /js/ { \
        try_files $uri =404; \
        add_header Cache-Control "public, max-age=31536000, immutable"; \
    } \
    location = /_app.config.js { \
        try_files $uri =404; \
        add_header Cache-Control "no-store, no-cache, must-revalidate, proxy-revalidate, max-age=0" always; \
        add_header Pragma "no-cache" always; \
        add_header Expires "0" always; \
    } \
    location = /index.html { \
        add_header Cache-Control "no-store, no-cache, must-revalidate, proxy-revalidate, max-age=0" always; \
        add_header Pragma "no-cache" always; \
        add_header Expires "0" always; \
    } \
    location / { \
        try_files $uri $uri/ /index.html; \
    } \
}' > /etc/nginx/conf.d/default.conf

COPY --from=builder /app/dist /usr/share/nginx/html
RUN printf 'window.__PRODUCTION__KKUMZADMIN__CONF__={"VITE_GLOB_APP_TITLE":"꿈즈 Kkumz 관제 콘솔","VITE_GLOB_APP_SHORT_NAME":"KkumzAdmin","VITE_GLOB_API_URL":"/api","VITE_GLOB_DOMAIN_URL":"","VITE_GLOB_API_URL_PREFIX":""};Object.freeze(window.__PRODUCTION__KKUMZADMIN__CONF__);\n' > /usr/share/nginx/html/_app.config.js
EXPOSE 80
RUN sed -i "s|/run/nginx.pid|/tmp/nginx.pid|g; s|/var/run/nginx.pid|/tmp/nginx.pid|g" /etc/nginx/nginx.conf && \
    chown -R nginx:nginx /usr/share/nginx/html /var/cache/nginx /var/log/nginx /etc/nginx/conf.d /var/run
HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
    CMD wget -qO- http://127.0.0.1:80/ >/dev/null 2>&1 || exit 1
CMD ["nginx", "-g", "daemon off;"]
