FROM maven:3.9.9-eclipse-temurin-17 AS build
WORKDIR /app

COPY pom.xml .
COPY instasprite-shared/pom.xml       instasprite-shared/pom.xml
COPY instasprite-infra/pom.xml        instasprite-infra/pom.xml
COPY instasprite-auth/pom.xml         instasprite-auth/pom.xml
COPY instasprite-member/pom.xml       instasprite-member/pom.xml
COPY instasprite-feed/pom.xml         instasprite-feed/pom.xml
COPY instasprite-follow/pom.xml       instasprite-follow/pom.xml
COPY instasprite-hashtag/pom.xml      instasprite-hashtag/pom.xml
COPY instasprite-search/pom.xml       instasprite-search/pom.xml
COPY instasprite-notification/pom.xml instasprite-notification/pom.xml
COPY instasprite-app/pom.xml          instasprite-app/pom.xml

RUN mvn -B -q dependency:go-offline -pl instasprite-app -am

COPY instasprite-shared/src       instasprite-shared/src
COPY instasprite-infra/src        instasprite-infra/src
COPY instasprite-auth/src         instasprite-auth/src
COPY instasprite-member/src       instasprite-member/src
COPY instasprite-feed/src         instasprite-feed/src
COPY instasprite-follow/src       instasprite-follow/src
COPY instasprite-hashtag/src      instasprite-hashtag/src
COPY instasprite-search/src       instasprite-search/src
COPY instasprite-notification/src instasprite-notification/src
COPY instasprite-app/src          instasprite-app/src

RUN mvn -B -q -DskipTests package -pl instasprite-app -am

FROM eclipse-temurin:17-jre
WORKDIR /app

RUN mkdir -p /app/uploads

COPY --from=build /app/instasprite-app/target/instasprite-app-*.jar /app/app.jar

EXPOSE 8080

ENV SPRING_PROFILE=dev

HEALTHCHECK --interval=30s --timeout=10s --retries=3 --start-period=40s \
    CMD curl -f http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-jar", "-Dspring.profiles.active=${SPRING_PROFILE}", "/app/app.jar"]
