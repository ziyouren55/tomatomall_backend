package com.example.tomatomall.vo.statistics;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * API访问量排行VO
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class ApiRankingVO {
    /**
     * API名称 (Controller.method)
     */
    private String apiName;

    /**
     * 访问次数
     */
    private Long calls;

    /**
     * 排名
     */
    private Integer rank;

    /**
     * 百分比(相对于第一名)
     */
    private Double percentage;

    /**
     * 统计日期
     */
    private String date;

    public ApiRankingVO(String apiName, Long calls, Integer rank, String date) {
        this.apiName = apiName;
        this.calls = calls;
        this.rank = rank;
        this.date = date;
    }
}

