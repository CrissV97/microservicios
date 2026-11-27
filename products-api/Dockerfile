FROM node:22-alpine
WORKDIR /app
RUN apk add --no-cache python3 make g++
COPY package*.json .
RUN npm install --omit=dev
COPY server.js .
RUN mkdir -p /data
EXPOSE 8003
CMD ["npm","start"]
