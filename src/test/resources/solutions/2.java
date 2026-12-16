public class Solution {
    public static String solution(String input) {
        long sum = 0;
        for (String token : input.trim().split("\\s+")) {
            sum += Long.parseLong(token);
        }
        return String.valueOf(sum);
    }
}
