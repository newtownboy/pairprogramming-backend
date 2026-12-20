#!/bin/sh
# 임시(T26): 메모리 폭주 컨테이너를 반복 실행하고 OOMKilled 값을 기록한다. 머지 전에 지운다.
N=${1:-100}
MODE=${2:-exec}
CODE='blocks=[]
while True:
    blocks.append(b"x"*10000000)'
docker events --filter event=oom --filter event=die --format '{{.TimeNano}} {{.Action}} {{.Actor.ID}}' > /tmp/events.txt &
EV=$!
for i in $(seq 1 $N); do
  if [ "$MODE" = exec ]; then
    set -- python3 -I -B -c "$CODE"
  else
    set -- sh -c 'python3 -I -B -c "$0"; echo "rc=$?"; cat /sys/fs/cgroup/memory.events' "$CODE"
  fi
  id=$(docker create --network none --memory 128m --memory-swap 128m --cpus 1 --pids-limit 64 --read-only \
       --tmpfs /tmp:rw,noexec,nosuid,nodev,size=32m,mode=1777 --cap-drop ALL --security-opt no-new-privileges \
       --user 65534:65534 python:3.12-alpine "$@")
  docker start "$id" >/dev/null
  code=$(docker wait "$id")
  now=$(docker inspect -f '{{.State.OOMKilled}} {{.State.ExitCode}}' "$id")
  sleep 0.5
  later=$(docker inspect -f '{{.State.OOMKilled}}' "$id")
  out=$(docker logs "$id" 2>&1 | tr '\n' ' ' | cut -c1-200)
  echo "$MODE $i id=$(echo $id | cut -c1-12) wait=$code now=[$now] later=[$later] out=[$out]"
  docker rm -f "$id" >/dev/null
done
sleep 1
kill $EV
echo "--- events ($MODE)"
cat /tmp/events.txt | awk '{print $1, $2, substr($3,1,12)}'
