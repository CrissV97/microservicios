FROM golang:1.23-alpine AS build
WORKDIR /app
COPY go.mod go.sum ./
RUN go mod download
COPY main.go .
RUN CGO_ENABLED=0 go build -o orders-api .
FROM alpine:3.21
WORKDIR /app
COPY --from=build /app/orders-api .
RUN mkdir -p /data
EXPOSE 8002
CMD ["./orders-api"]
