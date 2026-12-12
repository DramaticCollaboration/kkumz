# ===================================================================
# Kkumz Web (사용자 포털 & AI 스튜디오) Nginx Web Server (Hybrid Multi-Stage)
# ===================================================================
FROM node:22.14-alpine AS builder
WORKDIR /app
RUN corepack enable && corepack prepare pnpm@9.12.1 --activate
COPY web/ ./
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
        proxy_ignore_client_abort on; \
        proxy_connect_timeout 30s; \
        proxy_send_timeout 180s; \
        proxy_read_timeout 180s; \
        proxy_set_header Host $host; \
        proxy_set_header X-Real-IP $remote_addr; \
        proxy_set_header X-Forwarded-For $proxy_add_x_forwarded_for; \
    } \
    location /media/ { \
        proxy_pass http://kkumz-minio:9000/kkumz-media/; \
        proxy_set_header Host $host; \
        expires 7d; \
        add_header Cache-Control "public, max-age=604800"; \
    } \
    location ^~ /assets/ { \
        try_files $uri =404; \
        add_header Cache-Control "public, max-age=31536000, immutable"; \
    } \
    location ^~ /images/ { \
        try_files $uri =404; \
        add_header Cache-Control "public, max-age=604800, immutable"; \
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
EXPOSE 80
RUN sed -i "s|/run/nginx.pid|/tmp/nginx.pid|g; s|/var/run/nginx.pid|/tmp/nginx.pid|g" /etc/nginx/nginx.conf && \
    chown -R nginx:nginx /usr/share/nginx/html /var/cache/nginx /var/log/nginx /etc/nginx/conf.d /var/run
HEALTHCHECK --interval=30s --timeout=3s --start-period=10s --retries=3 \
    CMD wget -qO- http://127.0.0.1:80/ >/dev/null 2>&1 || exit 1
CMD ["nginx", "-g", "daemon off;"]
