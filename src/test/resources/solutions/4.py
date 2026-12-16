def solution(input):
    n = int(input)
    if n < 2:
        return "false"
    i = 2
    while i * i <= n:
        if n % i == 0:
            return "false"
        i += 1
    return "true"
