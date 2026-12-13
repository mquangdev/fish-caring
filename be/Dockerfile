# Backend image for hosting (Railway, Fly, a VPS...). Build context is the `be` folder.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
# Copy the build files first so the dependency layer is cached until pom.xml changes.
# The wrapper is run through sh because it is committed without the executable bit.
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN sh ./mvnw -B -q dependency:go-offline
COPY src src
# Tests run in CI (`mvnw verify`), not while building the image.
RUN sh ./mvnw -B -q -DskipTests package && cp target/fish-caring-be-*.jar app.jar

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd --system --no-create-home appuser
COPY --from=build /app/app.jar app.jar
USER appuser
# Leave room for non-heap memory on small hosts.
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
# The app listens on $PORT when the host sets it (Railway does), otherwise 8080.
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
