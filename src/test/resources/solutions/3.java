public class Solution {
    public static String solution(String input) {
        int left = 0;
        int right = input.length() - 1;
        while (left < right) {
            if (input.charAt(left++) != input.charAt(right--)) {
                return "false";
            }
        }
        return "true";
    }
}
