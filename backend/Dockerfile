FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
COPY src src
# Tests need Docker (Testcontainers), so they run in CI, not while building the image
RUN --mount=type=cache,target=/root/.m2 sh mvnw -B -ntp -q package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN adduser -D app
USER app
COPY --from=build /app/target/qlpt.jar /app/qlpt.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/qlpt.jar"]
