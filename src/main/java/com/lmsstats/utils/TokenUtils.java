package com.lmsstats.utils;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jwts;
import org.springframework.util.StringUtils;
import com.lmsstats.persistence.entity.SubscriptionEntity;

import java.time.LocalDateTime;
import java.util.Calendar;

public final class TokenUtils {

    private TokenUtils() {
    }

    public static Claims parseToken(String token) {
        int i = token.lastIndexOf('.');
        String withoutSignature = token.substring(0, i + 1);
        return Jwts.parser().parseClaimsJwt(withoutSignature).getBody();
    }

    /**
     * Validates refresh token before start.
     * Returns error message or null if token valid
     */
}
