# 무료 호스팅(Render 등)용. 로컬 개발은 Docker 없이 ./gradlew bootRun 을 쓴다.
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
RUN chmod +x gradlew && ./gradlew bootJar --no-daemon -x test

FROM eclipse-temurin:21-jre
WORKDIR /app
# root 가 아닌 사용자로 실행한다. 앱이 뚫려도 컨테이너 안 시스템 파일을 바꿀 수 없게.
# 사진 저장 폴더(PHOTO_DIR 기본 ./data/photos)만 이 사용자가 쓸 수 있게 만들어 둔다.
RUN groupadd --system --gid 10001 app \
    && useradd --system --uid 10001 --gid app --no-create-home --shell /usr/sbin/nologin app \
    && mkdir -p /app/data/photos \
    && chown -R app:app /app/data
COPY --from=build --chown=root:root /app/build/libs/*.jar app.jar
# 무료 인스턴스 메모리 512MB(가정) 안에 들어가도록 힙과 스레드 스택을 줄인다.
ENV JAVA_TOOL_OPTIONS="-Xmx256m -Xss512k -XX:MaxMetaspaceSize=128m -XX:+UseSerialGC -XX:TieredStopAtLevel=1"
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
