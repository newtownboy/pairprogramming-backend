public class Solution {
    public static String solution(String input) {
        long best = Long.MIN_VALUE;
        long current = 0;
        for (String token : input.trim().split("\\s+")) {
            long value = Long.parseLong(token);
            current = Math.max(value, current + value);
            best = Math.max(best, current);
        }
        return String.valueOf(best);
    }
}
