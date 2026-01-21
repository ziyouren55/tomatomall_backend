package com.example.tomatomall.controller;

import com.example.tomatomall.service.ApiStatisticsService;
import com.example.tomatomall.vo.Response;
import com.example.tomatomall.vo.statistics.ApiStatisticsVO;
import com.example.tomatomall.vo.statistics.ApiRankingVO;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.*;

import javax.annotation.Resource;
import java.time.LocalDate;
import java.util.List;

/**
 * API统计控制器
 * 提供API调用统计数据的查询接口
 */
@RestController
@RequestMapping("/api/statistics")
public class ApiStatisticsController {

    @Resource
    private ApiStatisticsService apiStatisticsService;

    /**
     * 获取指定日期的API统计数据
     * @param date 查询日期，格式：yyyy-MM-dd，默认今天
     * @param apiName API名称，可选，用于查询特定API
     * @return API统计数据
     */
    @GetMapping("/api-stats")
    public Response<List<ApiStatisticsVO>> getApiStatistics(
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") String date,
            @RequestParam(required = false) String apiName,
            @RequestParam(defaultValue = "20") int limit) {

        // 默认查询今天的数据
        if (date == null) {
            date = LocalDate.now().toString();
        }

        List<ApiStatisticsVO> result;
        if (apiName != null && !apiName.trim().isEmpty()) {
            // 查询特定API的统计数据
            ApiStatisticsVO stats = apiStatisticsService.getApiStatistics(date, apiName);
            result = stats != null ? List.of(stats) : List.of();
        } else {
            // 查询访问量前N的API统计数据
            result = apiStatisticsService.getTopApisByCalls(date, limit);
        }

        return Response.buildSuccess(result);
    }

    /**
     * 获取API访问量排行榜
     * @param date 查询日期，格式：yyyy-MM-dd，默认今天
     * @param topN 返回前N名，默认20
     * @return API排行榜数据
     */
    @GetMapping("/api-ranking")
    public Response<List<ApiRankingVO>> getApiRanking(
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") String date,
            @RequestParam(defaultValue = "20") int topN) {

        // 默认查询今天的数据
        if (date == null) {
            date = LocalDate.now().toString();
        }

        List<ApiRankingVO> result = apiStatisticsService.getApiRanking(date, topN);
        return Response.buildSuccess(result);
    }

    /**
     * 获取API统计汇总数据（日期范围）
     * @param startDate 开始日期，格式：yyyy-MM-dd，默认7天前
     * @param endDate 结束日期，格式：yyyy-MM-dd，默认今天
     * @return 汇总统计数据
     */
    @GetMapping("/api-summary")
    public Response<List<ApiStatisticsVO>> getApiStatisticsSummary(
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") String startDate,
            @RequestParam(required = false)
            @DateTimeFormat(pattern = "yyyy-MM-dd") String endDate) {

        // 默认查询最近7天的数据
        LocalDate now = LocalDate.now();
        if (endDate == null) {
            endDate = now.toString();
        }
        if (startDate == null) {
            startDate = now.minusDays(6).toString(); // 7天前（包含今天共7天）
        }

        List<ApiStatisticsVO> result = apiStatisticsService.getApiStatisticsSummary(startDate, endDate);
        return Response.buildSuccess(result);
    }
}
