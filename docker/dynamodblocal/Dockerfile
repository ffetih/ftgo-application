FROM amazon/dynamodb-local:3.3.2
ENTRYPOINT java -jar DynamoDBLocal.jar -inMemory -sharedDb -disableTelemetry -port 8000
HEALTHCHECK --start-period=5s --interval=5s CMD curl http://localhost:8000 || exit 1
