# 샌드박스 컨테이너 안에서 solution(input)을 테스트 입력마다 호출하는 러너.
# 결과는 표준 출력에 "@@PP " 로 시작하는 줄로 쓴다. 사용자 코드의 출력은 버린다.
import base64
import io
import os
import sys
import time

out = sys.__stdout__


def encode(value):
    return base64.b64encode(value.encode('utf-8', 'replace')).decode('ascii')


def main():
    raw = os.environ.get('PP_INPUTS', '')
    inputs = raw.split(',') if raw else []
    sys.stdout = io.StringIO()
    sys.stderr = io.StringIO()

    with open('/tmp/solution.py', encoding='utf-8') as f:
        source = f.read()
    namespace = {'__name__': 'solution'}
    try:
        code = compile(source, 'solution.py', 'exec')
    except SyntaxError as e:
        out.write('@@PP COMPILE_ERROR\n' + str(e) + '\n')
        return
    exec(code, namespace)
    solution = namespace.get('solution')
    if not callable(solution):
        out.write('@@PP FATAL ' + encode('solution 함수가 없습니다') + '\n')
        return

    for encoded in inputs:
        value = base64.b64decode(encoded).decode('utf-8')
        start = time.perf_counter()
        try:
            kind, body = 'OK', str(solution(value))
        except MemoryError:
            kind, body = 'MLE', 'MemoryError'
        except BaseException as e:
            kind, body = 'ERR', repr(e)
        millis = int((time.perf_counter() - start) * 1000)
        sys.stdout = io.StringIO()
        out.write('@@PP CASE %s %d %s\n' % (kind, millis, encode(body)))
        out.flush()
    out.write('@@PP DONE\n')
    out.flush()


try:
    main()
except BaseException as e:
    out.write('@@PP FATAL ' + encode(repr(e)) + '\n')
