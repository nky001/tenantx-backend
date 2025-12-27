# Multi-stage Dockerfile for AWS Lambda deployment

# Stage 1: Build
FROM maven:3.9.5-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
RUN mvn dependency:go-offline -B

COPY src ./src
RUN mvn clean package -DskipTests

# Stage 2: Runtime
FROM public.ecr.aws/lambda/java:17

COPY --from=build /app/target/tenant-0.0.1-SNAPSHOT-aws.jar ${LAMBDA_TASK_ROOT}/lib/

ENV SPRING_PROFILES_ACTIVE=aws

CMD ["com.example.tenant.StreamLambdaHandler::handleRequest"]
