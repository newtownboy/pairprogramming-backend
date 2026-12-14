package com.develop.pairprogramming.sandbox;

import com.develop.pairprogramming.model.ProblemAnswer;
import com.develop.pairprogramming.model.ProblemLanguage;
import com.develop.pairprogramming.util.JavaCompilerUtil;
import org.python.core.PyException;
import org.python.core.PyObject;
import org.python.core.PyString;
import org.python.util.PythonInterpreter;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 기존 실행 방식을 그대로 감싼 테스트용 어댑터.
 * Java는 JavaCompilerUtil로 서버 JVM 안에서 컴파일·실행하고, Python은 Jython으로 서버 JVM 안에서 실행한다.
 */
class LegacyInProcessExecutor implements CodeExecutor {
    private final JavaCompilerUtil javaCompilerUtil = new JavaCompilerUtil();

    @Override
    public ExecutionResult execute(ExecutionRequest request) {
        long start = System.currentTimeMillis();
        try {
            return request.language() == ProblemLanguage.JAVA ? runJava(request, start) : runPython(request, start);
        } catch (Throwable e) {
            return ExecutionResult.of(ExecutionStatus.RUNTIME_ERROR, e.toString(), System.currentTimeMillis() - start);
        }
    }

    private ExecutionResult runJava(ExecutionRequest request, long start) throws Exception {
        Object compiled = javaCompilerUtil.compile(ProblemAnswer.builder()
                .code(request.code())
                .language(ProblemLanguage.JAVA)
                .build());
        if (compiled == null || compiled instanceof String) {
            return ExecutionResult.of(ExecutionStatus.COMPILE_ERROR, String.valueOf(compiled), System.currentTimeMillis() - start);
        }

        List<CaseResult> cases = new ArrayList<>();
        ExecutionStatus status = ExecutionStatus.OK;
        for (String input : request.inputs()) {
            long caseStart = System.currentTimeMillis();
            Map<String, Object> result = javaCompilerUtil.run(compiled, new Object[]{input}, null);
            boolean success = "SUCCESS".equals(result.get("status"));
            if (!success) {
                // 기존 코드는 시간 초과, 메모리 부족, 예외를 모두 FAIL 하나로 돌려준다.
                status = ExecutionStatus.RUNTIME_ERROR;
            }
            cases.add(new CaseResult(
                    success ? String.valueOf(result.get("return")) : null,
                    success ? null : String.valueOf(result.get("message")),
                    System.currentTimeMillis() - caseStart));
        }
        return new ExecutionResult(status, cases, null, System.currentTimeMillis() - start);
    }

    private ExecutionResult runPython(ExecutionRequest request, long start) {
        System.setProperty("python.cachedir.skip", "true");
        List<CaseResult> cases = new ArrayList<>();
        ExecutionStatus status = ExecutionStatus.OK;
        try (PythonInterpreter interpreter = new PythonInterpreter()) {
            interpreter.exec(request.code());
            PyObject solution = interpreter.get("solution");
            for (String input : request.inputs()) {
                long caseStart = System.currentTimeMillis();
                try {
                    PyObject output = solution.__call__(new PyString(input));
                    cases.add(new CaseResult(output.toString(), null, System.currentTimeMillis() - caseStart));
                } catch (PyException e) {
                    status = ExecutionStatus.RUNTIME_ERROR;
                    cases.add(new CaseResult(null, e.toString(), System.currentTimeMillis() - caseStart));
                }
            }
        }
        return new ExecutionResult(status, cases, null, System.currentTimeMillis() - start);
    }
}
