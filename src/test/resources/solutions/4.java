public class Solution {
    public static String solution(String input) {
        long n = Long.parseLong(input.trim());
        if (n < 2) {
            return "false";
        }
        for (long i = 2; i * i <= n; i++) {
            if (n % i == 0) {
                return "false";
            }
        }
        return "true";
    }
}
