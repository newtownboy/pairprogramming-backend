package com.develop.pairprogramming.model;

import com.develop.pairprogramming.dto.request.MemberRequestDTO;
import com.develop.pairprogramming.exception.InvalidPasswordException;
import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

@Getter
@Entity
public class Member {
    private static final int MAX_PASSWORD_BYTES = 72;

    @Id
    @GeneratedValue
    private Long memberId;
    private String email;
    private String password;
    private String name;
    private UUID uuid;

    public Member() {

    }
    @Builder
    public Member(Long memberId, String email, String password, String name, UUID uuid) {
        this.memberId = memberId;
        this.email = email;
        this.password = password;
        this.name = name;
        this.uuid = uuid;
    }

    public static Member of(MemberRequestDTO memberRequestDTO) {
        return Member.builder()
                .email(memberRequestDTO.getEmail())
                .password(memberRequestDTO.getPassword())
                .name(memberRequestDTO.getName())
                .build();
    }

    public void encodePassword(PasswordEncoder passwordEncoder) {
        validatePassword();
        this.password = passwordEncoder.encode(this.password);
    }

    // BCrypt는 72바이트까지만 쓰기 때문에 그보다 긴 비밀번호는 받지 않는다
    private void validatePassword() {
        if (this.password == null || this.password.isBlank()
                || this.password.getBytes(StandardCharsets.UTF_8).length > MAX_PASSWORD_BYTES) {
            throw new InvalidPasswordException("비밀번호는 1자 이상, 72바이트 이하로 입력해 주세요.");
        }
    }

    public boolean matchesPassword(String rawPassword, PasswordEncoder passwordEncoder) {
        return passwordEncoder.matches(rawPassword, this.password);
    }

    public void initializeUuid() {
        this.uuid = UUID.randomUUID();
    }
}