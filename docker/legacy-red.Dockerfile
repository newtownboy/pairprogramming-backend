# 기존 실행 방식(서버 JVM 안에서 사용자 코드 실행)을 공격하는 레드 테스트용 이미지.
# 포크 폭탄·메모리 폭주가 PC에 닿지 않도록 scripts/run-legacy-red.sh가 자원 제한을 걸고 실행한다.
FROM eclipse-temurin:21-jdk
WORKDIR /work
COPY . .
RUN sed -i "s/\r$//" gradlew && chmod +x gradlew && ./gradlew --no-daemon -q test
# 기존 코드의 작업 경로 "C:/Users/ADMIN/Desktop/"는 리눅스에서 상대 경로가 되므로 미리 만들어 둔다.
RUN mkdir -p "C:/Users/ADMIN/Desktop"
ENV PP_RED_CONTAINER=1
CMD ["./gradlew", "--no-daemon", "--offline", "--continue", "test", "-PlegacyRed"]
