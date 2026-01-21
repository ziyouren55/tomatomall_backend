package com.example.tomatomall.util;

import com.auth0.jwt.JWT;
import com.auth0.jwt.JWTVerifier;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.DecodedJWT;
import com.example.tomatomall.enums.UserRole;

import java.util.Date;

/**
 * JWT工具类
 * 负责JWT token的生成、解析和验证
 */
public class JwtUtils {

    private static final String SECRET = "tomato-mall-jwt-secret-key-2024";
    private static final long EXPIRE_TIME = 30 * 60 * 1000; // JWT不过期，由Redis控制

    private static final Algorithm ALGORITHM = Algorithm.HMAC256(SECRET);

    /**
     * 生成JWT token
     * 包含用户ID和角色信息
     */
    public static String generateToken(Integer userId, UserRole role) {
        return JWT.create()
                .withClaim("userId", userId)
                .withClaim("role", role.name())
                .withIssuedAt(new Date())
                // JWT本身不设置过期时间，由Redis控制
                .sign(ALGORITHM);
    }

    /**
     * 从JWT中提取用户ID
     */
    public static Integer extractUserId(String token) {
        try {
            DecodedJWT jwt = JWT.decode(token);
            return jwt.getClaim("userId").asInt();
        } catch (Exception e) {
            throw new JWTVerificationException("Invalid JWT token", e);
        }
    }

    /**
     * 从JWT中提取用户角色
     */
    public static UserRole extractRole(String token) {
        try {
            DecodedJWT jwt = JWT.decode(token);
            String roleStr = jwt.getClaim("role").asString();
            return UserRole.valueOf(roleStr);
        } catch (Exception e) {
            throw new JWTVerificationException("Invalid JWT token", e);
        }
    }

    /**
     * 验证JWT签名是否有效
     */
    public static boolean verifyToken(String token) {
        try {
            JWTVerifier verifier = JWT.require(ALGORITHM).build();
            verifier.verify(token);
            return true;
        } catch (JWTVerificationException e) {
            return false;
        }
    }

    /**
     * 获取JWT的签发时间
     */
    public static Date getIssuedAt(String token) {
        try {
            DecodedJWT jwt = JWT.decode(token);
            return jwt.getIssuedAt();
        } catch (Exception e) {
            return null;
        }
    }
}
