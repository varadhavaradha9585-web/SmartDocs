# ---- build stage ----
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY src ./src
RUN mkdir out && javac -d out $(find src -name "*.java")

# ---- run stage ----
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/out ./out
COPY public ./public
ENV DATA_DIR=/var/data
EXPOSE 8080
CMD ["sh", "-c", "mkdir -p $DATA_DIR && java -Xmx380m -cp out com.smartdocs.Main"]
