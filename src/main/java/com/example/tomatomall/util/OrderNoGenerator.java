package com.example.tomatomall.util;

import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Random;

/**
 * 订单号生成器
 * 格式：TM + 年月日时分秒 + 用户ID(4位，不足前补0) + 随机数(4位)
 * 例如：TM2025010212345612345678
 */
@Component
public class OrderNoGenerator {

    private static final String PREFIX = "TM";
    private static final DateTimeFormatter FORMATTER = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final Random RANDOM = new Random();

    /**
     * 生成唯一订单号
     * @param userId 用户ID
     * @return 订单号
     */
    public String generateOrderNo(Integer userId) {
        // 时间戳部分
        String timestamp = LocalDateTime.now().format(FORMATTER);

        // 用户ID部分，4位，不足前补0
        String userIdStr = String.format("%04d", userId % 10000);

        // 随机数部分，4位
        String randomStr = String.format("%04d", RANDOM.nextInt(10000));

        return PREFIX + timestamp + userIdStr + randomStr;
    }
}
