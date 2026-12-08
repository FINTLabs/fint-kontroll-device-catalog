FROM gradle:9.7.0-jdk25-noble@sha256:479ff4378a784830e2c0e07f59d158095b8fe9ee567d2aa6d2b55e9adece5979 as builder
USER root
COPY . .
RUN gradle --no-daemon build
FROM gcr.io/distroless/java25@sha256:2b69a4e2c905ec18cdf267f4b3821ac9feaf737dae588a190f918079b380e434
ENV JAVA_TOOL_OPTIONS -XX:+ExitOnOutOfMemoryError
COPY --from=builder /home/gradle/build/libs/fint-kontroll-device-catalog-*.jar /data/app.jar
CMD ["/data/app.jar"]
