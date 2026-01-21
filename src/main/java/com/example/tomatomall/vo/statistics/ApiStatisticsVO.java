package com.example.tomatomall.vo.statistics;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * API统计信息VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiStatisticsVO {
    /**
     * API名称 (Controller.method)
     */
    private String apiName;

    /**
     * 总调用次数
     */
    private Long totalCalls;

    /**
     * 成功调用次数
     */
    private Long successCalls;

    /**
     * 失败调用次数
     */
    private Long errorCalls;

    /**
     * 总耗时(毫秒)
     */
    private Long totalDuration;

    /**
     * 平均耗时(毫秒)
     */
    private Double avgDuration;

    /**
     * 成功率(%)
     */
    private Double successRate;

    /**
     * 统计日期
     */
    private String date;

    public ApiStatisticsVO(String apiName, Long totalCalls, Long successCalls,
                          Long errorCalls, Long totalDuration, String date) {
        this.apiName = apiName;
        this.totalCalls = totalCalls;
        this.successCalls = successCalls;
        this.errorCalls = errorCalls;
        this.totalDuration = totalDuration;
        this.date = date;

        // 计算平均耗时
        this.avgDuration = totalCalls > 0 ? (double) totalDuration / totalCalls : 0.0;

        // 计算成功率
        this.successRate = totalCalls > 0 ? (double) successCalls / totalCalls * 100 : 0.0;
    }
}

