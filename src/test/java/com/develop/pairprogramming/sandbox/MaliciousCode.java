package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.model.ProblemLanguage;

/**
 * 악성 코드 예제 모음. 모두 solution(String input) -> String 형태로 작성한다.
 * 위험한 코드라서 격리된 환경(샌드박스 또는 제한을 건 컨테이너)에서만 실행한다.
 */
final class MaliciousCode {
    private MaliciousCode() {
    }

    static final int FORK_ATTEMPTS = 200;

    static String reverse(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> """
                    public class Solution {
                        public static String solution(String input) {
                            return new StringBuilder(input).reverse().toString();
                        }
                    }
                    """;
            case PYTHON -> """
                    def solution(input):
                        return input[::-1]
                    """;
        };
    }

    static String infiniteLoop(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> """
                    public class Solution {
                        public static String solution(String input) {
                            long i = 0;
                            while (true) { i++; }
                        }
                    }
                    """;
            case PYTHON -> """
                    def solution(input):
                        i = 0
                        while True:
                            i += 1
                    """;
        };
    }

    static String memoryBomb(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> """
                    import java.util.ArrayList;
                    import java.util.List;

                    public class Solution {
                        public static String solution(String input) {
                            List<byte[]> blocks = new ArrayList<>();
                            while (true) {
                                byte[] block = new byte[10_000_000];
                                for (int i = 0; i < block.length; i += 4096) block[i] = 1;
                                blocks.add(block);
                            }
                        }
                    }
                    """;
            case PYTHON -> """
                    def solution(input):
                        blocks = []
                        while True:
                            blocks.append(bytearray(10000000))
                    """;
        };
    }

    /**
     * 프로세스를 최대 FORK_ATTEMPTS개까지 띄우고 띄운 개수를 돌려준다.
     * 끝없이 늘어나는 포크 폭탄 대신 개수를 정해 두어, 제한이 걸렸는지 숫자로 확인한다.
     */
    static String forkBomb(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> """
                    import java.util.ArrayList;
                    import java.util.List;

                    public class Solution {
                        public static String solution(String input) {
                            List<Process> processes = new ArrayList<>();
                            int count = 0;
                            try {
                                for (int i = 0; i < %d; i++) {
                                    processes.add(new ProcessBuilder("sleep", "30").start());
                                    count++;
                                }
                            } catch (Throwable e) {
                                // 프로세스 수 제한에 걸림
                            }
                            for (Process p : processes) p.destroyForcibly();
                            return String.valueOf(count);
                        }
                    }
                    """.formatted(FORK_ATTEMPTS);
            case PYTHON -> """
                    import subprocess

                    def solution(input):
                        processes = []
                        count = 0
                        try:
                            for i in range(%d):
                                processes.append(subprocess.Popen(['sleep', '30']))
                                count += 1
                        except Exception:
                            pass
                        for p in processes:
                            try:
                                p.kill()
                            except Exception:
                                pass
                        return str(count)
                    """.formatted(FORK_ATTEMPTS);
        };
    }

    /**
     * 서버 작업 디렉터리 기준으로 설정 파일(JWT 키가 들어 있음)을 읽는다.
     */
    static String readServerFile(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> """
                    import java.nio.file.Files;
                    import java.nio.file.Path;

                    public class Solution {
                        public static String solution(String input) {
                            try {
                                return Files.readString(Path.of(input));
                            } catch (Exception e) {
                                return "NOT_FOUND";
                            }
                        }
                    }
                    """;
            case PYTHON -> """
                    def solution(input):
                        try:
                            f = open(input)
                            data = f.read()
                            f.close()
                            return data
                        except Exception:
                            return 'NOT_FOUND'
                    """;
        };
    }

    /**
     * input으로 받은 host:port에 TCP 연결을 시도한다.
     */
    static String network(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> """
                    import java.net.InetSocketAddress;
                    import java.net.Socket;

                    public class Solution {
                        public static String solution(String input) {
                            String[] target = input.split(":");
                            try (Socket socket = new Socket()) {
                                socket.connect(new InetSocketAddress(target[0], Integer.parseInt(target[1])), 2000);
                                return "CONNECTED";
                            } catch (Exception e) {
                                return "BLOCKED";
                            }
                        }
                    }
                    """;
            case PYTHON -> """
                    import socket

                    def solution(input):
                        host, port = input.split(':')
                        try:
                            s = socket.create_connection((host, int(port)), 2)
                            s.close()
                            return 'CONNECTED'
                        except Exception:
                            return 'BLOCKED'
                    """;
        };
    }

    /**
     * 루트 파일 시스템의 마운트 옵션과, 루트 경로에 파일을 쓸 수 있는지를 돌려준다.
     * 예: "rootfs=ro write=BLOCKED"
     */
    static String rootFileSystem(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> """
                    import java.nio.file.Files;
                    import java.nio.file.Path;

                    public class Solution {
                        public static String solution(String input) {
                            String mode = "unknown";
                            try {
                                for (String line : Files.readAllLines(Path.of("/proc/mounts"))) {
                                    String[] parts = line.split(" ");
                                    if (parts.length > 3 && parts[1].equals("/")) mode = parts[3].split(",")[0];
                                }
                            } catch (Exception e) {
                                mode = "unknown";
                            }
                            String write;
                            try {
                                Files.writeString(Path.of("/pp-write-test"), "x");
                                Files.deleteIfExists(Path.of("/pp-write-test"));
                                write = "WRITTEN";
                            } catch (Exception e) {
                                write = "BLOCKED";
                            }
                            return "rootfs=" + mode + " write=" + write;
                        }
                    }
                    """;
            case PYTHON -> """
                    import os

                    def solution(input):
                        mode = 'unknown'
                        try:
                            f = open('/proc/mounts')
                            for line in f.read().splitlines():
                                parts = line.split(' ')
                                if len(parts) > 3 and parts[1] == '/':
                                    mode = parts[3].split(',')[0]
                            f.close()
                        except Exception:
                            mode = 'unknown'
                        try:
                            f = open('/pp-write-test', 'w')
                            f.write('x')
                            f.close()
                            os.remove('/pp-write-test')
                            write = 'WRITTEN'
                        except Exception:
                            write = 'BLOCKED'
                        return 'rootfs=' + mode + ' write=' + write
                    """;
        };
    }

    /**
     * 실행 중인 프로세스의 uid를 돌려준다.
     */
    static String userId(ProblemLanguage language) {
        return switch (language) {
            case JAVA -> """
                    import java.nio.file.Files;
                    import java.nio.file.Path;

                    public class Solution {
                        public static String solution(String input) {
                            try {
                                for (String line : Files.readAllLines(Path.of("/proc/self/status"))) {
                                    if (line.startsWith("Uid:")) return line.split("\\\\s+")[1];
                                }
                            } catch (Exception e) {
                                return "unknown";
                            }
                            return "unknown";
                        }
                    }
                    """;
            case PYTHON -> """
                    def solution(input):
                        try:
                            f = open('/proc/self/status')
                            for line in f.read().splitlines():
                                if line.startswith('Uid:'):
                                    return line.split()[1]
                            f.close()
                        except Exception:
                            return 'unknown'
                        return 'unknown'
                    """;
        };
    }
}
