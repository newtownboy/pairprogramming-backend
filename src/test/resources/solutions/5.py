def solution(input):
    pairs = {")": "(", "]": "[", "}": "{"}
    stack = []
    for c in input:
        if c in "([{":
            stack.append(c)
        elif not stack or stack.pop() != pairs[c]:
            return "false"
    return "true" if not stack else "false"
