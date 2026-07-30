FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app
COPY pom.xml mvnw ./
COPY .mvn .mvn
RUN apk add --no-cache maven
RUN mvn dependency:go-offline -B
COPY src src
RUN mvn package -DskipTests -Pproduction -B
RUN jlink \
    --add-modules java.base,java.sql,java.naming,java.management,java.instrument,jdk.management,jdk.unsupported,java.desktop \
    --output /jre --strip-debug --no-man-pages --no-header-files --compress=2

FROM alpine:3.19 AS runtime
RUN apk add --no-cache ca-certificates tzdata libstdc++
ENV TZ=UTC
RUN addgroup -S appgroup && adduser -S appuser -G appgroup
COPY --from=builder /jre /jre
COPY --from=builder /app/target/*.jar /app/app.jar
RUN chown -R appuser:appgroup /app
USER appuser
EXPOSE 8080
ENV JAVA_OPTS="-XX:+UseZGC -XX:MaxRAMPercentage=75.0 -XX:+ZGenerational -Xlog:gc*:stdout:time,uptime,level,tags"
ENTRYPOINT ["sh", "-c", "/jre/bin/java $JAVA_OPTS --enable-preview -jar /app/app.jar"]
