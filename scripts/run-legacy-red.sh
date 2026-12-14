#!/bin/sh
# 기존 실행 방식에 악성 코드 테스트를 돌린다. Docker가 있는 리눅스(WSL 포함)에서 실행한다.
# - 테스트 컨테이너: 메모리 2GB, CPU 2개, 프로세스 512개 제한
# - 네트워크: 인터넷이 없는 내부 네트워크. 접속 대상은 같은 네트워크의 canary 서버
set -eu
cd "$(dirname "$0")/.."

IMAGE=pp-legacy-red
NETWORK=pp-red-net
RESULTS=build/legacy-red-results

cleanup() {
    docker rm -f pp-red-run pp-red-canary >/dev/null 2>&1 || true
    docker network rm "$NETWORK" >/dev/null 2>&1 || true
}
trap cleanup EXIT
cleanup

# 커밋된 상태(HEAD)로 이미지를 만든다. 작업 중인 파일이 섞이지 않게 한다.
git archive --format=tar HEAD | docker build -q -f docker/legacy-red.Dockerfile -t "$IMAGE" -
docker network create --internal "$NETWORK" >/dev/null
docker run -d --name pp-red-canary --network "$NETWORK" --network-alias canary busybox:1.36 httpd -f -p 8080 >/dev/null

docker run --name pp-red-run --network "$NETWORK" \
    --memory 2g --memory-swap 2g --cpus 2 --pids-limit 512 \
    -e PP_CANARY=canary:8080 \
    "$IMAGE" || true

rm -rf "$RESULTS" && mkdir -p "$RESULTS"
docker cp pp-red-run:/work/build/test-results/test/. "$RESULTS/"
echo "결과: $RESULTS"
