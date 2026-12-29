ARG javaVersion
FROM amazoncorretto:$javaVersion
ARG service
COPY target/$service.jar service.jar
HEALTHCHECK --start-period=30s --interval=5s CMD curl -f http://localhost:8080/actuator/health || exit 1
CMD java ${JAVA_OPTS:-"-Xmx64m"} -jar service.jar
