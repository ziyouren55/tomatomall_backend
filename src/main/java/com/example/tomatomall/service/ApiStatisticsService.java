package com.example.tomatomall.service;

import com.example.tomatomall.vo.statistics.ApiStatisticsVO;
import com.example.tomatomall.vo.statistics.ApiRankingVO;

import java.util.List;

/**
 * API统计服务接口
 */
public interface ApiStatisticsService {

    /**
     * 记录API调用统计
     * @param controller 控制器类名
     * @param method 方法名
     * @param success 是否成功
     * @param duration 耗时(毫秒)
     * @param userId 用户ID(可为null)
     */
    void recordApiCall(String controller, String method, boolean success,
                      long duration, Integer userId);

    /**
     * 获取指定日期的API统计数据
     * @param date 日期(yyyy-MM-dd格式)
     * @param apiKey API键(Controller.method格式)
     * @return 统计数据
     */
    ApiStatisticsVO getApiStatistics(String date, String apiKey);

    /**
     * 获取指定日期的访问量前N的API列表
     * @param date 日期(yyyy-MM-dd格式)
     * @param limit 返回数量限制
     * @return API统计列表
     */
    List<ApiStatisticsVO> getTopApisByCalls(String date, int limit);

    /**
     * 获取指定日期的API访问量排行榜
     * @param date 日期(yyyy-MM-dd格式)
     * @param topN 返回前N名
     * @return 排行榜数据
     */
    List<ApiRankingVO> getApiRanking(String date, int topN);

    /**
     * 获取指定日期范围内的API统计汇总
     * @param startDate 开始日期
     * @param endDate 结束日期
     * @return 汇总统计数据
     */
    List<ApiStatisticsVO> getApiStatisticsSummary(String startDate, String endDate);
}

