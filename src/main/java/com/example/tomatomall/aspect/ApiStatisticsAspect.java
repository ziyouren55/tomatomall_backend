package com.example.tomatomall.aspect;

import com.example.tomatomall.service.ApiStatisticsService;
import com.example.tomatomall.util.UserContext;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Pointcut;
import org.aspectj.lang.reflect.MethodSignature;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

/**
 * API统计切面
 * 拦截所有Controller方法，记录API调用统计信息
 */
@Aspect
@Component
public class ApiStatisticsAspect {

    private static final Logger logger = LoggerFactory.getLogger(ApiStatisticsAspect.class);

    @Autowired
    private ApiStatisticsService apiStatisticsService;

    /**
     * 定义切点：拦截所有Controller包下的方法
     */
    @Pointcut("execution(* com.example.tomatomall.controller.*.*(..))")
    public void apiMethods() {}

    /**
     * 环绕通知：记录API调用统计
     */
    @Around("apiMethods()")
    public Object aroundApiCall(ProceedingJoinPoint joinPoint) throws Throwable {
        // 获取方法签名信息
        MethodSignature signature = (MethodSignature) joinPoint.getSignature();
        String className = joinPoint.getTarget().getClass().getSimpleName();
        String methodName = signature.getMethod().getName();

        // 移除Controller后缀，获取干净的类名
        if (className.endsWith("Controller")) {
            className = className.substring(0, className.length() - 10);
        }

        // 记录开始时间
        long startTime = System.currentTimeMillis();

        Object result = null;
        boolean success = true;
        long duration = 0;

        try {
            // 执行原始方法
            result = joinPoint.proceed();
            return result;
        } catch (Exception e) {
            success = false;
            throw e;
        } finally {
            // 计算耗时
            duration = System.currentTimeMillis() - startTime;

            try {
                // 获取当前用户ID（可能为null）
                Integer userId = UserContext.getCurrentUserId();

                // 记录统计信息
                apiStatisticsService.recordApiCall(className, methodName, success, duration, userId);

                // 记录日志（可选，用于调试）
                if (logger.isDebugEnabled()) {
                    logger.debug("API Call: {}.{} - Success: {}, Duration: {}ms, User: {}",
                        className, methodName, success, duration, userId);
                }
            } catch (Exception e) {
                // 统计失败不应该影响业务逻辑
                logger.warn("Failed to record API statistics for {}.{}: {}",
                    className, methodName, e.getMessage());
            }
        }
    }
}
