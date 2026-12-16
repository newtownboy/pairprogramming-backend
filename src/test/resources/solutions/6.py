def solution(input):
    best = None
    current = 0
    for value in map(int, input.split()):
        current = max(value, current + value)
        best = current if best is None else max(best, current)
    return str(best)
