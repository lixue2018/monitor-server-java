FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY target/monitor-server-java-1.0.0.jar app.jar
EXPOSE 3001
ENV PORT=3001
ENTRYPOINT ["java", "-jar", "app.jar"]
