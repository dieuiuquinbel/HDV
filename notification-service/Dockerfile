FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /build
COPY pom.xml ./
COPY api-gateway/pom.xml api-gateway/
COPY user-service/pom.xml user-service/
COPY court-service/pom.xml court-service/
COPY booking-service/pom.xml booking-service/
COPY payment-service/pom.xml payment-service/
COPY notification-service/pom.xml notification-service/
COPY notification-service/src notification-service/src
RUN apk add --no-cache maven && mvn clean package -pl notification-service -am -DskipTests

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /build/notification-service/target/*.jar app.jar
ENV JAVA_OPTS="-Xmx256m"
EXPOSE 8085
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -Duser.timezone=UTC -jar app.jar"]
