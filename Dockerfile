# 构建阶段
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# 复制Maven配置文件
COPY pom.xml .

# 下载依赖（利用Docker缓存层）
RUN mvn dependency:go-offline -B

# 复制源代码
COPY src ./src

# 构建应用
RUN mvn clean package -DskipTests

# 运行阶段
FROM eclipse-temurin:17-jre-alpine
WORKDIR /app

# 从构建阶段复制JAR文件
COPY --from=build /app/target/*.jar app.jar

# 创建存储目录
RUN mkdir -p /app/storage/designer

# 设置Docker环境变量，激活docker profile
ENV SPRING_PROFILES_ACTIVE=docker

# 暴露端口
EXPOSE 8089

# 启动应用
ENTRYPOINT ["java", "-jar", "app.jar"]
