package com.develop.pairprogramming.controller;

import com.develop.pairprogramming.dto.common.ApiResponse;
import com.develop.pairprogramming.model.ProblemAnswerSubmit;
import jakarta.persistence.Entity;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.ResolvableType;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.core.type.filter.AnnotationTypeFilter;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * 컨트롤러 응답 타입을 따라가며 JPA 엔티티가 없는지 확인한다.
 * ApiResponse<?>처럼 내용을 알 수 없는 타입도 막는다. 응답할 값이 없으면 ApiResponse<Void>를 쓴다.
 */
class ControllerResponseTypeTest {
    private static final String BASE_PACKAGE = "com.develop.pairprogramming";

    @Test
    void 컨트롤러는_엔티티나_알_수_없는_타입을_응답하지_않는다() throws Exception {
        List<Method> handlers = handlerMethods();
        List<String> violations = new ArrayList<>();
        for (Method handler : handlers) {
            String path = handler.getDeclaringClass().getSimpleName() + "." + handler.getName();
            violations.addAll(violations(ResolvableType.forMethodReturnType(handler), path));
        }

        assertThat(handlers).isNotEmpty();
        assertThat(violations).isEmpty();
    }

    @Test
    void 검사가_감싸인_엔티티와_알_수_없는_타입을_찾아낸다() throws Exception {
        for (String name : List.of("entityInList", "entityInDto", "wildcard", "object", "rawList")) {
            Method method = Samples.class.getDeclaredMethod(name);
            assertThat(violations(ResolvableType.forMethodReturnType(method), name)).as(name).hasSize(1);
        }
        assertThat(violations(ResolvableType.forMethodReturnType(Samples.class.getDeclaredMethod("empty")), "empty")).isEmpty();
    }

    private static List<Method> handlerMethods() throws ClassNotFoundException {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter(new AnnotationTypeFilter(RestController.class));
        List<Method> handlers = new ArrayList<>();
        for (var candidate : scanner.findCandidateComponents(BASE_PACKAGE)) {
            for (Method method : Class.forName(candidate.getBeanClassName()).getDeclaredMethods()) {
                if (AnnotatedElementUtils.hasAnnotation(method, RequestMapping.class)) {
                    handlers.add(method);
                }
            }
        }
        return handlers;
    }

    private static List<String> violations(ResolvableType type, String path) {
        List<String> violations = new ArrayList<>();
        collect(type, path, new HashSet<>(), violations);
        return violations;
    }

    private static void collect(ResolvableType type, String path, Set<String> visited, List<String> violations) {
        if (type.isArray()) {
            collect(type.getComponentType(), path + "[]", visited, violations);
            return;
        }
        Class<?> raw = type.resolve();
        if (raw == null || raw == Object.class || (raw.getTypeParameters().length > 0 && !type.hasGenerics())) {
            violations.add(path + ": 응답 타입을 알 수 없음 (" + type + ")");
            return;
        }
        if (raw.isAnnotationPresent(Entity.class)) {
            violations.add(path + ": 엔티티 " + raw.getSimpleName());
            return;
        }
        if (!raw.getName().startsWith(BASE_PACKAGE)) {
            // List, Map 같은 타입은 안에 담긴 타입만 본다
            for (ResolvableType generic : type.getGenerics()) {
                collect(generic, path + "<>", visited, violations);
            }
            return;
        }
        if (raw.isEnum() || !visited.add(type.toString())) {
            return;
        }
        for (Method method : raw.getMethods()) {
            if (isProperty(raw, method)) {
                collect(ResolvableType.forType(method.getGenericReturnType(), type), path + "." + method.getName(), visited, violations);
            }
        }
    }

    /** JSON으로 나가는 값: getter와 record의 구성 요소. */
    private static boolean isProperty(Class<?> owner, Method method) {
        if (method.getDeclaringClass() == Object.class || Modifier.isStatic(method.getModifiers()) || method.getParameterCount() > 0) {
            return false;
        }
        if (owner.isRecord()) {
            for (var component : owner.getRecordComponents()) {
                if (component.getAccessor().equals(method)) {
                    return true;
                }
            }
        }
        return method.getName().startsWith("get") || method.getName().startsWith("is");
    }

    private record EntityHolder(ProblemAnswerSubmit submit) {
    }

    @SuppressWarnings({"rawtypes", "unused"})
    private interface Samples {
        ApiResponse<List<ProblemAnswerSubmit>> entityInList();

        ApiResponse<EntityHolder> entityInDto();

        ApiResponse<?> wildcard();

        ApiResponse<Object> object();

        ApiResponse<List> rawList();

        ApiResponse<Void> empty();
    }
}
