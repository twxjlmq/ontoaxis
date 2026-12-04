ARG JAVA_BASE=eclipse-temurin:25-jre@sha256:9d77fb5aea608a432ba5d27f56955e785b8f7f2f646672f702d1c662d4de556c
FROM ${JAVA_BASE}
WORKDIR /opt/ontoaxis
COPY app/target/ontoaxis-app.jar app.jar
USER 10001:10001
EXPOSE 8080
# TCP 存活检查不代表数据库或完整业务就绪。
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=3 CMD bash -ec ': > /dev/tcp/127.0.0.1/8080'
ENTRYPOINT ["java", "-jar", "app.jar"]
