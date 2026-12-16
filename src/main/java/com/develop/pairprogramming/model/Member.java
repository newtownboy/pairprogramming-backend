package com.develop.pairprogramming.model;

import com.develop.pairprogramming.dto.request.MemberRequestDTO;
import jakarta.persistence.*;
import lombok.Builder;
import lombok.Getter;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.UUID;

@Getter
@Entity
public class Member {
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
        this.password = passwordEncoder.encode(this.password);
    }

    public boolean matchesPassword(String rawPassword, PasswordEncoder passwordEncoder) {
        return passwordEncoder.matches(rawPassword, this.password);
    }

    public void initializeUuid() {
        this.uuid = UUID.randomUUID();
    }
}