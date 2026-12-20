FROM node:22-alpine AS build
WORKDIR /app
COPY web/package.json web/package-lock.json ./web/
COPY shared ./shared
COPY web ./web
WORKDIR /app/web
RUN npm ci
RUN npm run build
RUN mkdir -p dist/words && cp -R /app/shared/words/*.txt dist/words/

FROM nginx:1.27-alpine
COPY web/nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /app/web/dist /usr/share/nginx/html
EXPOSE 80
