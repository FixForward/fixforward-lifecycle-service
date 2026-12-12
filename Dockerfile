FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --uid 10001 --create-home appuser
COPY --chown=appuser:appuser target/fixforward-lifecycle-service-0.0.1-SNAPSHOT.jar app.jar
USER appuser:appuser
EXPOSE 8087
ENTRYPOINT ["java","-jar","/app/app.jar"]
