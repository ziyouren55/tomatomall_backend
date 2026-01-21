package com.example.tomatomall.util;

import com.example.tomatomall.enums.UserRole;
import com.example.tomatomall.po.Account;
import com.example.tomatomall.repository.AccountRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

import java.util.concurrent.TimeUnit;

/**
 * JWT + Redis混合模式的Token管理工具类
 * JWT负责标准化token格式和用户信息载体
 * Redis负责状态管理、过期控制和单点登录
 */
@Component
public class TokenUtil {

    private static final long EXPIRE_TIME = 24 * 60 * 60; // 24小时，单位秒
    private static final String TOKEN_PREFIX = "auth:token:";      // Redis中存储token的key前缀
    private static final String USER_PREFIX = "auth:user:";        // Redis中存储用户信息的key前缀

    @Autowired
    private RedisTemplate<String, Object> redisTemplate;

    @Autowired
    AccountRepository accountRepository;

    /**
     * 生成JWT token并存储到Redis
     * 实现单点登录：一个用户只能有一个活跃token
     */
    public String generateToken(Account account) {
        // 生成JWT token（包含用户信息）
        String jwtToken = JwtUtils.generateToken(account.getId(), account.getRole());

        // Redis存储token状态（用于过期控制）
        String tokenKey = TOKEN_PREFIX + account.getId();
        redisTemplate.opsForValue().set(tokenKey, jwtToken, EXPIRE_TIME, TimeUnit.SECONDS);

        // Redis存储用户信息（用于快速获取）
        String userKey = USER_PREFIX + account.getId();
        redisTemplate.opsForValue().set(userKey, account, EXPIRE_TIME, TimeUnit.SECONDS);

        return jwtToken;
    }

    /**
     * 验证token（JWT签名 + Redis状态双重验证）
     */
    public boolean verifyToken(String token) {
        try {
            // 1. 验证JWT签名
            if (!JwtUtils.verifyToken(token)) {
                return false;
            }

            // 2. 从JWT中提取用户ID
            Integer userId = JwtUtils.extractUserId(token);

            // 3. 检查Redis中的token是否匹配（单点登录验证）
            String tokenKey = TOKEN_PREFIX + userId;
            String redisToken = (String) redisTemplate.opsForValue().get(tokenKey);

            // 4. 比较Redis中的token与当前token是否一致
            return token.equals(redisToken);

        } catch (Exception e) {
            return false;
        }
    }

    /**
     * 从token获取用户信息（优先从Redis获取，提高性能）
     */
    public Account getAccount(String token) {
        try {
            // 从JWT中提取用户ID
            Integer userId = JwtUtils.extractUserId(token);

            // 从Redis中获取用户信息（性能优化）
            String userKey = USER_PREFIX + userId;
            Account account = (Account) redisTemplate.opsForValue().get(userKey);

            // 如果Redis中没有，则从数据库查询（兜底策略）
            if (account == null) {
                account = accountRepository.findById(userId).orElse(null);
                if (account != null) {
                    // 重新缓存到Redis
                    redisTemplate.opsForValue().set(userKey, account, EXPIRE_TIME, TimeUnit.SECONDS);
                }
            }

            return account;

        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从token获取用户角色（直接从JWT解析，无需查询Redis）
     */
    public UserRole getUserRole(String token) {
        try {
            return JwtUtils.extractRole(token);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 从token获取用户ID（直接从JWT解析）
     */
    public Integer getUserId(String token) {
        try {
            return JwtUtils.extractUserId(token);
        } catch (Exception e) {
            return null;
        }
    }

    /**
     * 使token失效（登出）
     */
    public void invalidateToken(String token) {
        try {
            Integer userId = JwtUtils.extractUserId(token);

            // 删除Redis中的token和用户信息
            String tokenKey = TOKEN_PREFIX + userId;
            String userKey = USER_PREFIX + userId;

            redisTemplate.delete(tokenKey);
            redisTemplate.delete(userKey);

        } catch (Exception e) {
            // 即使解析失败，也尝试清理可能的残留数据
            // 这里可以记录日志
        }
    }

    /**
     * 单点登录：使用户的所有token失效
     */
    public void invalidateUserTokens(Integer userId) {
        String tokenKey = TOKEN_PREFIX + userId;
        String userKey = USER_PREFIX + userId;

        redisTemplate.delete(tokenKey);
        redisTemplate.delete(userKey);
    }

    /**
     * 刷新token过期时间（用户活跃时延长会话）
     */
    public void refreshToken(String token) {
        try {
            Integer userId = JwtUtils.extractUserId(token);

            String tokenKey = TOKEN_PREFIX + userId;
            String userKey = USER_PREFIX + userId;

            // 延长Redis中数据的过期时间
            redisTemplate.expire(tokenKey, EXPIRE_TIME, TimeUnit.SECONDS);
            redisTemplate.expire(userKey, EXPIRE_TIME, TimeUnit.SECONDS);

        } catch (Exception e) {
            // 静默处理异常
        }
    }

    /**
     * 获取用户当前活跃的token
     */
    public String getUserActiveToken(Integer userId) {
        String tokenKey = TOKEN_PREFIX + userId;
        return (String) redisTemplate.opsForValue().get(tokenKey);
    }

    /**
     * 检查用户是否有活跃的token
     */
    public boolean hasActiveToken(Integer userId) {
        String tokenKey = TOKEN_PREFIX + userId;
        return redisTemplate.hasKey(tokenKey);
    }

    /**
     * 获取用户的角色信息（从Redis缓存中获取）
     */
    public UserRole getUserRoleFromCache(Integer userId) {
        String userKey = USER_PREFIX + userId;
        Account account = (Account) redisTemplate.opsForValue().get(userKey);
        return account != null ? account.getRole() : null;
    }
}
