public class Solution {
    public static String solution(String input) {
        java.util.ArrayDeque<Character> stack = new java.util.ArrayDeque<>();
        for (char c : input.toCharArray()) {
            if (c == '(' || c == '[' || c == '{') {
                stack.push(c);
            } else {
                if (stack.isEmpty()) {
                    return "false";
                }
                char open = stack.pop();
                if ((c == ')' && open != '(') || (c == ']' && open != '[') || (c == '}' && open != '{')) {
                    return "false";
                }
            }
        }
        return stack.isEmpty() ? "true" : "false";
    }
}
