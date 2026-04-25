FROM swr.cn-north-4.myhuaweicloud.com/ddn-k8s/docker.io/maven:3.9-eclipse-temurin-17

WORKDIR /app

COPY target/ai-photo-booth-platform-0.0.1-SNAPSHOT.jar /app/app.jar

RUN mkdir -p /app/storage/designer

ENV SPRING_PROFILES_ACTIVE=docker

EXPOSE 8089

ENTRYPOINT ["java", "-jar", "/app/app.jar"]