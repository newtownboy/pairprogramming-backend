import java.io.ByteArrayOutputStream;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * 샌드박스 컨테이너 안에서 Solution.solution(String)을 테스트 입력마다 호출하는 러너.
 * 결과는 표준 출력에 "@@PP " 로 시작하는 줄로 쓴다. 사용자 코드의 출력은 버린다.
 */
public class PpRunner {
    public static void main(String[] args) {
        PrintStream out = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
        PrintStream sink = new PrintStream(OutputStream.nullOutputStream());
        System.setOut(sink);
        System.setErr(sink);
        try {
            String raw = System.getenv("PP_INPUTS");
            String[] inputs = raw == null || raw.isEmpty() ? new String[0] : raw.split(",", -1);

            Class<?> type = Class.forName("Solution");
            Method method = type.getDeclaredMethod("solution", String.class);
            method.setAccessible(true);
            Object target = Modifier.isStatic(method.getModifiers()) ? null : type.getDeclaredConstructor().newInstance();

            for (String encoded : inputs) {
                String input = new String(Base64.getDecoder().decode(encoded), StandardCharsets.UTF_8);
                long start = System.nanoTime();
                String kind;
                String body;
                try {
                    kind = "OK";
                    body = String.valueOf(method.invoke(target, input));
                } catch (InvocationTargetException e) {
                    Throwable cause = e.getCause();
                    kind = cause instanceof OutOfMemoryError ? "MLE" : "ERR";
                    body = cause.toString();
                }
                long millis = (System.nanoTime() - start) / 1_000_000;
                out.println("@@PP CASE " + kind + " " + millis + " " + encode(body));
            }
            out.println("@@PP DONE");
        } catch (Throwable e) {
            out.println("@@PP FATAL " + encode(e.toString()));
        }
    }

    private static String encode(String value) {
        return Base64.getEncoder().encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }
}
