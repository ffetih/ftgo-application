ARG nodeVersion
ARG nginxVersion

FROM node:${nodeVersion} AS build
WORKDIR /web
COPY package.json package-lock.json ./
RUN npm ci --no-fund --no-audit
COPY . .
# no image when the types or the tests are wrong
RUN npm run check && npm test && npm run build

FROM nginx:${nginxVersion}
COPY nginx.conf /etc/nginx/conf.d/default.conf
COPY --from=build /web/dist /usr/share/nginx/html
