package com.develop.pairprogramming.config;

import com.develop.pairprogramming.model.Member;
import io.jsonwebtoken.*;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.security.Key;
import java.util.Date;

@Slf4j
@Component
public class JwtTokenProvider {
    private final Key secretKey;

    /**
     * JWT_SECRET_KEY 환경 변수(base64, 32바이트 이상)로 서명 키를 만든다.
     * 값이 없으면 시작할 때마다 랜덤 키를 만든다. 서버를 다시 띄우면 기존 토큰은 무효가 된다.
     */
    public JwtTokenProvider(@Value("${jwt.secret_key:}") String secretKey) {
        if (StringUtils.hasText(secretKey)) {
            this.secretKey = Keys.hmacShaKeyFor(Decoders.BASE64.decode(secretKey));
        } else {
            log.warn("JWT_SECRET_KEY가 없어서 임시 키를 만들었습니다. 서버를 다시 시작하면 로그인이 풀립니다.");
            this.secretKey = Keys.secretKeyFor(SignatureAlgorithm.HS256);
        }
    }

    public String generateAccessToken(Member member) {
        Date issuedAt = new Date();
        Date expiresIn = new Date(System.currentTimeMillis() + (1000L * 60 * 60 * 24));

        return Jwts.builder()
                .setHeaderParam(Header.TYPE, Header.JWT_TYPE)
                .setIssuedAt(issuedAt)
                .setExpiration(expiresIn)
                .claim("memberId", member.getMemberId())
                .signWith(secretKey, SignatureAlgorithm.HS256)
                .compact();
    }

    public String extractSubject(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .getBody()
                .getSubject();
    }

    public Long extractMemberId(String token) {
        return Jwts.parserBuilder()
                .setSigningKey(secretKey)
                .build()
                .parseClaimsJws(token)
                .getBody()
                .get("memberId", Long.class);
    }

    public boolean validateToken(String token) {
        try {
            Jws<Claims> claims = Jwts.parserBuilder()
                    .setSigningKey(secretKey)
                    .build()
                    .parseClaimsJws(token);

            Date expiresIn = claims.getBody().getExpiration();
            if (expiresIn.before(new Date())) {
                return false;
            }
            return true;
        } catch (JwtException | IllegalArgumentException e) {
            return false;
        }
    }
}