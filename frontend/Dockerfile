ARG NGINX_BASE=nginx:1.30.7-alpine@sha256:caf4e1e032a20f9c3c5e28fc7f25ffd768ad8677b4975c54193075997b3a97e3
FROM ${NGINX_BASE}
ENV ONTOAXIS_BACKEND_UPSTREAM=http://backend:8080
ENV NGINX_ENVSUBST_FILTER=ONTOAXIS_BACKEND_UPSTREAM
COPY deploy/nginx.conf /etc/nginx/nginx.conf
COPY deploy/default.conf.template /etc/nginx/templates/default.conf.template
COPY apps/ontoaxis-web/dist/ /usr/share/nginx/html/
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --retries=3 CMD wget -q -O /dev/null http://127.0.0.1:8080/healthz || exit 1
