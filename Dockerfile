FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY src src
RUN mvn -B -ntp -DskipTests package

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 --create-home anagram
WORKDIR /app
COPY --from=build /workspace/target/anagram-index-service-0.1.0-SNAPSHOT.jar /app/anagram-index-service.jar
COPY data/words_clean.txt /app/data/words_clean.txt
USER anagram
EXPOSE 8000
ENTRYPOINT ["java", "-jar", "/app/anagram-index-service.jar", "serve", "--dictionary", "/app/data/words_clean.txt", "--port", "8000"]
